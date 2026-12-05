import { useEffect, useEffectEvent, useState, type FormEvent } from 'react'
import { useSearchParams } from 'react-router'
import { fetchGuardStatus, SessionExpiredError, type GuardStatus } from '../api'
import { ChoiceButtons } from '../components/ChoiceButtons'
import { Notice } from '../components/Notice'
import { PrimaryButton } from '../components/PrimaryButton'
import { ProgressBar } from '../components/ProgressBar'
import { Screen } from '../components/Screen'
import { TextButton } from '../components/TextButton'
import { dateTime, meterDigits, monthDay, monthLabel } from '../format'
import { texts } from '../texts'
import { useFlash } from '../useFlash'
import { useLogout } from '../useLogout'

const t = texts.guard

type Props = {
  onChangePassword: () => void
  onLoggedOut: () => void
  onSessionExpired: () => void
}

type Unit = GuardStatus['units'][number]

/**
 * P5 세대 현황 (경비원 첫 페이지, D-027). 아직 안 적은 집을 찾아, 올라가서 확인할 집만 고른다.
 * 경비원이 계단을 덜 오르게 하는 핵심 페이지다.
 *
 * - 동을 고르고 [안 적은 집 / 적은 집]을 나눠 본다. 처음에는 "안 적은 집".
 * - 1층부터 층별로 묶는다. 계단으로 1층부터 걸어 올라가는 순서와 같다 (철학 ③). 다 적은 층도 "모두 적었어요"로 남겨,
 *   그 층을 건너뛰어도 된다는 것을 알 수 있게 한다.
 * - 호수는 문 앞에 적힌 그대로(501호) 보여 준다.
 * - 적은 집은 값과 낸 시각까지 보인다. 입주민이 "나 적었는데요?" 하고 물을 때 바로 확인해 줄 수 있다.
 * - 보기만 한다 (D-003). 고른 동과 나누기는 주소에 담아(?building=가&view=done) 새로 고쳐도 그대로다.
 */
