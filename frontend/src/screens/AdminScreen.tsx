import { useEffect, useEffectEvent, useRef, useState } from 'react'
import { Link, useSearchParams } from 'react-router'
import { fetchAdminStatus, SessionExpiredError, type AdminStatus } from '../api'
import { ChoiceButtons } from '../components/ChoiceButtons'
import { Notice } from '../components/Notice'
import { ProgressBar } from '../components/ProgressBar'
import { SecondaryButton } from '../components/SecondaryButton'
import { TextButton } from '../components/TextButton'
import { TextField } from '../components/TextField'
import { dateTime, daysUntil, meterDigits, monthDay, monthDayOfDate, monthLabel } from '../format'
import { texts } from '../texts'
import { useFlash } from '../useFlash'
import { useLogout } from '../useLogout'

const t = texts.admin

type Props = {
  onAccounts: () => void
  onChangePassword: () => void
  onLoggedOut: () => void
  onSessionExpired: () => void
}

type Unit = AdminStatus['units'][number]
type StatusFilter = 'all' | 'todo' | 'done' | 'review' | 'auto'
const STATUS_FILTERS: StatusFilter[] = ['all', 'todo', 'done', 'review', 'auto']

const matches: Record<StatusFilter, (u: Unit) => boolean> = {
  all: () => true,
  todo: (u) => u.value === null,
  // 자동으로 적힌 집은 "냄"에 넣지 않는다. 사람이 적은 집만 센다 (전체 = 안 냄 + 냄 + 자동 부과)
  done: (u) => u.value !== null && u.writtenBy !== 'AUTO',
  review: (u) => u.needsReview,
  auto: (u) => u.writtenBy === 'AUTO',
}

/**
 * P6 검침 현황 (관리자 첫 페이지, D-027). 관리사무소를 설득하는 데모의 핵심 장면이다.
 * 관리자는 PC 로 보므로 이 페이지만 넓게 쓴다 (다른 페이지는 폰 폭 448px).
 *
 * - 위: 이번 달 제출 수를 제목으로, 그 아래 꼭 챙길 세 가지(안 적은 집, 확인할 값, 자동 부과)를 카드로.
 *   카드의 "목록에서 보기"를 누르면 아래 목록이 그 상태로 걸러진다. 확인 필요는 따로 페이지를 두지 않는다 (screens.md P6).
 * - 가운데: 동별 채움 막대. 어느 동에 안내 방송을 더 해야 하는지 보인다.
 * - 아래: 468세대 표. 상태·동으로 거르고 호수로 찾는다. 고른 것은 주소에 담는다(?status=review&building=가&q=5).
 * - 지난 회차도 볼 수 있다(?month=2026-11). 자동 부과가 실제로 어떻게 적혔는지 보여 줄 수 있다.
 */
