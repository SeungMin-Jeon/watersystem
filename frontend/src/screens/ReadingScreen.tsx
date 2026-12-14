import { useEffect, useEffectEvent, useRef, useState, type FormEvent } from 'react'
import {
  fetchResidentReading,
  SessionExpiredError,
  submitReading,
  type ResidentReading,
  type SubmitFailure,
} from '../api'
import { MeterWindow } from '../components/MeterWindow'
import { Notice } from '../components/Notice'
import { PrimaryButton } from '../components/PrimaryButton'
import { Screen } from '../components/Screen'
import { SecondaryButton } from '../components/SecondaryButton'
import { TextButton } from '../components/TextButton'
import { dateTime, daysUntil, isPastDate, meterDigits, monthDay, monthDayOfDate, monthLabel } from '../format'
import { texts } from '../texts'
import { useFlash } from '../useFlash'
import { useLogout } from '../useLogout'

const t = texts.reading

type Props = {
  onHistory?: () => void
  onChangePassword: () => void
  onLoggedOut: () => void
  onSessionExpired: () => void
}

type Load = { status: 'loading' } | { status: 'failed' } | { status: 'ready'; data: ResidentReading }

/**
 * P3 검침값 입력 (입주민 첫 페이지, D-027). 입주민이 가장 자주, 거의 이것만 쓰는 페이지다.
 *
 * 한 페이지 안에서 세 모습으로 바뀐다: 숫자 적기 → 확인("1234 맞나요?") → 냈어요.
 * 확인은 팝업이 아니라 화면 전체를 쓴다. 작은 팝업은 뒤 화면과 헷갈리고 닫기를 잘못 누르기 쉽다.
 */
export function ReadingScreen({ onSessionExpired, ...rest }: Props) {
  const [load, setLoad] = useState<Load>({ status: 'loading' })
  const [attempt, setAttempt] = useState(0)
  // 부모가 다시 그려질 때마다 새로 만들어지는 함수라, 불러오기를 다시 하는 이유가 되지 않게 effect 밖으로 뺀다
  const expired = useEffectEvent(onSessionExpired)

  useEffect(() => {
    let ignore = false
    fetchResidentReading().then(
      (data) => {
        if (!ignore) setLoad({ status: 'ready', data })
      },
      (e) => {
        if (ignore) return
        if (e instanceof SessionExpiredError) expired()
        else setLoad({ status: 'failed' })
      },
    )
    return () => {
      ignore = true
    }
  }, [attempt])

  if (load.status === 'loading') return null
  if (load.status === 'failed') {
    return (
      <Screen
        title={texts.loadFailed.title}
        onSubmit={(e) => {
          e.preventDefault()
          setLoad({ status: 'loading' })
          setAttempt(attempt + 1)
        }}
      >
        <div className="mt-8">
          <Notice tone="error">{t.loadFailed}</Notice>
        </div>
        <PrimaryButton label={t.retry} />
      </Screen>
    )
  }
  return <ReadingPage initial={load.data} onSessionExpired={onSessionExpired} {...rest} />
}

type Step = 'enter' | 'confirm' | 'view'