export function GuardScreen({ onChangePassword, onLoggedOut, onSessionExpired }: Props) {
  const flash = useFlash()
  const [params, setParams] = useSearchParams()
  const [status, setStatus] = useState<GuardStatus>()
  const [failed, setFailed] = useState(false)
  const [busy, setBusy] = useState(true)
  const [attempt, setAttempt] = useState(0)
  const expired = useEffectEvent(onSessionExpired)
  const { busy: loggingOut, logout } = useLogout(onLoggedOut)

  useEffect(() => {
    let ignore = false
    fetchGuardStatus().then(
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
  }, [attempt])

  function handleSubmit(event: FormEvent) {
    event.preventDefault()
    if (busy) return
    setBusy(true)
    setAttempt(attempt + 1)
  }

  // 처음 불러오는 동안은 비워 둔다 (대부분 순식간)
  if (!status && !failed) return null

  const buildings = [...new Set(status?.units.map((u) => u.building) ?? [])]
  const building = buildings.includes(params.get('building') ?? '') ? params.get('building')! : buildings[0]
  const view = params.get('view') === 'done' ? 'done' : 'todo'
  const inBuilding = status?.units.filter((u) => u.building === building) ?? []
  const done = inBuilding.filter((u) => u.value !== null)
  const todo = inBuilding.filter((u) => u.value === null)
  const shown = view === 'done' ? done : todo
  const allUnits = status?.units ?? []
  const allDone = allUnits.filter((u) => u.value !== null).length

  const setQuery = (next: { building?: string; view?: string }) =>
    setParams(
      { building: next.building ?? building, ...((next.view ?? view) === 'done' ? { view: 'done' } : {}) },
      { replace: true },
    )

  const month = status ? monthLabel(status.yearMonth) : ''
  const eyebrow = status?.deadlineAt ? t.eyebrow(month, monthDay(status.deadlineAt)) : t.eyebrowNoPeriod(month)
  const title = !building
    ? texts.signedInPending.titleGuard
    : view === 'done'
      ? t.titleDone(building, done.length)
      : todo.length === 0
        ? t.titleAllDone(building)
        : t.titleTodo(building, todo.length)

  return (
    <Screen eyebrow={eyebrow} title={title} onSubmit={handleSubmit}>
      <div className="mt-6 flex flex-col gap-4">
        {flash === 'passwordChanged' && <Notice tone="info">{texts.passwordChange.done}</Notice>}
        {failed && <Notice tone="error">{t.loadFailed}</Notice>}
        {status && !status.phase && <Notice tone="info">{t.noPeriod}</Notice>}
      </div>

      {status && building && (
        <>
          <div className="mt-2 flex flex-col gap-2">
            <ProgressBar value={done.length} max={inBuilding.length} label={t.progress(inBuilding.length, done.length)} />
            <p className="text-ink-soft">
              {t.whole(allUnits.length, allDone, Math.round((allDone / allUnits.length) * 100))}
            </p>
            <p className="text-ink-soft">{t.loadedAt(dateTime(status.loadedAt))}</p>
          </div>

          <div className="mt-8 flex flex-col gap-4">
            <ChoiceButtons
              legend={t.buildingLegend}
              options={buildings.map((b) => ({ value: b, label: texts.login.buildingOption(b) }))}
              value={building}
              onChange={(b) => setQuery({ building: b })}
            />
            <ChoiceButtons
              legend={t.viewLegend}
              hideLegend
              columns={2}
              options={[
                { value: 'todo', label: t.viewTodo(todo.length) },
                { value: 'done', label: t.viewDone(done.length) },
              ]}
              value={view}
              onChange={(v) => setQuery({ view: v })}
            />
          </div>

          <FloorList units={shown} allInBuilding={inBuilding} view={view} digits={status.meterDigits} />
        </>
      )}

      <div className="mt-10 flex flex-col">
        <TextButton label={texts.reading.changePassword} onClick={onChangePassword} />
        <TextButton label={loggingOut ? texts.logoutBusy : texts.logout} onClick={logout} />
      </div>
      <PrimaryButton label={t.refresh} busy={busy} busyLabel={t.refreshBusy} />
    </Screen>
  )
}

/** 1층부터 층별로 묶은 호수. 고른 쪽에 집이 없는 층도 남겨 둔다 */
function FloorList({
  units,
  allInBuilding,
  view,
  digits,
}: {
  units: Unit[]
  allInBuilding: Unit[]
  view: 'todo' | 'done'
  digits: number
}) {
  const floors = [...new Set(allInBuilding.map((u) => u.floor))].sort((a, b) => a - b)
  return (
    <div className="mt-8 flex flex-col gap-6">
      {floors.map((floor) => {
        const onFloor = units.filter((u) => u.floor === floor)
        return (
          <section key={floor} aria-label={t.floor(floor)}>
            <h2 className="mb-2 flex items-baseline gap-2 font-semibold">
              <span className="text-lead">{t.floor(floor)}</span>
              {onFloor.length === 0 && (
                <span className="font-normal text-ink-soft">{view === 'todo' ? t.floorAllDone : t.floorNoneDone}</span>
              )}
            </h2>
            {view === 'todo' ? (
              <ul className="grid grid-cols-3 gap-2">
                {onFloor.map((u) => (
                  <li
                    key={u.unitNo}
                    className="flex h-16 items-center justify-center rounded-control bg-white text-lead font-bold"
                  >
                    {t.unit(u.unitNo)}
                  </li>
                ))}
              </ul>
            ) : (
              <ul className="flex flex-col gap-2">
                {onFloor.map((u) => (
                  <li key={u.unitNo} className="rounded-control bg-white px-4 py-3">
                    <div className="flex items-baseline justify-between gap-4">
                      <span className="text-lead font-bold">{t.unit(u.unitNo)}</span>
                      <span className="text-lead font-bold">{meterDigits(u.value!, digits)}</span>
                    </div>
                    <div className="mt-1 flex items-baseline justify-between gap-4 text-ink-soft">
                      <span>{u.writtenBy && u.writtenBy !== 'RESIDENT' ? texts.writtenBy[u.writtenBy] : ''}</span>
                      <span className="shrink-0">{u.submittedAt ? dateTime(u.submittedAt) : ''}</span>
                    </div>
                  </li>
                ))}
              </ul>
            )}
          </section>
        )
      })}
    </div>
  )
}
