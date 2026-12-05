import { Fragment, useEffect, useEffectEvent, useState } from 'react'
import { useSearchParams } from 'react-router'
import {
  fetchAccounts,
  resetAccountPassword,
  SessionExpiredError,
  unlockAccount,
  type AdminAccount,
} from '../api'
import { ChoiceButtons } from '../components/ChoiceButtons'
import { Notice } from '../components/Notice'
import { PrimaryButton } from '../components/PrimaryButton'
import { SecondaryButton } from '../components/SecondaryButton'
import { TextButton } from '../components/TextButton'
import { TextField } from '../components/TextField'
import { dateTime } from '../format'
import { texts } from '../texts'

const t = texts.accounts

type Props = {
  onBack: () => void
  onSessionExpired: () => void
}

type Kind = 'all' | 'locked' | 'staff'
const KINDS: Kind[] = ['all', 'locked', 'staff']
const matchesKind: Record<Kind, (a: AdminAccount) => boolean> = {
  all: () => true,
  locked: (a) => a.locked,
  staff: (a) => a.role !== 'RESIDENT',
}

/** 줄 아래에 펼쳐지는 것: 비밀번호 새로 만들기 확인 → 임시 비밀번호 */
type Open =
  | { accountId: number; step: 'confirm'; busy: boolean; error?: string }
  | { accountId: number; step: 'temporary'; loginId: string; password: string }

/**
 * P8 계정 관리 (관리자, D-027·D-036). 로그인 화면의 "관리사무소에 말씀해 주세요. 새로 만들어 드려요" 약속을 지키는 페이지.
 *
 * - 입주민이 찾아오면 동·호수나 아이디로 찾고, 그 줄에서 바로 비밀번호를 새로 만들거나 잠금을 푼다.
 * - 비밀번호 새로 만들기는 되돌릴 수 없으므로 그 줄 아래에서 한 번 더 묻는다. 무엇이 일어나는지(지금 비밀번호 못 씀,
 *   다른 기기 로그아웃)를 함께 적는다.
 * - 임시 비밀번호는 크게, 네 자리씩 띄워 보여 준다. 소리 내어 불러 주기 쉽다. 닫으면 다시 볼 수 없다.
 * - 고른 구분·동·찾는 말은 주소에 담는다(?kind=locked&building=가&q=501).
 */
