import { useState } from 'react'
import { logout } from './api'

/**
 * 로그아웃 버튼의 동작. 누르는 동안 busy 가 true 다.
 * 로그아웃 요청이 실패해도 화면은 처음부터 다시 불러 서버의 실제 상태를 따른다.
 */
export function useLogout(onLoggedOut: () => void) {
  const [busy, setBusy] = useState(false)
  async function run() {
    if (busy) return
    setBusy(true)
    try {
      await logout()
      onLoggedOut()
    } catch {
      window.location.reload()
    }
  }
  return { busy, logout: run }
}
