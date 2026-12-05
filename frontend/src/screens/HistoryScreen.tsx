import { useEffect, useEffectEvent, useState, type FormEvent } from 'react'
import { useSearchParams } from 'react-router'
import { fetchResidentHistory, SessionExpiredError, type ResidentHistory } from '../api'
import { Notice } from '../components/Notice'
import { PrimaryButton } from '../components/PrimaryButton'
import { Screen } from '../components/Screen'
import { TextButton } from '../components/TextButton'
import { meterDigits, monthLabel } from '../format'
import { texts } from '../texts'

const t = texts.history

type Props = {
  onBack: () => void
  onSessionExpired: () => void
}

type Load = { status: 'loading' } | { status: 'failed' } | { status: 'ready'; data: ResidentHistory }

/**
 * P4 올해 기록 (입주민, D-027). 내가 낸 값을 달마다 돌아본다. 조회만 한다 (고치기는 P3 에서 이번 달만).
 *
 * - 위에서 아래로 1월부터 이번 달까지. 통장 정리처럼 시간 순서대로 읽어 내려가는 모양이다.
 * - 줄마다: 달, 적은 숫자, 그달 쓴 양, 누가 적었는지. 쓴 양은 서버가 직전 기록과의 차이로 계산한다.
 * - 보는 해는 주소에 담는다(/history?year=2025). 작년을 보다가 뒤로 가기를 누르면 올해로 돌아온다.
 */
export function HistoryScreen({ onBack, onSessionExpired }: Props) {
  const [params, setParams] = useSearchParams()
  const yearParam = Number(params.get('year')) || undefined
  const [load, setLoad] = useState<Load>({ status: 'loading' })
  const [attempt, setAttempt] = useState(0)
  const expired = useEffectEvent(onSessionExpired)

  useEffect(() => {
    let ignore = false
    fetchResidentHistory(yearParam).then(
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
  }, [yearParam, attempt])

  function handleSubmit(event: FormEvent) {
    event.preventDefault()
    if (load.status === 'failed') {
      setLoad({ status: 'loading' })
      setAttempt(attempt + 1)
    } else {
      onBack()
    }
  }

  if (load.status === 'loading') return null
  if (load.status === 'failed') {
    return (
      <Screen title={texts.loadFailed.title} onSubmit={handleSubmit}>
        <div className="mt-8">
          <Notice tone="error">{t.loadFailed}</Notice>
        </div>
        <PrimaryButton label={texts.reading.retry} />
      </Screen>
    )
  }

  const data = load.data
  const lastMonth = data.months.at(-1)?.yearMonth
  const goYear = (year: number) => {
    setParams(year === data.thisYear ? {} : { year: String(year) })
    window.scrollTo({ top: 0 })
  }

  return (
    <Screen
      eyebrow={texts.unitName(data.buildingName, data.unitNo)}
      title={data.year === data.thisYear ? t.titleThisYear : t.titleYear(data.year)}
      onSubmit={handleSubmit}
    >
      <p className="mt-3 text-ink-soft">{t.body}</p>
      {data.months.length === 0 ? (
        <div className="mt-8">
          <Notice tone="info">{t.empty}</Notice>
        </div>
      ) : (
        <ol className="mt-8 flex flex-col gap-3">
          {data.months.map((m) => (
            <li key={m.yearMonth} className="rounded-card bg-white px-5 py-4">
              <div className="flex items-baseline justify-between gap-4">
                <span className="text-lead font-semibold">{monthLabel(m.yearMonth, new Date(data.year, 0, 1))}</span>
                {m.value !== null ? (
                  <span className="text-lead font-bold">{meterDigits(m.value, data.meterDigits)}</span>
                ) : (
                  <span className="text-ink-soft">{m.yearMonth === lastMonth && data.year === data.thisYear ? t.notYet : t.missing}</span>
                )}
              </div>
              {m.value !== null && (
                <div className="mt-1 flex items-baseline justify-between gap-4 text-ink-soft">
                  <span>{m.writtenBy ? texts.writtenBy[m.writtenBy] : ''}</span>
                  {m.usage !== null && (
                    // 자동으로 적힌 달은 실제로 쓴 양이 아니라 더해진 값이다. "썼어요"라고 하면 오해한다 (D-004)
                    <span className="shrink-0">{m.writtenBy === 'AUTO' ? t.autoAdded(m.usage) : t.usage(m.usage, data.unitLabel)}</span>
                  )}
                </div>
              )}
              {m.needsReview && (
                <p className="mt-2 flex gap-2 text-brass-text">
                  <span aria-hidden="true" className="mt-[0.55em] size-2.5 shrink-0 rounded-full bg-brass" />
                  {t.needsReview}
                </p>
              )}
            </li>
          ))}
        </ol>
      )}
      <div className="mt-8 flex flex-col">
        {data.year > data.firstYear && <TextButton label={t.earlier(data.year - 1)} onClick={() => goYear(data.year - 1)} />}
        {data.year < data.thisYear && <TextButton label={t.later(data.year + 1)} onClick={() => goYear(data.year + 1)} />}
      </div>
      <PrimaryButton label={t.back} />
    </Screen>
  )
}
