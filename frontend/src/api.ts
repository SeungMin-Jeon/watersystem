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

// ── 검침값 (P3) ──

/** 값을 누가 적었는지 (D-010). 서버의 WrittenBy 와 같다 */
export type WrittenBy = 'RESIDENT' | 'OFFICE_PROXY' | 'OFFICE_EDITED' | 'AUTO' | 'BASELINE'

/** 적는 기간 전 / 적는 기간 / 기한 지남 */
export type Phase = 'BEFORE_OPEN' | 'OPEN' | 'CLOSED'

/** GET /api/resident/reading: 입주민의 이번 달 상황 */
export type ResidentReading = {
  buildingName: string
  unitNo: string
  /** 단위 이름 (m³) */
  unitLabel: string
  /** 계량기 자릿수 (4) */
  meterDigits: number
  /** 비어 있으면 관리사무소가 아직 이번 달 회차를 만들지 않았다 */
  period: {
    /** 2026-12 */
    yearMonth: string
    opensAt: string
    deadlineAt: string
    /** 안 내면 자동으로 적히는 날 (2026-12-13). 부과를 쓰지 않으면 비어 있다 */
    penaltyDate: string | null
    penaltyAmount: number | null
    phase: Phase
  } | null
  reading: {
    value: number
    writtenBy: WrittenBy
    submittedAt: string
    updatedAt: string
    /** 지난달보다 작아 관리사무소가 살펴볼 값 (D-012) */
    needsReview: boolean
  } | null
  previous: { yearMonth: string; value: number } | null
  /** 지금 적거나 고칠 수 있는지 (적는 기간이고, 관리사무소가 적은 값이 아님) */
  canWrite: boolean
}

/** 로그인 시간이 지나 서버가 거절했다. 화면은 로그인 화면으로 보낸다 */
export class SessionExpiredError extends Error {}

export async function fetchResidentReading(): Promise<ResidentReading> {
  return getJson('/api/resident/reading')
}

/** GET /api/resident/reading/history: 한 해의 달마다 기록 (P4) */
export type ResidentHistory = {
  buildingName: string
  unitNo: string
  unitLabel: string
  meterDigits: number
  year: number
  /** 볼 수 있는 가장 이른 해와 올해. "작년 보기"를 보여 줄지 정한다 */
  firstYear: number
  thisYear: number
  months: {
    yearMonth: string
    /** 비어 있으면 그달 기록이 없다 */
    value: number | null
    /** 그달 쓴 양. 직전 기록이 없거나 값이 줄었으면 비어 있다 */
    usage: number | null
    writtenBy: WrittenBy | null
    needsReview: boolean
  }[]
}

export async function fetchResidentHistory(year?: number): Promise<ResidentHistory> {
  return getJson(`/api/resident/reading/history${year ? `?year=${year}` : ''}`)
}

/** GET /api/guard/status: 이번 달 전 세대 (P5). 경비원·관리자가 본다 */
export type GuardStatus = {
  yearMonth: string
  /** 비어 있으면 관리사무소가 아직 이번 달 회차를 만들지 않았다 */
  deadlineAt: string | null
  phase: Phase | null
  /** 서버가 이 목록을 만든 시각 */
  loadedAt: string
  meterDigits: number
  /** 동·호수 순서 */
  units: {
    building: string
    unitNo: string
    floor: number
    /** 비어 있으면 아직 안 낸 집 */
    value: number | null
    submittedAt: string | null
    writtenBy: WrittenBy | null
  }[]
}

export async function fetchGuardStatus(): Promise<GuardStatus> {
  return getJson('/api/guard/status')
}

/** 확인 필요 이유 (D-012): 작아짐 / 갑자기 많이 늘어남 / 계량기가 한 바퀴 돎 */
export type ReviewReason = 'DECREASED' | 'LARGE_JUMP' | 'ROLLOVER'

