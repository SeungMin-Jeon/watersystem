import { useEffect, useEffectEvent, useState, type FormEvent } from 'react'
import { useParams } from 'react-router'
import {
  ApiError,
  fetchUnitDetail,
  resolveUnitReview,
  SessionExpiredError,
  writeUnitReading,
  type UnitDetail,
  type UnitWriteFailure,
} from '../api'
import { Notice } from '../components/Notice'
import { PrimaryButton } from '../components/PrimaryButton'
import { SecondaryButton } from '../components/SecondaryButton'
import { TextButton } from '../components/TextButton'
import { TextField } from '../components/TextField'
import { dateTime, meterDigits, monthLabel } from '../format'
import { texts } from '../texts'

const t = texts.unitDetail

type Props = {
  onBack: () => void
  onSessionExpired: () => void
}

type Month = UnitDetail['months'][number]

/**
 * P7 세대 상세 (관리자, D-027). 한 집의 기록을 보고 대신 적거나 고치거나 확인 완료로 표시한다 (D-035).
 *
 * - 달마다 기록을 최근 달부터 카드로. 고치기·대신 적기를 누르면 그 카드가 그 자리에서 입력 모양으로 펼쳐진다.
 *   다른 페이지나 팝업으로 가지 않아 어느 달을 고치는지 놓치지 않는다.
 * - 고칠 때는 까닭을 꼭 적는다. 대신 적을 때는 메모만(적지 않아도 됨).
 * - 저장하면 무엇이 바뀌었고 입주민에게 어떻게 보이는지 한 줄로 알려 준다.
 * - 아래에 이 집의 변경 이력. 지우거나 고칠 수 없다는 것을 함께 적어 둔다 (D-010).
 */