export function AdminScreen({ onAccounts, onChangePassword, onLoggedOut, onSessionExpired }: Props) {
  const flash = useFlash()
  const [params, setParams] = useSearchParams()
  const month = params.get('month') ?? undefined
  const [status, setStatus] = useState<AdminStatus>()
  const [failed, setFailed] = useState(false)
  const [busy, setBusy] = useState(true)
  const [attempt, setAttempt] = useState(0)
  const listRef = useRef<HTMLElement>(null)
  const expired = useEffectEvent(onSessionExpired)
  const { busy: loggingOut, logout } = useLogout(onLoggedOut)

  useEffect(() => {
    let ignore = false
    fetchAdminStatus(month).then(
      (data) => {
        if (ignore) return
        setStatus(data)
        setFailed(false)
        setBusy(false)
      },
      (e) => {
        if (ignore) return
        if (e instanceof SessionExpiredError) expired()
        else {
          setFailed(true)
          setBusy(false)
        }
      },
    )
    return () => {
      ignore = true
    }
  }, [attempt, month])

  if (!status && !failed) return null

  const reload = () => {
    if (busy) return
    setBusy(true)
    setAttempt(attempt + 1)
  }

  /** 주소의 거르기 값을 바꾼다. 빈 값·기본값은 주소에서 뺀다 */
  const setQuery = (next: Record<string, string | undefined>) => {
    const merged = { ...Object.fromEntries(params), ...next }
    setParams(
      Object.fromEntries(Object.entries(merged).filter(([k, v]) => v && !(k === 'status' && v === 'all'))) as Record<
        string,
        string
      >,
      { replace: true },
    )
  }
  const changeMonth = (m: string | undefined) => {
    setBusy(true)
    setParams(m ? { month: m } : {}, { replace: false })
  }

  const units = status?.units ?? []
  const buildings = [...new Set(units.map((u) => u.building))]
  const filter = (STATUS_FILTERS as string[]).includes(params.get('status') ?? '')
    ? (params.get('status') as StatusFilter)
    : 'all'
  const building = buildings.includes(params.get('building') ?? '') ? params.get('building')! : ''
  const query = (params.get('q') ?? '').replace(/\D/g, '')
  const inBuilding = building ? units.filter((u) => u.building === building) : units
  const shown = inBuilding.filter((u) => matches[filter](u) && u.unitNo.startsWith(query))
  const count = (f: StatusFilter) => inBuilding.filter(matches[f]).length

  const submitted = units.filter(matches.done).length
  const todo = units.filter(matches.todo).length
  const review = units.filter(matches.review).length
  const auto = units.filter(matches.auto).length

  const label = (yearMonth: string) => monthLabel(yearMonth)
  const months = status?.months ?? []
  const index = status ? months.indexOf(status.yearMonth) : -1
  const earlier = index > 0 ? months[index - 1] : undefined
  const later = index >= 0 && index < months.length - 1 ? months[index + 1] : undefined

  const showList = (f: StatusFilter) => {
    setQuery({ status: f, building: undefined, q: undefined })
    const reduce = window.matchMedia('(prefers-reduced-motion: reduce)').matches
    listRef.current?.scrollIntoView({ behavior: reduce ? 'auto' : 'smooth' })
  }

  return (
    <main className="mx-auto w-full max-w-6xl px-6 pt-14 pb-20 md:px-10">
      <header className="flex flex-wrap items-start justify-between gap-x-8 gap-y-4">
        <div className="flex flex-col gap-2">
          {status && <p className="font-semibold text-water-deep">{t.eyebrow(label(status.yearMonth))}</p>}
          <h1 className="text-title text-ink">
            {!status
              ? texts.signedInPending.titleAdmin
              : status.phase
                ? t.title(units.length, submitted)
                : t.titleNoPeriod(label(status.yearMonth))}
          </h1>
          {status && (
            <p className="text-ink-soft">
              {status.opensAt && status.deadlineAt && `${t.period(monthDay(status.opensAt), monthDay(status.deadlineAt))} · `}
              {t.loadedAt(dateTime(status.loadedAt))}
            </p>
          )}
        </div>
        <nav className="flex gap-6">
          <TextButton label={t.accounts} onClick={onAccounts} />
          <TextButton label={texts.reading.changePassword} onClick={onChangePassword} />
          <TextButton label={loggingOut ? texts.logoutBusy : texts.logout} onClick={logout} />
        </nav>
      </header>

      <div className="mt-6 flex flex-wrap items-center gap-x-6 gap-y-2">
        {earlier && <TextButton label={t.earlier(label(earlier))} onClick={() => changeMonth(earlier)} />}
        {later && <TextButton label={t.later(label(later))} onClick={() => changeMonth(later)} />}
        {month && <TextButton label={t.thisMonth} onClick={() => changeMonth(undefined)} />}
        <div className="ml-auto w-56">
          <SecondaryButton label={busy ? t.refreshBusy : t.refresh} onClick={reload} disabled={busy} />
        </div>
      </div>

      <div className="mt-4 flex flex-col gap-4">
        {flash === 'passwordChanged' && <Notice tone="info">{texts.passwordChange.done}</Notice>}
        {failed && <Notice tone="error">{t.loadFailed}</Notice>}
        {status && !status.phase && <Notice tone="info">{t.noPeriod}</Notice>}
      </div>

      {status?.phase && (
        <>
          <div className="mt-6 grid gap-4 md:grid-cols-3">
            <SummaryCard
              title={t.todoCard}
              value={t.todoCount(todo)}
              hint={status.deadlineAt ? t.todoDue(daysUntil(status.deadlineAt)) : ''}
              onShow={todo > 0 ? () => showList('todo') : undefined}
            />
            <SummaryCard
              title={t.reviewCard}
              value={t.reviewCount(review)}
              hint={t.reviewHint}
              attention={review > 0}
              onShow={review > 0 ? () => showList('review') : undefined}
            />
            <SummaryCard
              title={t.autoCard}
              value={
                status.penaltyAppliedAt
                  ? t.autoDone(auto)
                  : status.penaltyDate
                    ? monthDayOfDate(status.penaltyDate)
                    : t.autoOff
              }
              hint={
                status.penaltyAppliedAt
                  ? t.autoDoneHint(status.penaltyAmount)
                  : status.penaltyDate
                    ? t.autoPlanned(status.penaltyAmount)
                    : ''
              }
              onShow={auto > 0 ? () => showList('auto') : undefined}
            />
          </div>

          <section className="mt-10" aria-labelledby="buildings-title">
            <h2 id="buildings-title" className="text-lead font-bold">
              {t.buildingsTitle}
            </h2>
            <div className="mt-4 grid gap-x-10 gap-y-5 md:grid-cols-3">
              {buildings.map((b) => {
                const all = units.filter((u) => u.building === b)
                return (
                  <ProgressBar
                    key={b}
                    value={all.filter(matches.done).length}
                    max={all.length}
                    label={t.buildingProgress(b, all.length, all.filter(matches.done).length)}
                  />
                )
              })}
            </div>
          </section>

          <section ref={listRef} className="mt-12 scroll-mt-6" aria-labelledby="list-title">
            <h2 id="list-title" className="text-lead font-bold">
              {t.listTitle}
            </h2>
            <div className="mt-4 flex flex-col gap-4">
              <ChoiceButtons
                legend={t.statusLegend}
                oneRowWhenWide
                options={STATUS_FILTERS.map((f) => ({ value: f, label: t.status[f](count(f)) }))}
                value={filter}
                onChange={(f) => setQuery({ status: f })}
              />
              <ChoiceButtons
                legend={t.buildingLegend}
                oneRowWhenWide
                options={[
                  { value: '', label: t.buildingAll },
                  ...buildings.map((b) => ({ value: b, label: texts.login.buildingOption(b) })),
                ]}
                value={building}
                onChange={(b) => setQuery({ building: b })}
              />
              <div className="md:w-96">
                <TextField
                  label={t.search}
                  hint={t.searchHint}
                  inputMode="numeric"
                  autoComplete="off"
                  maxLength={4}
                  suffix="호"
                  value={query}
                  onChange={(e) => setQuery({ q: e.target.value.replace(/\D/g, '') })}
                />
              </div>
            </div>

            <p className="mt-6 text-ink-soft" aria-live="polite">
              {shown.length === 0 ? t.none : t.showing(shown.length)}
            </p>
            {shown.length > 0 && <UnitTable units={shown} status={status} />}
          </section>
        </>
      )}
    </main>
  )
}