/** GET /api/admin/status: 한 회차의 전 세대 (P6). 관리자만 본다 */
export type AdminStatus = {
  yearMonth: string
  /** 회차가 있는 달, 오래된 것부터 */
  months: string[]
  /** 비어 있으면 그달 회차가 없다 */
  phase: Phase | null
  opensAt: string | null
  deadlineAt: string | null
  /** 안 낸 집에 자동으로 적히는 날 (2026-12-13). 부과를 쓰지 않으면 비어 있다 */
  penaltyDate: string | null
  penaltyAmount: number | null
  /** 자동 부과를 마친 시각 */
  penaltyAppliedAt: string | null
  loadedAt: string
  unitLabel: string | null
  meterDigits: number
  units: {
    unitId: number
    building: string
    unitNo: string
    /** 비어 있으면 아직 안 낸 집 */
    value: number | null
    previousValue: number | null
    /** 이번 값 − 지난 값. 지난 값이 없거나 작아졌으면 비어 있다 */
    usage: number | null
    writtenBy: WrittenBy | null
    submittedAt: string | null
    updatedAt: string | null
    needsReview: boolean
    reviewReason: ReviewReason | null
  }[]
}

export async function fetchAdminStatus(month?: string): Promise<AdminStatus> {
  return getJson(month ? `/api/admin/status?month=${encodeURIComponent(month)}` : '/api/admin/status')
}

/** GET /api/admin/units/{unitId}: 한 집의 달마다 기록과 변경 이력 (P7). 관리자만 본다 */
export type UnitDetail = {
  unitId: number
  building: string
  unitNo: string
  residentLoginId: string | null
  unitLabel: string
  meterDigits: number
  /** 최근 달부터 */
  months: {
    yearMonth: string
    phase: Phase
    /** 비어 있으면 그달 기록이 없다 */
    value: number | null
    usage: number | null
    writtenBy: WrittenBy | null
    submittedAt: string | null
    updatedAt: string | null
    reviewStatus: 'NONE' | 'NEEDS_REVIEW' | 'RESOLVED' | null
    reviewReason: ReviewReason | null
  }[]
  /** 최근 것부터 50줄 */
  history: {
    at: string
    action: HistoryAction
    actorRole: 'RESIDENT' | 'GUARD' | 'ADMIN' | 'SYSTEM'
    actorLoginId: string | null
    yearMonth: string | null
    beforeValue: number | null
    afterValue: number | null
    reason: string | null
  }[]
}

export type HistoryAction =
  | 'READING_CREATE'
  | 'READING_UPDATE'
  | 'PROXY_ENTRY'
  | 'READING_REVIEW'
  | 'PASSWORD_RESET'
  | 'ACCOUNT_UNLOCK'

/** 세대 상세에서 값을 적거나 확인하지 못한 이유 */
export type UnitWriteFailure = 'INVALID_VALUE' | 'REASON_REQUIRED' | 'NOTHING_TO_REVIEW' | 'NETWORK' | 'SESSION_EXPIRED'

export async function fetchUnitDetail(unitId: string): Promise<UnitDetail> {
  return getJson(`/api/admin/units/${encodeURIComponent(unitId)}`)
}

/** 대신 적기(그달 기록 없음) 또는 고치기(기록 있음, 사유 필수) */
export async function writeUnitReading(
  unitId: number,
  yearMonth: string,
  value: number,
  reason: string,
): Promise<{ ok: true; detail: UnitDetail } | { ok: false; failure: UnitWriteFailure }> {
  return unitAction('PUT', `/api/admin/units/${unitId}/readings/${yearMonth}`, { value, reason })
}

/** "확인 필요"를 확인 완료로 */
export async function resolveUnitReview(
  unitId: number,
  yearMonth: string,
): Promise<{ ok: true; detail: UnitDetail } | { ok: false; failure: UnitWriteFailure }> {
  return unitAction('POST', `/api/admin/units/${unitId}/readings/${yearMonth}/review`)
}

async function unitAction(
  method: 'POST' | 'PUT',
  path: string,
  body?: unknown,
): Promise<{ ok: true; detail: UnitDetail } | { ok: false; failure: UnitWriteFailure }> {
  let res: Response
  try {
    res = await send(method, path, body)
  } catch {
    return { ok: false, failure: 'NETWORK' }
  }
  if (res.ok) return { ok: true, detail: await res.json() }
  if (res.status === 401) return { ok: false, failure: 'SESSION_EXPIRED' }
  const code = (await res.json().catch(() => null))?.code
  if (code === 'INVALID_VALUE' || code === 'REASON_REQUIRED' || code === 'NOTHING_TO_REVIEW') {
    return { ok: false, failure: code }
  }
  return { ok: false, failure: 'NETWORK' }
}