export function AccountsScreen({ onBack, onSessionExpired }: Props) {
  const [params, setParams] = useSearchParams()
  const [accounts, setAccounts] = useState<AdminAccount[]>()
  const [failed, setFailed] = useState(false)
  const [open, setOpen] = useState<Open>()
  const [unlocking, setUnlocking] = useState<number>()
  const [message, setMessage] = useState<{ tone: 'info' | 'error'; text: string }>()
  const expired = useEffectEvent(onSessionExpired)

  useEffect(() => {
    let ignore = false
    fetchAccounts().then(
      (data) => {
        if (!ignore) setAccounts(data)
      },
      (e) => {
        if (ignore) return
        if (e instanceof SessionExpiredError) expired()
        else setFailed(true)
      },
    )
    return () => {
      ignore = true
    }
  }, [])

  if (!accounts && !failed) return null

  const all = accounts ?? []
  const buildings = [...new Set(all.map((a) => a.building).filter((b): b is string => b !== null))]
  const kind = (KINDS as string[]).includes(params.get('kind') ?? '') ? (params.get('kind') as Kind) : 'all'
  const building = buildings.includes(params.get('building') ?? '') ? params.get('building')! : ''
  const query = (params.get('q') ?? '').trim().toLowerCase()
  const inBuilding = building ? all.filter((a) => a.building === building) : all
  const shown = inBuilding.filter(
    (a) => matchesKind[kind](a) && (!query || a.loginId.includes(query) || (a.unitNo ?? '').startsWith(query)),
  )

  const setQuery = (next: Record<string, string | undefined>) => {
    const merged = { ...Object.fromEntries(params), ...next }
    setParams(
      Object.fromEntries(Object.entries(merged).filter(([k, v]) => v && !(k === 'kind' && v === 'all'))) as Record<
        string,
        string
      >,
      { replace: true },
    )
  }

  const replace = (account: AdminAccount) => setAccounts(all.map((a) => (a.id === account.id ? account : a)))

  async function reset(account: AdminAccount) {
    if (open?.step === 'confirm' && open.busy) return
    setOpen({ accountId: account.id, step: 'confirm', busy: true })
    const result = await resetAccountPassword(account.id)
    if (result.ok) {
      setOpen({ accountId: account.id, step: 'temporary', loginId: result.loginId, password: result.temporaryPassword })
      // 잠금도 함께 풀리고, 다음 로그인 때 바꿔야 하는 상태가 된다
      replace({ ...account, locked: false, lockedUntil: null, failedLoginCount: 0, mustChangePassword: true })
    } else if (result.failure === 'SESSION_EXPIRED') onSessionExpired()
    else setOpen({ accountId: account.id, step: 'confirm', busy: false, error: t.errors[result.failure] })
  }

  async function unlock(account: AdminAccount) {
    if (unlocking) return
    setUnlocking(account.id)
    setMessage(undefined)
    const result = await unlockAccount(account.id)
    setUnlocking(undefined)
    if (result.ok) {
      replace(result.account)
      setMessage({ tone: 'info', text: t.unlocked(account.loginId) })
    } else if (result.failure === 'SESSION_EXPIRED') onSessionExpired()
    else setMessage({ tone: 'error', text: t.errors.NETWORK })
  }

  return (
    <main className="mx-auto w-full max-w-6xl px-6 pt-10 pb-20 md:px-10">
      <TextButton label={t.back} onClick={onBack} />
      <div className="mt-4 flex flex-col gap-2">
        <p className="font-semibold text-water-deep">{t.eyebrow}</p>
        <h1 className="text-title text-ink">{t.title}</h1>
        <p className="max-w-2xl text-ink-soft">{t.body}</p>
      </div>

      <div className="mt-6 flex flex-col gap-4" aria-live="polite">
        {failed && <Notice tone="error">{t.loadFailed}</Notice>}
        {message && <Notice tone={message.tone}>{message.text}</Notice>}
      </div>

      {accounts && (
        <section className="mt-8 flex flex-col gap-4" aria-label={t.eyebrow}>
          <ChoiceButtons
            legend={t.kindLegend}
            columns={3}
            options={KINDS.map((k) => ({ value: k, label: t.kind[k](inBuilding.filter(matchesKind[k]).length) }))}
            value={kind}
            onChange={(k) => setQuery({ kind: k })}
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
              autoComplete="off"
              autoCapitalize="none"
              spellCheck={false}
              maxLength={50}
              value={params.get('q') ?? ''}
              onChange={(e) => setQuery({ q: e.target.value })}
            />
          </div>

          <p className="mt-2 text-ink-soft">{shown.length === 0 ? t.none : t.showing(shown.length)}</p>
          {shown.length > 0 && (
            <div className="overflow-x-auto rounded-card bg-white">
              <table className="w-full min-w-[56rem] border-collapse text-left">
                <caption className="sr-only">{t.eyebrow}</caption>
                <thead>
                  <tr className="border-b-2 border-water-mist text-ink-soft">
                    <th scope="col" className="px-5 py-3 font-semibold">
                      {t.columns.loginId}
                    </th>
                    <th scope="col" className="px-5 py-3 font-semibold">
                      {t.columns.who}
                    </th>
                    <th scope="col" className="px-5 py-3 font-semibold">
                      {t.columns.status}
                    </th>
                    <th scope="col" className="px-5 py-3 font-semibold">
                      {t.columns.lastLogin}
                    </th>
                    <th scope="col" className="px-5 py-3 font-semibold">
                      {t.columns.actions}
                    </th>
                  </tr>
                </thead>
                <tbody>
                  {shown.map((a) => (
                    <Fragment key={a.id}>
                      <tr className="border-b border-water-mist">
                        <th scope="row" className="px-5 py-3 font-semibold">
                          {a.loginId}
                        </th>
                        <td className="px-5 py-3 whitespace-nowrap">
                          {a.building && a.unitNo
                            ? t.unit(a.building, a.unitNo)
                            : `${t.role[a.role]}${a.displayName ? ` · ${a.displayName}` : ''}`}
                        </td>
                        <td className="px-5 py-3">
                          <AccountStatus account={a} />
                        </td>
                        <td className="px-5 py-3 whitespace-nowrap text-ink-soft">
                          {a.lastLoginAt ? dateTime(a.lastLoginAt) : t.neverLoggedIn}
                        </td>
                        <td className="px-5 py-1">
                          <div className="flex flex-wrap gap-x-6">
                            <TextButton
                              label={t.reset}
                              onClick={() => {
                                setMessage(undefined)
                                setOpen({ accountId: a.id, step: 'confirm', busy: false })
                              }}
                            />
                            {a.locked && (
                              <TextButton
                                label={unlocking === a.id ? t.unlockBusy : t.unlock}
                                onClick={() => unlock(a)}
                              />
                            )}
                          </div>
                        </td>
                      </tr>
                      {open?.accountId === a.id && (
                        <tr className="border-b border-water-mist bg-water-clear">
                          <td colSpan={5} className="px-5 py-5">
                            {open.step === 'confirm' ? (
                              <div className="flex max-w-2xl flex-col gap-4">
                                <Notice tone="attention">{t.confirmReset(a.loginId)}</Notice>
                                {open.error && <Notice tone="error">{open.error}</Notice>}
                                <div className="grid gap-3 md:grid-cols-2">
                                  <SecondaryButton label={t.cancel} onClick={() => setOpen(undefined)} />
                                  <PrimaryButton
                                    inline
                                    type="button"
                                    label={t.confirmYes}
                                    busy={open.busy}
                                    busyLabel={t.confirmBusy}
                                    onClick={() => reset(a)}
                                  />
                                </div>
                              </div>
                            ) : (
                              <TemporaryPassword
                                loginId={open.loginId}
                                password={open.password}
                                onDone={() => setOpen(undefined)}
                              />
                            )}
                          </td>
                        </tr>
                      )}
                    </Fragment>
                  ))}
                </tbody>
              </table>
            </div>
          )}
        </section>
      )}
    </main>
  )
}

