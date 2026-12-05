import { useEffect, useRef, useState, type FormEvent } from 'react'
import { changePassword, logout, type PasswordChangeFailure } from '../api'
import { Notice } from '../components/Notice'
import { PrimaryButton } from '../components/PrimaryButton'
import { Screen } from '../components/Screen'
import { TextField } from '../components/TextField'
import { texts } from '../texts'

const t = texts.passwordChange

type Props = {
  eyebrow: string
  /** true: 관리사무소가 만들어 준 비밀번호로 처음 들어와 꼭 바꿔야 한다 (D-021). 다른 화면으로 갈 수 없다 */
  required: boolean
  minLength: number
  onChanged: () => void
  /** 바꾸지 않고 돌아간다 (스스로 바꾸러 왔을 때만) */
  onCancel: () => void
  onLoggedOut: () => void
  /** 로그인 시간이 지나 서버가 거절했다 */
  onSessionExpired: () => void
}

type Field = 'current' | 'next' | 'confirm'
type FieldErrors = Partial<Record<Field, string>>

/**
 * P2 비밀번호 변경 (D-027). 입주민·경비원·관리자가 함께 쓴다.
 *
 * - 칸은 세 개: 지금 비밀번호, 새 비밀번호, 새 비밀번호 한 번 더.
 *   가려진 점(●●●)으로 적으므로 잘못 눌러도 모른다. 한 번 더 적어 같은지 보면 "내가 뭘 적었더라"로 잠기는 일을 막는다.
 *   칸마다 "보기"도 있어 큰 글자로 확인할 수도 있다.
 * - 규칙(몇 자 이상, 쉬운 것 안 됨)은 틀린 뒤가 아니라 적기 전에 칸 아래에 미리 보여 준다.
 * - 서버가 거절하면 이유를 그 칸 바로 아래에 보여 준다 (지금 비밀번호가 틀림 → 첫 칸, 규칙 → 새 비밀번호 칸).
 */