/** GET /api/admin/accounts: 모든 계정 (P8). 직원 먼저, 그다음 동·호수 순서 */
export type AdminAccount = {
  id: number
  loginId: string
  role: 'RESIDENT' | 'GUARD' | 'ADMIN'
  /** 입주민만 있다 */
  building: string | null
  unitNo: string | null
  /** 직원만 있다 */
  displayName: string | null
  locked: boolean
  lockedUntil: string | null
  failedLoginCount: number
  mustChangePassword: boolean
  lastLoginAt: string | null
}

export async function fetchAccounts(): Promise<AdminAccount[]> {
  return getJson('/api/admin/accounts')
}

/** 비밀번호 새로 만들기. 임시 비밀번호는 이 응답에서 한 번만 받는다 */
export async function resetAccountPassword(
  accountId: number,
): Promise<
  | { ok: true; loginId: string; temporaryPassword: string }
  | { ok: false; failure: 'SELF' | 'NETWORK' | 'SESSION_EXPIRED' }
> {
  let res: Response
  try {
    res = await send('POST', `/api/admin/accounts/${accountId}/password-reset`)
  } catch {
    return { ok: false, failure: 'NETWORK' }
  }
  if (res.ok) return { ok: true, ...(await res.json()) }
  if (res.status === 401) return { ok: false, failure: 'SESSION_EXPIRED' }
  const code = (await res.json().catch(() => null))?.code
  return { ok: false, failure: code === 'SELF' ? 'SELF' : 'NETWORK' }
}

export async function unlockAccount(
  accountId: number,
): Promise<{ ok: true; account: AdminAccount } | { ok: false; failure: 'NETWORK' | 'SESSION_EXPIRED' }> {
  let res: Response
  try {
    res = await send('POST', `/api/admin/accounts/${accountId}/unlock`)
  } catch {
    return { ok: false, failure: 'NETWORK' }
  }
  if (res.ok) return { ok: true, account: await res.json() }
  return { ok: false, failure: res.status === 401 ? 'SESSION_EXPIRED' : 'NETWORK' }
}

/** 이번 달 값을 내지 못한 이유. 서버의 ResidentReadingService.ErrorCode 와 같다 */
export type SubmitFailure =
  | { code: 'INVALID_VALUE' }
  | { code: 'NOT_OPEN' }
  | { code: 'ENTERED_BY_OFFICE' }
  | { code: 'SESSION_EXPIRED' }
  | { code: 'NETWORK' }

export async function submitReading(
  value: number,
): Promise<{ ok: true; reading: ResidentReading } | { ok: false; failure: SubmitFailure }> {
  let res: Response
  try {
    res = await send('PUT', '/api/resident/reading', { value })
  } catch {
    return { ok: false, failure: { code: 'NETWORK' } }
  }
  if (res.ok) return { ok: true, reading: await res.json() }
  if (res.status === 401) return { ok: false, failure: { code: 'SESSION_EXPIRED' } }
  const body = await res.json().catch(() => null)
  if (body?.code === 'INVALID_VALUE' || body?.code === 'NOT_OPEN' || body?.code === 'ENTERED_BY_OFFICE') {
    return { ok: false, failure: { code: body.code } }
  }
  return { ok: false, failure: { code: 'NETWORK' } }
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
  return send('POST', path, body)
}

/** 읽기 요청. 로그인 시간이 지났으면 SessionExpiredError, 그 밖의 실패는 ApiError */
async function getJson<T>(path: string): Promise<T> {
  const res = await request(path)
  if (res.status === 401) throw new SessionExpiredError()
  if (!res.ok) throw new ApiError(`${path} ${res.status}`)
  return res.json()
}

async function send(method: 'POST' | 'PUT', path: string, body?: unknown): Promise<Response> {
  let token = readCookie('XSRF-TOKEN')
  if (!token) {
    await request('/api/auth/csrf')
    token = readCookie('XSRF-TOKEN')
  }
  return request(path, {
    method,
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