function SummaryCard({
  title,
  value,
  hint,
  attention,
  onShow,
}: {
  title: string
  value: string
  hint: string
  attention?: boolean
  onShow?: () => void
}) {
  return (
    <section className="flex flex-col gap-1 rounded-card bg-white px-6 py-5">
      <h2 className="flex items-center gap-2 font-semibold text-ink-soft">
        {/* 황동 점: 살펴볼 것이 있다. 색을 구분하기 어려워도 점이 있는지로 안다 */}
        {attention && <span aria-hidden="true" className="size-2.5 rounded-full bg-brass" />}
        {title}
      </h2>
      <p className="text-title text-ink">{value}</p>
      {hint && <p className="text-ink-soft">{hint}</p>}
      {onShow && <TextButton label={t.showList} onClick={onShow} />}
    </section>
  )
}

/** 세대 표. 숫자는 오른쪽에 맞춰 자리가 위아래로 맞는다 (계량기 숫자는 자릿수대로 0123) */
function UnitTable({ units, status }: { units: Unit[]; status: AdminStatus }) {
  const digits = status.meterDigits
  const num = (v: number | null) => (v === null ? '—' : meterDigits(v, digits))
  return (
    <div className="mt-3 overflow-x-auto rounded-card bg-white">
      <table className="w-full min-w-[52rem] border-collapse text-left">
        <caption className="sr-only">{t.listTitle}</caption>
        <thead>
          <tr className="border-b-2 border-water-mist text-ink-soft">
            <th scope="col" className="px-5 py-3 font-semibold">
              {t.columns.unit}
            </th>
            <th scope="col" className="px-5 py-3 text-right font-semibold">
              {t.columns.value}
            </th>
            <th scope="col" className="px-5 py-3 text-right font-semibold">
              {t.columns.previous}
            </th>
            <th scope="col" className="px-5 py-3 text-right font-semibold">
              {t.columns.usage}
            </th>
            <th scope="col" className="px-5 py-3 font-semibold">
              {t.columns.writtenBy}
            </th>
            <th scope="col" className="px-5 py-3 font-semibold">
              {t.columns.status}
            </th>
          </tr>
        </thead>
        <tbody>
          {units.map((u) => (
            // 줄 어디를 눌러도 세대 상세(P7)로 간다. 진짜 링크는 동·호수 글자 하나라 화면 읽기 프로그램에는 한 번만 읽힌다
            <tr key={u.unitId} className="relative border-b border-water-mist last:border-b-0 hover:bg-water-clear">
              <th scope="row" className="px-5 py-3 font-semibold whitespace-nowrap">
                <Link
                  to={`/units/${u.unitId}`}
                  className="text-water-deep underline underline-offset-4 after:absolute after:inset-0 focus-visible:outline-3 focus-visible:outline-offset-2 focus-visible:outline-water-deep"
                >
                  {t.unit(u.building, u.unitNo)}
                </Link>
              </th>
              <td className="px-5 py-3 text-right text-lead font-bold tabular-nums">{num(u.value)}</td>
              <td className="px-5 py-3 text-right text-ink-soft tabular-nums">{num(u.previousValue)}</td>
              <td className="px-5 py-3 text-right tabular-nums">
                {u.usage === null ? '—' : u.writtenBy === 'AUTO' ? `+${u.usage}` : `${u.usage}${status.unitLabel ?? ''}`}
              </td>
              <td className="px-5 py-3 whitespace-nowrap">{u.writtenBy ? t.writtenBy[u.writtenBy] : '—'}</td>
              <td className="px-5 py-3 whitespace-nowrap">
                <StatusMark unit={u} />
              </td>
            </tr>
          ))}
        </tbody>
      </table>
    </div>
  )
}

/** 상태는 글자와 모양(빈 동그라미, 찬 동그라미, 황동 점)을 함께 쓴다. 색만으로 구분하지 않는다 */
function StatusMark({ unit }: { unit: Unit }) {
  if (unit.needsReview) {
    return (
      <span className="flex items-center gap-2 font-semibold text-brass-text">
        <span aria-hidden="true" className="size-2.5 shrink-0 rounded-full bg-brass" />
        {t.reviewReason[unit.reviewReason ?? 'DECREASED']}
      </span>
    )
  }
  if (unit.value === null) {
    return (
      <span className="flex items-center gap-2 text-ink-soft">
        <span aria-hidden="true" className="size-2.5 shrink-0 rounded-full border-2 border-line" />
        {t.notSubmitted}
      </span>
    )
  }
  return (
    <span className="flex items-center gap-2">
      <span aria-hidden="true" className="size-2.5 shrink-0 rounded-full bg-water-deep" />
      {unit.writtenBy === 'AUTO' ? t.auto : t.submitted}
    </span>
  )
}
