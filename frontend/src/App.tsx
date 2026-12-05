import { startTransition, useEffect, useState } from 'react'
import { Navigate, Route, Routes, useLocation, useNavigate } from 'react-router'
import { fetchApartment, fetchMe, type ApartmentInfo, type Me } from './api'
import { Notice } from './components/Notice'
import { PrimaryButton } from './components/PrimaryButton'
import { Screen } from './components/Screen'
import { AccountsScreen } from './screens/AccountsScreen'
import { AdminScreen } from './screens/AdminScreen'
import { GuardScreen } from './screens/GuardScreen'
import { HistoryScreen } from './screens/HistoryScreen'
import { LoginScreen } from './screens/LoginScreen'
import { PasswordChangeScreen } from './screens/PasswordChangeScreen'
import { ReadingScreen } from './screens/ReadingScreen'
import { UnitDetailScreen } from './screens/UnitDetailScreen'
import { texts } from './texts'
import type { Flash, FlashState } from './useFlash'

type State =
  | { status: 'loading' }
  | { status: 'failed' }
  | { status: 'ready'; apartment: ApartmentInfo; me: Me | null }

/**
 * 처음 열면 아파트 정보와 로그인 상태를 함께 받아 온 뒤, 주소(URL)에 맞는 페이지를 보여 준다.
 *
 * 페이지마다 주소가 있다 (D-027 "한 페이지 = 주소 하나").
 * - 휴대폰의 뒤로 가기 버튼이 앱 안에서 한 페이지 뒤로 간다. 주소가 하나뿐이면 뒤로 가기가 앱을 닫아 버린다.
 * - 새로 고쳐도 보던 페이지에 그대로 있다.
 *
 * 들어갈 수 없는 주소로 오면 갈 곳으로 돌려보낸다.
 * - 로그인 안 됨 → /login
 * - 비밀번호를 꼭 바꿔야 함 → /password (바꾸기 전에는 다른 페이지로 갈 수 없다, D-021)
 * - 로그인 됨 → / (역할별 첫 페이지: 입주민 P3 검침값 입력, 경비원 P5 세대 현황, 관리자 P6 검침 현황)
 */
function App() {
  const [state, setState] = useState<State>({ status: 'loading' })
  // 몇 번째로 불러오는지. "다시 불러오기"를 누르면 1 늘어나고, 그러면 아래 effect 가 다시 받아 온다
  const [attempt, setAttempt] = useState(0)
  const navigate = useNavigate()
  const location = useLocation()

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
  const eyebrow = texts.login.eyebrow(apartment.apartmentName)
  /**
   * 로그인 상태를 바꾸면서 다른 페이지로 옮긴다.
   * - 두 가지를 한 번에(startTransition) 반영한다. 따로 반영하면 상태만 먼저 바뀐 순간에 아래 Navigate 가
   *   안내 없이 먼저 옮겨 버려, "로그인 시간이 지났어요" 같은 안내가 사라진다.
   * - replace: 방문 기록에 쌓지 않는다. 로그인한 뒤 뒤로 가기로 로그인 화면에 돌아가지 않게 한다.
   */
  const switchTo = (me: Me | null, path: string, flash?: Flash) =>
    startTransition(() => {
      setState({ status: 'ready', apartment, me })
      navigate(path, { replace: true, state: flash ? ({ flash } satisfies FlashState) : undefined })
    })
  const loggedOut = () => switchTo(null, '/login')
  const sessionExpired = () => switchTo(null, '/login', 'sessionExpired')

  return (
    <Routes>
      <Route
        path="/login"
        element={
          me ? (
            <Navigate to="/" replace />
          ) : (
            <LoginScreen
              // 방문 기록마다 새로 그린다. 한 번짜리 안내(useFlash)가 다른 기록으로 따라가지 않게 한다
              key={location.key}
              apartment={apartment}
              onLoggedIn={(next) => switchTo(next, next.mustChangePassword ? '/password' : '/')}
            />
          )
        }
      />
      <Route
        path="/password"
        element={
          !me ? (
            <Navigate to="/login" replace />
          ) : (
            <PasswordChangeScreen
              eyebrow={eyebrow}
              required={me.mustChangePassword}
              minLength={apartment.passwordMinLength}
              onChanged={() => switchTo({ ...me, mustChangePassword: false }, '/', 'passwordChanged')}
              onCancel={() => navigate('/', { replace: true })}
              onLoggedOut={loggedOut}
              onSessionExpired={sessionExpired}
            />
          )
        }
      />
      <Route
        path="/history"
        element={
          !me ? (
            <Navigate to="/login" replace />
          ) : me.mustChangePassword ? (
            <Navigate to="/password" replace />
          ) : me.role !== 'RESIDENT' ? (
            <Navigate to="/" replace />
          ) : (
            <HistoryScreen onBack={() => navigate('/')} onSessionExpired={sessionExpired} />
          )
        }
      />
      <Route
        path="/accounts"
        element={
          !me ? (
            <Navigate to="/login" replace />
          ) : me.mustChangePassword ? (
            <Navigate to="/password" replace />
          ) : me.role !== 'ADMIN' ? (
            <Navigate to="/" replace />
          ) : (
            <AccountsScreen onBack={() => navigate('/')} onSessionExpired={sessionExpired} />
          )
        }
      />
      <Route
        path="/units/:unitId"
        element={
          !me ? (
            <Navigate to="/login" replace />
          ) : me.mustChangePassword ? (
            <Navigate to="/password" replace />
          ) : me.role !== 'ADMIN' ? (
            <Navigate to="/" replace />
          ) : (
            <UnitDetailScreen
              key={location.pathname}
              // 검침 현황에서 왔으면 뒤로 가서 고른 거르기를 그대로 되살린다. 주소로 바로 왔으면 검침 현황으로
              onBack={() => (location.key === 'default' ? navigate('/') : navigate(-1))}
              onSessionExpired={sessionExpired}
            />
          )
        }
      />
      <Route
        path="*"
        element={
          !me ? (
            <Navigate to="/login" replace />
          ) : me.mustChangePassword ? (
            <Navigate to="/password" replace />
          ) : me.role === 'RESIDENT' ? (
            <ReadingScreen
              key={location.key}
              onHistory={() => navigate('/history')}
              onChangePassword={() => navigate('/password')}
              onLoggedOut={loggedOut}
              onSessionExpired={sessionExpired}
            />
          ) : me.role === 'GUARD' ? (
            // key 를 두지 않는다: 동·나누기를 바꿀 때마다 주소가 바뀌는데, 그때마다 새로 그리면 목록을 다시 받아 온다
            <GuardScreen
              onChangePassword={() => navigate('/password')}
              onLoggedOut={loggedOut}
              onSessionExpired={sessionExpired}
            />
          ) : (
            <AdminScreen
              onAccounts={() => navigate('/accounts')}
              onChangePassword={() => navigate('/password')}
              onLoggedOut={loggedOut}
              onSessionExpired={sessionExpired}
            />
          )
        }
      />
    </Routes>
  )
}

export default App
