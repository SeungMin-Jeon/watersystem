// 서버(Spring Boot) 호출. 개발 중에는 Vite 가 /api 를 8080 으로 넘겨 준다 (vite.config.ts).
// 서버는 문구가 아니라 코드(BAD_CREDENTIALS 등)만 보낸다. 화면 문구는 texts.ts 가 정한다 (D-017).

export type Role = 'RESIDENT' | 'GUARD' | 'ADMIN'

/** GET /api/auth/me, POST /api/auth/login 성공 응답 */
export type Me = {
  loginId: string
  role: Role
  /** 입주민만 있다 */
  buildingName: string | null
  unitNo: string | null
  /** true 면 비밀번호를 바꾸기 전까지 다른 화면을 쓸 수 없다 (D-021) */
  mustChangePassword: boolean
}

/** GET /api/public/apartment (D-025) */
export type ApartmentInfo = {
  apartmentName: string
  buildings: { name: string; loginIdPrefix: string }[]
  /** 비밀번호 최소 길이 (D-021). 비밀번호 변경 화면이 칸 아래에 미리 보여 준다 */
  passwordMinLength: number
}

/** 로그인 실패 이유. NETWORK 는 서버에 닿지 못했거나 서버가 예상하지 못한 답을 준 경우 */
export type LoginFailure =
  | { code: 'BAD_CREDENTIALS' }
  | { code: 'LOCKED'; lockMinutes: number }
  | { code: 'DISABLED' }
  | { code: 'NETWORK' }

export type LoginResult = { ok: true; me: Me } | { ok: false; failure: LoginFailure }

/** 서버에 닿지 못했거나 예상하지 못한 답 */
export class ApiError extends Error {}

export async function fetchApartment(): Promise<ApartmentInfo> {
  const res = await request('/api/public/apartment')
  if (!res.ok) throw new ApiError(`apartment ${res.status}`)
  return res.json()
}

/** 로그인되어 있으면 내 정보, 아니면 null */
export async function fetchMe(): Promise<Me | null> {
  const res = await request('/api/auth/me')
  if (res.status === 401) return null
  if (!res.ok) throw new ApiError(`me ${res.status}`)
  return res.json()
}

export async function login(loginId: string, password: string): Promise<LoginResult> {
  let res: Response
  try {
    res = await post('/api/auth/login', { loginId, password })
  } catch {
    return { ok: false, failure: { code: 'NETWORK' } }
  }
  if (res.ok) return { ok: true, me: await res.json() }
  if (res.status === 401) {
    const body = await res.json().catch(() => null)
    if (body?.code === 'BAD_CREDENTIALS' || body?.code === 'DISABLED') return { ok: false, failure: { code: body.code } }
    if (body?.code === 'LOCKED') return { ok: false, failure: { code: 'LOCKED', lockMinutes: body.lockMinutes } }
  }
  return { ok: false, failure: { code: 'NETWORK' } }
}

/**
 * 비밀번호 변경 실패 이유 (D-021). 서버의 PasswordChangeService.ErrorCode 와 같다.
 * SESSION_EXPIRED 는 로그인 시간이 지난 경우, NETWORK 는 서버에 닿지 못한 경우다.
 */
export type PasswordChangeFailure =
  | { code: 'CURRENT_PASSWORD_MISMATCH' }
  | { code: 'SAME_AS_CURRENT' }
  | { code: 'TOO_SHORT'; minLength: number }
  | { code: 'TOO_LONG' }
  | { code: 'REPEATED_CHARACTERS' }
  | { code: 'SEQUENTIAL_CHARACTERS' }
  | { code: 'CONTAINS_ACCOUNT_INFO' }
  | { code: 'SESSION_EXPIRED' }
  | { code: 'NETWORK' }

const PASSWORD_CHANGE_CODES = new Set([
  'CURRENT_PASSWORD_MISMATCH',
  'SAME_AS_CURRENT',
  'TOO_SHORT',
  'TOO_LONG',
  'REPEATED_CHARACTERS',
  'SEQUENTIAL_CHARACTERS',
  'CONTAINS_ACCOUNT_INFO',
])

/** 성공하면 null, 실패하면 이유 */
export async function changePassword(
  currentPassword: string,
  newPassword: string,
): Promise<PasswordChangeFailure | null> {
  let res: Response
  try {
    res = await post('/api/auth/password', { currentPassword, newPassword })
  } catch {
    return { code: 'NETWORK' }
  }
  if (res.ok) return null
  if (res.status === 401) return { code: 'SESSION_EXPIRED' }
  if (res.status === 400) {
    const body = await res.json().catch(() => null)
    if (PASSWORD_CHANGE_CODES.has(body?.code)) return body as PasswordChangeFailure
  }
  return { code: 'NETWORK' }
}

export async function logout(): Promise<void> {
  const res = await post('/api/auth/logout')
  if (!res.ok) throw new ApiError(`logout ${res.status}`)
}

// ── 내부 ──

async function request(path: string, init?: RequestInit): Promise<Response> {
  try {
    return await fetch(path, { credentials: 'same-origin', ...init })
  } catch (e) {
    throw new ApiError(String(e))
  }
}

/**
 * CSRF 방어(D-018): 서버가 준 XSRF-TOKEN 쿠키 값을 X-XSRF-TOKEN 머리글로 함께 보낸다.
 * 다른 사이트는 우리 쿠키를 읽을 수 없으므로 이 머리글을 만들 수 없다. 쿠키가 아직 없으면 먼저 받아 온다.
 * 로그인하면 서버가 토큰을 새로 바꿔 쿠키로 내려 주므로, 보낼 때마다 쿠키에서 새로 읽는다.
 */
async function post(path: string, body?: unknown): Promise<Response> {
  let token = readCookie('XSRF-TOKEN')
  if (!token) {
    await request('/api/auth/csrf')
    token = readCookie('XSRF-TOKEN')
  }
  return request(path, {
    method: 'POST',
    headers: {
      ...(body === undefined ? {} : { 'Content-Type': 'application/json' }),
      ...(token ? { 'X-XSRF-TOKEN': token } : {}),
    },
    body: body === undefined ? undefined : JSON.stringify(body),
  })
}

function readCookie(name: string): string | null {
  const match = document.cookie.split('; ').find((c) => c.startsWith(`${name}=`))
  return match ? decodeURIComponent(match.slice(name.length + 1)) : null
}