export function PasswordChangeScreen({
  eyebrow,
  required,
  minLength,
  onChanged,
  onCancel,
  onLoggedOut,
  onSessionExpired,
}: Props) {
  const [values, setValues] = useState<Record<Field, string>>({ current: '', next: '', confirm: '' })
  const [shown, setShown] = useState<Record<Field, boolean>>({ current: false, next: false, confirm: false })
  const [fieldErrors, setFieldErrors] = useState<FieldErrors>({})
  const [networkError, setNetworkError] = useState(false)
  const [busy, setBusy] = useState(false)

  const refs = {
    current: useRef<HTMLInputElement>(null),
    next: useRef<HTMLInputElement>(null),
    confirm: useRef<HTMLInputElement>(null),
  }
  const networkRef = useRef<HTMLDivElement>(null)

  // 연결 오류 상자가 아래 고정 버튼에 가리지 않게 올려 보여 준다 (로그인 화면과 같다)
  useEffect(() => {
    if (networkError) networkRef.current?.scrollIntoView({ block: 'nearest', behavior: 'smooth' })
  }, [networkError])

  async function handleSubmit(event: FormEvent) {
    event.preventDefault()
    if (busy) return

    // 빠진 것과 두 칸이 다른 것은 서버에 묻지 않고 바로 알려 준다. 빠진 것을 모두 한 번에 보여 준다
    const errors: FieldErrors = {}
    if (!values.current) errors.current = t.errors.currentRequired
    if (!values.next) errors.next = t.errors.newRequired
    if (!values.confirm) errors.confirm = t.errors.confirmRequired
    else if (values.next && values.confirm !== values.next) errors.confirm = t.errors.confirmMismatch
    setNetworkError(false)
    if (showErrors(errors)) return

    setBusy(true)
    const failure = await changePassword(values.current, values.next)
    setBusy(false)
    if (!failure) {
      onChanged()
      return
    }
    if (failure.code === 'SESSION_EXPIRED') {
      onSessionExpired()
      return
    }
    if (failure.code === 'NETWORK') {
      setNetworkError(true)
      return
    }
    showErrors(fieldErrorFor(failure))
  }

  /** 오류를 칸 아래에 보여 주고 첫 번째 오류 칸으로 커서를 옮긴다. 오류가 있었으면 true */
  function showErrors(errors: FieldErrors): boolean {
    setFieldErrors(errors)
    const first = (['current', 'next', 'confirm'] as const).find((field) => errors[field])
    if (!first) return false
    refs[first].current?.focus()
    return true
  }

  async function handleLogout() {
    try {
      await logout()
      onLoggedOut()
    } catch {
      // 로그아웃 요청이 실패해도 화면은 처음부터 다시 불러 서버의 실제 상태를 따른다
      window.location.reload()
    }
  }

  function field(name: Field, label: string, autoComplete: string, hint?: string) {
    return (
      <TextField
        ref={refs[name]}
        label={label}
        type={shown[name] ? 'text' : 'password'}
        value={values[name]}
        onChange={(e) => setValues({ ...values, [name]: e.target.value })}
        error={fieldErrors[name]}
        hint={hint}
        autoComplete={autoComplete}
        autoCapitalize="none"
        autoCorrect="off"
        spellCheck={false}
        action={{
          label: shown[name] ? t.hide : t.show,
          pressed: shown[name],
          onClick: () => setShown({ ...shown, [name]: !shown[name] }),
        }}
      />
    )
  }

  return (
    <Screen eyebrow={eyebrow} title={required ? t.titleRequired : t.titleVoluntary} onSubmit={handleSubmit}>
      {required && <p className="mt-3 text-ink-soft">{t.bodyRequired}</p>}

      <div className="mt-10 flex flex-col gap-8">
        {field('current', t.currentLabel, 'current-password', required ? t.currentHintRequired : undefined)}
        {/* autoComplete="new-password": 휴대폰이 저장해 둔 옛 비밀번호를 채워 넣지 않고, 새 비밀번호로 저장해 준다 */}
        {field('next', t.newLabel, 'new-password', t.newHint(minLength))}
        {field('confirm', t.confirmLabel, 'new-password')}

        {networkError && (
          <div ref={networkRef} className="scroll-mb-36">
            <Notice tone="error">{t.errors.network}</Notice>
          </div>
        )}

        <button
          type="button"
          onClick={required ? handleLogout : onCancel}
          // 주 버튼과 겨루지 않도록 글자만 둔다 (로그인 화면의 "직원이에요"와 같은 모양)
          className="-my-2 min-h-12 cursor-pointer self-start font-semibold text-water-deep underline underline-offset-4"
        >
          {required ? t.logoutInstead : t.cancel}
        </button>
      </div>

      <PrimaryButton label={t.submit} busy={busy} busyLabel={t.submitBusy} />
    </Screen>
  )
}

/** 서버가 거절한 이유를 어느 칸 아래에 보여 줄지 */
function fieldErrorFor(failure: Exclude<PasswordChangeFailure, { code: 'SESSION_EXPIRED' | 'NETWORK' }>): FieldErrors {
  switch (failure.code) {
    case 'CURRENT_PASSWORD_MISMATCH':
      return { current: t.errors.currentMismatch }
    case 'SAME_AS_CURRENT':
      return { next: t.errors.sameAsCurrent }
    case 'TOO_SHORT':
      return { next: t.errors.tooShort(failure.minLength) }
    case 'TOO_LONG':
      return { next: t.errors.tooLong }
    case 'REPEATED_CHARACTERS':
      return { next: t.errors.repeated }
    case 'SEQUENTIAL_CHARACTERS':
      return { next: t.errors.sequential }
    case 'CONTAINS_ACCOUNT_INFO':
      return { next: t.errors.containsAccountInfo }
  }
}
