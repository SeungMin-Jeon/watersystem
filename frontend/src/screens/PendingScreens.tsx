import { useState, type FormEvent, type ReactNode } from 'react'
import { logout, type Me } from '../api'
import { Notice } from '../components/Notice'
import { PrimaryButton } from '../components/PrimaryButton'
import { Screen } from '../components/Screen'
import { texts } from '../texts'

// 아직 만들지 않은 화면의 자리. 해당 화면을 만들면 이 파일에서 지운다.

type Props = { eyebrow: string; me: Me; onLoggedOut: () => void }

/** R7 비밀번호 변경 화면의 자리. 비밀번호를 바꿔야 하는 계정(D-021)은 로그인하면 여기로 온다. */
export function PasswordChangePending({ eyebrow, onLoggedOut }: Props) {
  const t = texts.passwordChangePending
  return (
    <LogoutScreen eyebrow={eyebrow} title={t.title} onLoggedOut={onLoggedOut}>
      <p className="mt-3 text-ink-soft">{t.body}</p>
      <div className="mt-8">
        <Notice tone="info">{t.notReady}</Notice>
      </div>
    </LogoutScreen>
  )
}

/** 로그인 다음 화면(입주민 R2, 경비원 G2, 관리자 A2)의 자리 */
export function SignedInPending({ eyebrow, me, onLoggedOut }: Props) {
  const t = texts.signedInPending
  const title =
    me.role === 'RESIDENT' && me.buildingName && me.unitNo
      ? t.titleResident(me.buildingName, me.unitNo)
      : me.role === 'GUARD'
        ? t.titleGuard
        : t.titleAdmin
  return (
    <LogoutScreen eyebrow={eyebrow} title={title} onLoggedOut={onLoggedOut}>
      <div className="mt-8">
        <Notice tone="info">{t.notReady}</Notice>
      </div>
    </LogoutScreen>
  )
}

function LogoutScreen({
  eyebrow,
  title,
  onLoggedOut,
  children,
}: {
  eyebrow: string
  title: string
  onLoggedOut: () => void
  children: ReactNode
}) {
  const [busy, setBusy] = useState(false)

  async function handleSubmit(event: FormEvent) {
    event.preventDefault()
    setBusy(true)
    try {
      await logout()
      onLoggedOut()
    } catch {
      // 로그아웃 요청이 실패해도 화면은 처음부터 다시 불러 서버의 실제 상태를 따른다
      window.location.reload()
    }
  }

  return (
    <Screen eyebrow={eyebrow} title={title} onSubmit={handleSubmit}>
      {children}
      <PrimaryButton label={texts.logout} busy={busy} busyLabel={texts.logoutBusy} />
    </Screen>
  )
}
