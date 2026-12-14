// 날짜·숫자를 화면에 보여 주는 모양. 문구가 아니라 모양이라 texts.ts 가 아닌 여기에 둔다.
// 서버는 시각을 세계 표준시(…Z)로 보낸다. 보여 줄 때는 휴대폰·PC 에 맞춰진 시간대로 바꾼다.

/** 12월 10일 */
export function monthDay(iso: string): string {
  const d = new Date(iso)
  return `${d.getMonth() + 1}월 ${d.getDate()}일`
}

/** 2026-12-13 (날짜만 있는 값) → 12월 13일 */
export function monthDayOfDate(date: string): string {
  const [, m, d] = date.split('-').map(Number)
  return `${m}월 ${d}일`
}

/** 12월 1일 오전 11:45 */
export function dateTime(iso: string): string {
  const d = new Date(iso)
  const hour = d.getHours()
  const ampm = hour < 12 ? '오전' : '오후'
  const h12 = hour % 12 === 0 ? 12 : hour % 12
  return `${monthDay(iso)} ${ampm} ${h12}:${String(d.getMinutes()).padStart(2, '0')}`
}

/** 2026-12 → 12월. 올해가 아니면 2025년 12월 */
export function monthLabel(yearMonth: string, today = new Date()): string {
  const [y, m] = yearMonth.split('-').map(Number)
  return y === today.getFullYear() ? `${m}월` : `${y}년 ${m}월`
}

/** 기한까지 남은 날 수. 기한 당일이면 0, 내일이면 1 (달력 날짜로 센다) */
export function daysUntil(iso: string, today = new Date()): number {
  const target = new Date(iso)
  const a = Date.UTC(today.getFullYear(), today.getMonth(), today.getDate())
  const b = Date.UTC(target.getFullYear(), target.getMonth(), target.getDate())
  return Math.round((b - a) / 86_400_000)
}

/** 날짜만 있는 값(2026-12-13)이 오늘보다 앞이면 true. 그날 당일은 아직 지나지 않은 것으로 본다 */
export function isPastDate(date: string, today = new Date()): boolean {
  const [y, m, d] = date.split('-').map(Number)
  return Date.UTC(y, m - 1, d) < Date.UTC(today.getFullYear(), today.getMonth(), today.getDate())
}

/** 계량기 숫자창 모양으로 앞을 0으로 채운다: 123 → 0123 */
export function meterDigits(value: number, digits: number): string {
  return String(value).padStart(digits, '0')
}