export function UnitDetailScreen({ onBack, onSessionExpired }: Props) {
  // 주소 /units/:unitId 의 세대 번호
  const unitId = useParams().unitId ?? ''
  const [detail, setDetail] = useState<UnitDetail>()
  const [loadError, setLoadError] = useState<'failed' | 'notFound'>()
  const [editing, setEditing] = useState<string>()
  // 저장 알림은 방금 손댄 달의 카드 안에 보인다. 아래쪽 달을 고쳐도 눈앞에서 결과를 확인할 수 있게
  const [saved, setSaved] = useState<{ month: string; message: string }>()
  const [resolving, setResolving] = useState<string>()
  const [resolveError, setResolveError] = useState<{ month: string; message: string }>()
  const expired = useEffectEvent(onSessionExpired)

  useEffect(() => {
    let ignore = false
    fetchUnitDetail(unitId).then(
      (data) => {
        if (!ignore) setDetail(data)
      },
      (e) => {
        if (ignore) return
        if (e instanceof SessionExpiredError) expired()
        else setLoadError(e instanceof ApiError && e.message.endsWith(' 404') ? 'notFound' : 'failed')
      },
    )
    return () => {
      ignore = true
    }
  }, [unitId])

  if (!detail && !loadError) return null

  async function resolve(month: Month) {
    if (!detail || resolving) return
    setResolving(month.yearMonth)
    setResolveError(undefined)
    const result = await resolveUnitReview(detail.unitId, month.yearMonth)
    setResolving(undefined)
    if (result.ok) {
      setDetail(result.detail)
      setSaved({ month: month.yearMonth, message: t.saved.resolve(monthLabel(month.yearMonth)) })
    } else if (result.failure === 'SESSION_EXPIRED') onSessionExpired()
    else
      setResolveError({
        month: month.yearMonth,
        message: result.failure === 'NOTHING_TO_REVIEW' ? t.errors.NOTHING_TO_REVIEW : t.errors.NETWORK,
      })
  }

  return (
    <main className="mx-auto w-full max-w-3xl px-6 pt-10 pb-20 md:px-10">
      <TextButton label={t.back} onClick={onBack} />
      <div className="mt-4 flex flex-col gap-2">
        <p className="font-semibold text-water-deep">{t.eyebrow}</p>
        <h1 className="text-title text-ink">{detail ? t.title(detail.building, detail.unitNo) : t.eyebrow}</h1>
        {detail?.residentLoginId && <p className="text-ink-soft">{t.resident(detail.residentLoginId)}</p>}
      </div>

      <div className="mt-6 flex flex-col gap-4" aria-live="polite">
        {loadError && <Notice tone="error">{loadError === 'notFound' ? t.notFound : t.loadFailed}</Notice>}
        {/* 화면 읽기 프로그램에는 여기서 알린다. 눈으로 보는 알림은 그 달 카드 안에 있다 */}
        {saved && <p className="sr-only">{saved.message}</p>}
      </div>

      {detail && (
        <>
          <section className="mt-8" aria-labelledby="months-title">
            <h2 id="months-title" className="text-lead font-bold">
              {t.monthsTitle}
            </h2>
            <ul className="mt-4 flex flex-col gap-3">
              {detail.months.map((m) => (
                <li key={m.yearMonth} className="rounded-card bg-white px-6 py-5">
                  <MonthRow month={m} detail={detail} />
                  {editing === m.yearMonth ? (
                    <EditForm
                      month={m}
                      detail={detail}
                      onCancel={() => setEditing(undefined)}
                      onSaved={(next, wasProxy) => {
                        setDetail(next)
                        setEditing(undefined)
                        const label = monthLabel(m.yearMonth)
                        // 같은 값이면 서버가 아무것도 바꾸지 않는다(D-035). "고쳤어요"라고 하면 거짓이 된다
                        const after = next.months.find((x) => x.yearMonth === m.yearMonth)?.value
                        const message = wasProxy
                          ? t.saved.proxy(label)
                          : after === m.value
                            ? t.saved.unchanged(label)
                            : t.saved.edit(label)
                        setSaved({ month: m.yearMonth, message })
                      }}
                      onSessionExpired={onSessionExpired}
                    />
                  ) : (
                    <div className="mt-2 flex flex-wrap items-center gap-x-6">
                      <TextButton
                        label={m.value === null ? t.proxy : t.edit}
                        onClick={() => {
                          setEditing(m.yearMonth)
                          setSaved(undefined)
                        }}
                      />
                      {m.reviewStatus === 'NEEDS_REVIEW' && (
                        <TextButton
                          label={resolving === m.yearMonth ? t.resolveBusy : t.resolve}
                          onClick={() => resolve(m)}
                        />
                      )}
                    </div>
                  )}
                  {saved?.month === m.yearMonth && (
                    <div className="mt-2">
                      <Notice tone="info">{saved.message}</Notice>
                    </div>
                  )}
                  {resolveError?.month === m.yearMonth && (
                    <div className="mt-2">
                      <Notice tone="error">{resolveError.message}</Notice>
                    </div>
                  )}
                </li>
              ))}
            </ul>
          </section>

          <section className="mt-12" aria-labelledby="history-title">
            <h2 id="history-title" className="text-lead font-bold">
              {t.historyTitle}
            </h2>
            <p className="mt-2 text-ink-soft">{t.historyBody}</p>
            {detail.history.length === 0 ? (
              <p className="mt-4 text-ink-soft">{t.historyEmpty}</p>
            ) : (
              <ol className="mt-4 flex flex-col gap-3">
                {detail.history.map((h, i) => (
                  <li key={i} className="rounded-card bg-white px-6 py-4">
                    <p className="text-ink-soft">
                      {dateTime(h.at)} · {t.actor[h.actorRole]}
                      {h.actorLoginId ? ` ${h.actorLoginId}` : ''}
                    </p>
                    <p className="mt-1 font-semibold">
                      {h.yearMonth ? `${monthLabel(h.yearMonth)} ` : ''}
                      {t.action[h.action]}
                      {h.afterValue !== null &&
                        h.action !== 'READING_REVIEW' &&
                        ` · ${
                          h.beforeValue === null
                            ? meterDigits(h.afterValue, detail.meterDigits)
                            : t.change(
                                meterDigits(h.beforeValue, detail.meterDigits),
                                meterDigits(h.afterValue, detail.meterDigits),
                              )
                        }`}
                    </p>
                    {h.reason && h.action !== 'READING_REVIEW' && <p className="mt-1">{t.reason(h.reason)}</p>}
                  </li>
                ))}
              </ol>
            )}
          </section>
        </>
      )}
    </main>
  )
}

