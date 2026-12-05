import { useEffect, useRef, useState, type FormEvent } from 'react'
import { login, type ApartmentInfo, type LoginFailure, type Me } from '../api'
import { ChoiceButtons } from '../components/ChoiceButtons'
import { Notice } from '../components/Notice'
import { PrimaryButton } from '../components/PrimaryButton'
import { Screen } from '../components/Screen'
import { TextField } from '../components/TextField'
import { texts } from '../texts'
import { useFlash } from '../useFlash'

const t = texts.login

type Props = {
  apartment: ApartmentInfo
  onLoggedIn: (me: Me) => void
}

type FieldErrors = { building?: string; unit?: string; loginId?: string; password?: string }

/**
 * R1 로그인 (D-025). 입주민·경비원·관리자가 함께 쓴다.
 * - 입주민: 동 버튼 + 호수. 화면이 아이디를 만든다 (가동 501호 → ga501). 영문 규칙을 몰라도 된다.
 * - 직원: "직원이에요"를 누르면 아이디를 직접 적는다.
 * - "로그인 유지" 체크칸은 없다. 항상 설정된 기간 동안 유지된다.
 */
export function LoginScreen({ apartment, onLoggedIn }: Props) {
  const flash = useFlash()
  const [mode, setMode] = useState<'resident' | 'staff'>('resident')
  const [building, setBuilding] = useState<string>()
  const [unitNo, setUnitNo] = useState('')
  const [loginId, setLoginId] = useState('')
  const [password, setPassword] = useState('')
  const [showPassword, setShowPassword] = useState(false)
  const [fieldErrors, setFieldErrors] = useState<FieldErrors>({})
  const [failure, setFailure] = useState<LoginFailure>()
  const [busy, setBusy] = useState(false)

  const buildingRef = useRef<HTMLInputElement>(null)
  const unitRef = useRef<HTMLInputElement>(null)
  const loginIdRef = useRef<HTMLInputElement>(null)
  const passwordRef = useRef<HTMLInputElement>(null)
  const failureRef = useRef<HTMLDivElement>(null)

  // 로그인이 안 된 이유가 아래 고정 버튼에 가리지 않게, 상자가 버튼 위로 다 보이도록 화면을 올린다
  useEffect(() => {
    if (failure) failureRef.current?.scrollIntoView({ block: 'nearest', behavior: 'smooth' })
  }, [failure])

  async function handleSubmit(event: FormEvent) {
    event.preventDefault()
    if (busy) return

    // 빠진 것을 모두 한 번에 알려 주고, 첫 번째 빠진 곳으로 초점을 옮긴다 (하나 고치면 또 하나 나오는 일을 막는다)
    const errors: FieldErrors = {}
    if (mode === 'resident') {
      if (!building) errors.building = t.errors.buildingRequired
      if (!unitNo) errors.unit = t.errors.unitRequired
    } else if (!loginId.trim()) {
      errors.loginId = t.errors.loginIdRequired
    }
    if (!password) errors.password = t.errors.passwordRequired
    setFieldErrors(errors)
    setFailure(undefined)

    const firstMissing = errors.building
      ? buildingRef
      : errors.unit
        ? unitRef
        : errors.loginId
          ? loginIdRef
          : errors.password
            ? passwordRef
            : null
    if (firstMissing) {
      firstMissing.current?.focus()
      return
    }

    const prefix = apartment.buildings.find((b) => b.name === building)?.loginIdPrefix ?? ''
    const id = mode === 'resident' ? `${prefix}${unitNo}` : loginId.trim()

    setBusy(true)
    const result = await login(id, password)
    setBusy(false)
    if (result.ok) {
      onLoggedIn(result.me)
    } else {
      setFailure(result.failure)
    }
  }

  function switchMode() {
    setMode(mode === 'resident' ? 'staff' : 'resident')
    setFieldErrors({})
    setFailure(undefined)
  }

  return (
    <Screen
      eyebrow={t.eyebrow(apartment.apartmentName)}
      title={mode === 'resident' ? t.titleResident : t.titleStaff}
      onSubmit={handleSubmit}
    >
      {flash === 'sessionExpired' && (
        <div className="mt-6">
          <Notice tone="info">{texts.sessionExpired}</Notice>
        </div>
      )}
      <div className="mt-10 flex flex-col gap-8">
        {mode === 'resident' ? (
          <>
            <ChoiceButtons
              legend={t.buildingLegend}
              options={apartment.buildings.map((b) => ({ value: b.name, label: t.buildingOption(b.name) }))}
              value={building}
              onChange={setBuilding}
              error={fieldErrors.building}
              firstRef={buildingRef}
            />
            <TextField
              ref={unitRef}
              label={t.unitLabel}
              suffix={t.unitSuffix}
              error={fieldErrors.unit}
              value={unitNo}
              // 숫자만 남긴다. 휴대폰에는 숫자 자판이 바로 뜬다
              onChange={(e) => setUnitNo(e.target.value.replace(/\D/g, ''))}
              inputMode="numeric"
              autoComplete="off"
            />
          </>
        ) : (
          <TextField
            ref={loginIdRef}
            label={t.loginIdLabel}
            error={fieldErrors.loginId}
            value={loginId}
            onChange={(e) => setLoginId(e.target.value)}
            autoComplete="username"
            autoCapitalize="none"
            autoCorrect="off"
            spellCheck={false}
          />
        )}

        <TextField
          ref={passwordRef}
          label={t.passwordLabel}
          type={showPassword ? 'text' : 'password'}
          error={fieldErrors.password}
          hint={t.passwordHint}
          value={password}
          onChange={(e) => setPassword(e.target.value)}
          autoComplete="current-password"
          autoCapitalize="none"
          autoCorrect="off"
          spellCheck={false}
          // 가려진 점(●●●)만 보고는 잘못 눌렀는지 알 수 없다. 큰 글자로 확인하고 싶은 분을 위해 보여 줄 수 있게 한다
          action={{
            label: showPassword ? t.passwordHide : t.passwordShow,
            pressed: showPassword,
            onClick: () => setShowPassword(!showPassword),
          }}
        />

        {failure && (
          // scroll-mb: 아래 고정 버튼 영역(약 128px)만큼 띄워서 멈춘다
          <div ref={failureRef} className="scroll-mb-36">
            <Notice tone="error">{failureMessage(failure, mode)}</Notice>
          </div>
        )}

        <button
          type="button"
          onClick={switchMode}
          // 주 버튼과 겨루지 않도록 면 없이 글자만 둔다. 그래도 누르는 자리는 48px 높이를 지킨다
          className="-my-2 min-h-12 cursor-pointer self-start font-semibold text-water-deep underline underline-offset-4"
        >
          {mode === 'resident' ? t.switchToStaff : t.switchToResident}
        </button>
      </div>

      <PrimaryButton label={t.submit} busy={busy} busyLabel={t.submitBusy} />
    </Screen>
  )
}

function failureMessage(failure: LoginFailure, mode: 'resident' | 'staff'): string {
  switch (failure.code) {
    case 'BAD_CREDENTIALS':
      return mode === 'resident' ? t.errors.badCredentialsResident : t.errors.badCredentialsStaff
    case 'LOCKED':
      return t.errors.locked(failure.lockMinutes)
    case 'DISABLED':
      return t.errors.disabled
    case 'NETWORK':
      return t.errors.network
  }
}
