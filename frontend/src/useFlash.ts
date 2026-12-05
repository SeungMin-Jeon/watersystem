import { useEffect, useState } from 'react'
import { useLocation } from 'react-router'

/** 다른 페이지로 갈 때 함께 넘기는 한 번짜리 안내의 종류 */
export type Flash = 'passwordChanged' | 'sessionExpired'

/** 페이지를 옮길 때 navigate(path, { state }) 에 넣는 값 */
export type FlashState = { flash?: Flash }

/**
 * 페이지에 들어올 때 넘겨받은 한 번짜리 안내 (예: "비밀번호를 바꿨어요").
 *
 * 안내는 이 페이지에 있는 동안 보이고, 브라우저 방문 기록에서는 바로 지운다.
 * 지우지 않으면 나중에 뒤로·앞으로 가기로 이 기록에 돌아올 때마다 같은 안내가 또 떠서, 방금 무슨 일이 일어난 것처럼 헷갈린다.
 *
 * 쓰는 페이지는 방문 기록마다 새로 그려야 한다 (App 에서 key={location.key}). 그래야 다른 기록으로 옮겨 갈 때 안내가 따라오지 않는다.
 */
export function useFlash(): Flash | undefined {
  const location = useLocation()
  // 처음 들어온 순간의 값만 기억한다. 아래에서 방문 기록을 지워도 이 페이지에 있는 동안은 그대로 보인다
  const [flash] = useState(() => (location.state as FlashState | null)?.flash)

  useEffect(() => {
    // react-router 의 navigate 로 지우면 기록이 새것으로 바뀌어(key 가 바뀜) 페이지가 다시 그려지고 안내가 바로 사라진다.
    // 그래서 지금 기록은 그대로 두고, 그 안에 실린 값(usr)만 브라우저 기능으로 비운다
    if (flash) window.history.replaceState({ ...window.history.state, usr: null }, '')
  }, [flash])

  return flash
}