function ReadingPage({
  initial,
  onHistory,
  onChangePassword,
  onLoggedOut,
  onSessionExpired,
}: Props & { initial: ResidentReading }) {
  const flash = useFlash()
  const [data, setData] = useState(initial)
  // 아직 안 냈고 적을 수 있으면 바로 숫자 적기부터. 이미 냈으면 낸 값부터 보여 준다
  const [step, setStep] = useState<Step>(initial.canWrite && !initial.reading ? 'enter' : 'view')
  const [digits, setDigits] = useState('')
  const [inputError, setInputError] = useState<string>()
  const [submitError, setSubmitError] = useState<string>()
  const [notice, setNotice] = useState<string>()
  const [busy, setBusy] = useState(false)
  const meterRef = useRef<HTMLInputElement>(null)
  const { busy: loggingOut, logout } = useLogout(onLoggedOut)

  const size = data.meterDigits
  const unitName = texts.unitName(data.buildingName, data.unitNo)
  const period = data.period
  const previous = data.previous

  // 모습이 바뀌면 맨 위부터 보여 준다. 숫자 적기로 오면 숫자창을 눌러 둔 상태로 만든다(숫자 자판이 바로 뜬다)
  useEffect(() => {
    window.scrollTo({ top: 0 })
    if (step === 'enter') meterRef.current?.focus()
  }, [step])

  async function handleSubmit(event: FormEvent) {
    event.preventDefault()
    if (step === 'enter') {
      if (digits.length < size) {
        setInputError(t.errors.incomplete(size))
        meterRef.current?.focus()
        return
      }
      setInputError(undefined)
      setSubmitError(undefined)
      setStep('confirm')
      return
    }
    if (step === 'confirm') {
      if (busy) return
      setBusy(true)
      const result = await submitReading(Number(digits))
      setBusy(false)
      if (result.ok) {
        setData(result.reading)
        setNotice(undefined)
        setStep('view')
        return
      }
      await handleFailure(result.failure)
      return
    }
    // 냈어요 모습의 주 버튼은 "고치기"
    if (data.canWrite) startEditing()
  }

  async function handleFailure(failure: SubmitFailure) {
    switch (failure.code) {
      case 'SESSION_EXPIRED':
        onSessionExpired()
        return
      case 'NETWORK':
        setSubmitError(t.errors.network)
        return
      case 'INVALID_VALUE':
        setInputError(t.errors.invalid)
        setStep('enter')
        return
      case 'NOT_OPEN':
      case 'ENTERED_BY_OFFICE':
        // 그사이 기한이 지났거나 관리사무소가 적었다. 서버의 지금 상태를 다시 받아 보여 준다
        try {
          setData(await fetchResidentReading())
        } catch {
          // 다시 받지 못해도 안내는 보여 준다
        }
        setNotice(failure.code === 'NOT_OPEN' ? t.errors.notOpen : t.errors.enteredByOffice)
        setStep('view')
    }
  }

  function startEditing() {
    setDigits(data.reading ? meterDigits(data.reading.value, size) : '')
    setInputError(undefined)
    setNotice(undefined)
    setStep('enter')
  }

  const footer = (
    <div className="mt-10 flex flex-col">
      {onHistory && <TextButton label={t.history} onClick={onHistory} />}
      <TextButton label={t.changePassword} onClick={onChangePassword} />
      <TextButton label={loggingOut ? texts.logoutBusy : texts.logout} onClick={logout} />
    </div>
  )

  // 비밀번호를 바꾸고 막 들어왔을 때 한 번 보이는 안내. 아직 안 낸 집(숫자 적기)에도, 낸 집에도 보인다
  const flashNotice = flash === 'passwordChanged' && <Notice tone="info">{texts.passwordChange.done}</Notice>

  // ── 1. 숫자 적기 ──
  if (step === 'enter' && period) {
    const left = daysUntil(period.deadlineAt)
    return (
      <Screen eyebrow={unitName} title={t.titleEnter} onSubmit={handleSubmit}>
        <p className="mt-3 font-semibold text-water-deep">{t.deadline(monthDay(period.deadlineAt), left)}</p>
        {flashNotice && <div className="mt-6">{flashNotice}</div>}
        {previous && <PreviousCard previous={previous} size={size} showReason />}
        <div className="mt-8 flex flex-col gap-3">
          <MeterWindow
            digits={size}
            value={digits}
            onChange={(v) => {
              setDigits(v)
              if (inputError && v.length === size) setInputError(undefined)
            }}
            label={t.meterLabel(size)}
            describedBy="meter-hint meter-error"
            invalid={!!inputError}
            inputRef={meterRef}
          />
          {inputError && (
            <Notice tone="error" id="meter-error">
              {inputError}
            </Notice>
          )}
          <Notice tone="info" id="meter-hint">
            {t.meterHint}
          </Notice>
        </div>
        {data.reading ? <SecondaryCancel onClick={() => setStep('view')} /> : footer}
        <PrimaryButton label={t.submitEnter} />
      </Screen>
    )
  }

  // ── 2. 확인 ──
  if (step === 'confirm') {
    const decreased = previous !== null && Number(digits) < previous.value
    return (
      <Screen eyebrow={unitName} title={t.titleConfirm(digits)} onSubmit={handleSubmit}>
        <p className="mt-3 text-ink-soft">{t.confirmBody}</p>
        <div className="mt-8">
          <MeterWindow digits={size} value={digits} label={t.meterLabel(size)} />
        </div>
        <div className="mt-6 flex flex-col gap-4">
          {decreased && <Notice tone="attention">{t.decreased(meterDigits(previous.value, size))}</Notice>}
          {submitError && <Notice tone="error">{submitError}</Notice>}
          <SecondaryButton label={t.retype} onClick={() => setStep('enter')} />
        </div>
        <PrimaryButton label={t.submitConfirm} busy={busy} busyLabel={t.submitBusy} />
      </Screen>
    )
  }

  // ── 3. 냈어요 (또는 적을 수 없는 때) ──
  const reading = data.reading
  if (reading) {
    const title =
      reading.writtenBy === 'AUTO'
        ? t.titleDoneAuto
        : reading.writtenBy === 'RESIDENT'
          ? t.titleDone
          : t.titleDoneByOffice
    const edited = reading.updatedAt !== reading.submittedAt
    return (
      <Screen eyebrow={unitName} title={title} onSubmit={handleSubmit}>
        <div className="mt-6 flex flex-col gap-4">
          {flashNotice}
          {notice && <Notice tone="info">{notice}</Notice>}
        </div>
        <div className="mt-6">
          <MeterWindow digits={size} value={meterDigits(reading.value, size)} label={t.meterLabel(size)} />
        </div>
        <div className="mt-4 flex flex-col gap-1 text-ink-soft">
          <p>{t.submittedAt(dateTime(reading.submittedAt))}</p>
          {edited && <p>{t.updatedAt(dateTime(reading.updatedAt))}</p>}
          {reading.writtenBy !== 'RESIDENT' && <p className="font-semibold text-ink">{texts.writtenBy[reading.writtenBy]}</p>}
        </div>
        <div className="mt-6 flex flex-col gap-4">
          {reading.needsReview && <Notice tone="attention">{t.needsReview}</Notice>}
          {period && data.canWrite && <Notice tone="info">{t.canEditUntil(monthDay(period.deadlineAt))}</Notice>}
          {period?.phase === 'CLOSED' && <Notice tone="info">{t.closedWithValue}</Notice>}
          {period?.phase === 'OPEN' && !data.canWrite && <Notice tone="info">{t.officeWritten}</Notice>}
        </div>
        {footer}
        {data.canWrite && <PrimaryButton label={t.edit} />}
      </Screen>
    )
  }

  if (period?.phase === 'CLOSED') {
    return (
      <Screen eyebrow={unitName} title={t.titleMissed} onSubmit={handleSubmit}>
        {(flashNotice || notice) && (
          <div className="mt-6 flex flex-col gap-4">
            {flashNotice}
            {notice && <Notice tone="info">{notice}</Notice>}
          </div>
        )}
        {previous && <PreviousCard previous={previous} size={size} />}
        <div className="mt-8">
          <MeterWindow digits={size} value="" label={t.meterLocked(size)} locked />
        </div>
        <div className="mt-6 flex flex-col gap-4">
          <Notice tone="attention">{t.missed(monthDay(period.deadlineAt))}</Notice>
          {/* 자동 부과 안내는 그날이 오기 전에만. 지난 날짜로 "적혀요"라고 하면 틀린 말이 된다 */}
          {period.penaltyDate && period.penaltyAmount !== null && !isPastDate(period.penaltyDate) && (
            <Notice tone="info">{t.penaltyNotice(monthDayOfDate(period.penaltyDate), period.penaltyAmount)}</Notice>
          )}
        </div>
        {footer}
      </Screen>
    )
  }

  return (
    <Screen eyebrow={unitName} title={t.titleBeforeOpen} onSubmit={handleSubmit}>
      {(flashNotice || notice) && (
        <div className="mt-6 flex flex-col gap-4">
          {flashNotice}
          {notice && <Notice tone="info">{notice}</Notice>}
        </div>
      )}
      {previous && <PreviousCard previous={previous} size={size} />}
      <div className="mt-8">
        <MeterWindow digits={size} value="" label={t.meterLocked(size)} locked />
      </div>
      <div className="mt-6 flex flex-col gap-4">
        <Notice tone="info">{period ? t.opensOn(monthDay(period.opensAt)) : t.noPeriod}</Notice>
      </div>
      {footer}
    </Screen>
  )
}

/**
 * 지난달에 적은 숫자. 적을 때는 잘못 읽었는지 견줘 보게(까닭과 함께), 적을 수 없을 때는 관리사무소에 말할 때 참고하게 보여 준다
 */
function PreviousCard({
  previous,
  size,
  showReason = false,
}: {
  previous: { yearMonth: string; value: number }
  size: number
  showReason?: boolean
}) {
  return (
    <div className="mt-8 rounded-card bg-white px-5 py-4">
      <div className="flex items-baseline justify-between gap-4">
        <span className="text-ink-soft">{t.previousLabel(monthLabel(previous.yearMonth))}</span>
        <span className="text-lead font-semibold">{meterDigits(previous.value, size)}</span>
      </div>
      {showReason && <p className="mt-1 text-ink-soft">{t.previousReason}</p>}
    </div>
  )
}

/** 고치다가 그만둘 때. 이미 낸 값은 그대로 남는다 */
function SecondaryCancel({ onClick }: { onClick: () => void }) {
  return (
    <div className="mt-6">
      <TextButton label={texts.reading.cancelEdit} onClick={onClick} />
    </div>
  )
}
