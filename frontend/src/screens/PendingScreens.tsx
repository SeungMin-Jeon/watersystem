import { useState, type FormEvent } from 'react'
import { logout, type Me } from '../api'
import { Notice } from '../components/Notice'
import { PrimaryButton } from '../components/PrimaryButton'
import { Screen } from '../components/Screen'
import { texts } from '../texts'
import { useFlash } from '../useFlash'

// 아직 만들지 않은 화면의 자리. 해당 화면을 만들면 이 파일에서 지운다.

type Props = {
  eyebrow: string
  me: Me
  onChangePassword: () => void
  onLoggedOut: () => void
}

/** 로그인 다음 화면(입주민 P3, 경비원 P5, 관리자 P6)의 자리 */
export function SignedInPending({ eyebrow, me, onChangePassword, onLoggedOut }: Props) {
  const t = texts.signedInPending
  const flash = useFlash()
  const [busy, setBusy] = useState(false)
  const title =
    me.role === 'RESIDENT' && me.buildingName && me.unitNo
      ? t.titleResident(me.buildingName, me.unitNo)
      : me.role === 'GUARD'
        ? t.titleGuard
        : t.titleAdmin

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
      <div className="mt-8 flex flex-col gap-4">
        {flash === 'passwordChanged' && <Notice tone="info">{texts.passwordChange.done}</Notice>}
        <Notice tone="info">{t.notReady}</Notice>
        <button
          type="button"
          onClick={onChangePassword}
          className="min-h-12 cursor-pointer self-start font-semibold text-water-deep underline underline-offset-4"
        >
          {t.changePassword}
        </button>
      </div>
      <PrimaryButton label={texts.logout} busy={busy} busyLabel={texts.logoutBusy} />
    </Screen>
  )
}
