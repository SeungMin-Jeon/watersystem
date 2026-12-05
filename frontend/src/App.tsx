import { useEffect, useState } from 'react'
import { fetchApartment, fetchMe, type ApartmentInfo, type Me } from './api'
import { Notice } from './components/Notice'
import { PrimaryButton } from './components/PrimaryButton'
import { Screen } from './components/Screen'
import { LoginScreen } from './screens/LoginScreen'
import { PasswordChangePending, SignedInPending } from './screens/PendingScreens'
import { texts } from './texts'

type State =
  | { status: 'loading' }
  | { status: 'failed' }
  | { status: 'ready'; apartment: ApartmentInfo; me: Me | null }

/**
 * 처음 열면 아파트 정보와 로그인 상태를 함께 받아 온다.
 * - 로그인 안 됨 → 로그인(R1)
 * - 비밀번호를 바꿔야 함 → 비밀번호 변경(R7, 지금은 자리만)
 * - 로그인 됨 → 다음 화면(지금은 자리만)
 *
 * 화면이 몇 개 없어 주소(URL)별로 나누지 않고 상태로 고른다. 화면이 늘어나면 주소별로 나눈다.
 */
function App() {
  const [state, setState] = useState<State>({ status: 'loading' })
  // 몇 번째로 불러오는지. "다시 불러오기"를 누르면 1 늘어나고, 그러면 아래 effect 가 다시 받아 온다
  const [attempt, setAttempt] = useState(0)

  useEffect(() => {
    // 화면이 사라진 뒤 늦게 온 응답은 버린다
    let ignore = false
    Promise.all([fetchApartment(), fetchMe()]).then(
      ([apartment, me]) => {
        if (ignore) return
        document.title = texts.appTitle(apartment.apartmentName)
        setState({ status: 'ready', apartment, me })
      },
      () => {
        if (!ignore) setState({ status: 'failed' })
      },
    )
    return () => {
      ignore = true
    }
  }, [attempt])

  if (state.status === 'loading') {
    // 대부분 순식간에 끝나므로 빙글빙글 표시를 띄우지 않는다. 깜빡임이 오히려 눈을 피로하게 한다
    return null
  }

  if (state.status === 'failed') {
    const t = texts.loadFailed
    return (
      <Screen
        title={t.title}
        onSubmit={(e) => {
          e.preventDefault()
          setState({ status: 'loading' })
          setAttempt(attempt + 1)
        }}
      >
        <div className="mt-8">
          <Notice tone="error">{t.body}</Notice>
        </div>
        <PrimaryButton label={t.retry} />
      </Screen>
    )
  }

  const { apartment, me } = state
  const setMe = (next: Me | null) => setState({ status: 'ready', apartment, me: next })
  const eyebrow = texts.login.eyebrow(apartment.apartmentName)

  if (!me) return <LoginScreen apartment={apartment} onLoggedIn={setMe} />
  if (me.mustChangePassword) return <PasswordChangePending eyebrow={eyebrow} me={me} onLoggedOut={() => setMe(null)} />
  return <SignedInPending eyebrow={eyebrow} me={me} onLoggedOut={() => setMe(null)} />
}

export default App