/** 상태는 글자와 모양을 함께: 잠김은 황동 점, 바꾸기 전은 빈 동그라미 */
function AccountStatus({ account: a }: { account: AdminAccount }) {
  if (a.locked && a.lockedUntil) {
    return (
      <span className="flex items-center gap-2 font-semibold text-brass-text">
        <span aria-hidden="true" className="size-2.5 shrink-0 rounded-full bg-brass" />
        {t.status.locked(dateTime(a.lockedUntil))}
      </span>
    )
  }
  if (a.mustChangePassword) {
    return (
      <span className="flex items-center gap-2">
        <span aria-hidden="true" className="size-2.5 shrink-0 rounded-full border-2 border-line" />
        {t.status.mustChange}
      </span>
    )
  }
  if (a.failedLoginCount > 0) return <span className="text-ink-soft">{t.status.failed(a.failedLoginCount)}</span>
  return <span className="text-ink-soft">{t.status.normal}</span>
}

/** 임시 비밀번호. 네 자리씩 띄워 크게. 불러 주거나 받아 적기 쉽다 */
function TemporaryPassword({ loginId, password, onDone }: { loginId: string; password: string; onDone: () => void }) {
  const groups = password.match(/.{1,4}/g) ?? [password]
  return (
    <div className="flex max-w-2xl flex-col gap-4">
      <h2 className="text-lead font-bold">{t.temporaryTitle(loginId)}</h2>
      <p
        className="rounded-control bg-ink px-6 py-4 text-meter tracking-widest text-white tabular-nums"
        aria-label={password.split('').join(' ')}
      >
        {groups.join(' ')}
      </p>
      <Notice tone="info">{t.temporaryBody}</Notice>
      <div className="md:w-80">
        <PrimaryButton inline type="button" label={t.temporaryDone} onClick={onDone} />
      </div>
    </div>
  )
}