function MonthRow({ month: m, detail }: { month: Month; detail: UnitDetail }) {
  return (
    <div className="flex flex-wrap items-baseline justify-between gap-x-6 gap-y-1">
      <div className="flex flex-col gap-1">
        <h3 className="text-lead font-bold">{monthLabel(m.yearMonth)}</h3>
        {m.reviewStatus === 'NEEDS_REVIEW' && m.reviewReason && (
          <p className="flex items-center gap-2 font-semibold text-brass-text">
            <span aria-hidden="true" className="size-2.5 shrink-0 rounded-full bg-brass" />
            {t.needsReview[m.reviewReason]}
          </p>
        )}
        {m.reviewStatus === 'RESOLVED' && <p className="text-ink-soft">{t.resolved}</p>}
      </div>
      <div className="flex flex-col items-end gap-1 text-right">
        <p className="text-lead font-bold tabular-nums">
          {m.value === null ? (
            <span className="font-normal text-ink-soft">{t.notSubmitted}</span>
          ) : (
            meterDigits(m.value, detail.meterDigits)
          )}
        </p>
        {m.value !== null && (
          <p className="text-ink-soft">
            {[
              m.writtenBy && texts.admin.writtenBy[m.writtenBy],
              m.usage !== null &&
                (m.writtenBy === 'AUTO' ? t.autoAdded(m.usage) : t.usage(m.usage, detail.unitLabel)),
            ]
              .filter(Boolean)
              .join(' · ')}
          </p>
        )}
      </div>
    </div>
  )
}

function EditForm({
  month,
  detail,
  onCancel,
  onSaved,
  onSessionExpired,
}: {
  month: Month
  detail: UnitDetail
  onCancel: () => void
  onSaved: (detail: UnitDetail, wasProxy: boolean) => void
  onSessionExpired: () => void
}) {
  const isProxy = month.value === null
  const [value, setValue] = useState(month.value === null ? '' : meterDigits(month.value, detail.meterDigits))
  const [reason, setReason] = useState('')
  const [busy, setBusy] = useState(false)
  const [valueError, setValueError] = useState<string>()
  const [reasonError, setReasonError] = useState<string>()
  const [error, setError] = useState<string>()

  async function handleSubmit(event: FormEvent) {
    event.preventDefault()
    if (busy) return
    setValueError(undefined)
    setReasonError(undefined)
    setError(undefined)
    if (value === '') return setValueError(t.errors.EMPTY)
    if (!isProxy && reason.trim() === '') return setReasonError(t.errors.REASON_REQUIRED)
    setBusy(true)
    const result = await writeUnitReading(detail.unitId, month.yearMonth, Number(value), reason)
    setBusy(false)
    if (result.ok) return onSaved(result.detail, isProxy)
    const failure: UnitWriteFailure = result.failure
    if (failure === 'SESSION_EXPIRED') onSessionExpired()
    else if (failure === 'INVALID_VALUE') setValueError(t.errors.INVALID_VALUE(detail.meterDigits))
    else if (failure === 'REASON_REQUIRED') setReasonError(t.errors.REASON_REQUIRED)
    else setError(t.errors.NETWORK)
  }

  return (
    <form noValidate onSubmit={handleSubmit} className="mt-4 flex flex-col gap-4 border-t-2 border-water-mist pt-4">
      <TextField
        label={t.valueLabel(detail.meterDigits)}
        hint={t.valueHint}
        error={valueError}
        inputMode="numeric"
        autoComplete="off"
        maxLength={detail.meterDigits}
        autoFocus
        value={value}
        onChange={(e) => setValue(e.target.value.replace(/\D/g, ''))}
      />
      <TextField
        label={isProxy ? t.reasonProxy : t.reasonEdit}
        hint={isProxy ? t.reasonHintProxy : t.reasonHintEdit}
        error={reasonError}
        maxLength={200}
        value={reason}
        onChange={(e) => setReason(e.target.value)}
      />
      {error && <Notice tone="error">{error}</Notice>}
      <div className="grid gap-3 md:grid-cols-2">
        <SecondaryButton label={t.cancel} onClick={onCancel} />
        <PrimaryButton inline label={t.save} busy={busy} busyLabel={t.saveBusy} />
      </div>
    </form>
  )
}
