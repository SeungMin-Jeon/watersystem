import type { ReactNode } from 'react'

type Props = {
  /**
   * info: 알아 두면 좋은 것 (물 안개 면)
   * attention: 한 번 더 살펴볼 것 (황동 면). 잘못은 아니지만 확인해 주면 좋은 것 (예: 지난달보다 작아요)
   * error: 진짜 오류 (빨강, 아낀다)
   */
  tone: 'info' | 'attention' | 'error'
  /** 입력칸과 이어 줄 때 쓴다. 화면 읽기 프로그램이 칸을 읽은 뒤 이 상자를 이어서 읽는다 */
  id?: string
  children: ReactNode
}

/**
 * 안내·오류 상자. 관련된 칸이나 버튼 바로 아래에 둔다.
 *
 * - 잠깐 떴다 사라지는 알림(토스트)으로 만들지 않는다. 천천히 읽는 분이 다 읽기 전에 사라지면 무슨 일이었는지 알 수 없다.
 *   다음에 다시 시도할 때까지 그 자리에 남는다.
 * - 선으로 두르지 않고 옅은 면으로 구분한다 (원칙 4: 선이 많으면 서류처럼 긴장된다).
 * - 오류는 빨강만으로 알리지 않고 느낌표 모양을 함께 둔다. 빨강과 초록을 구분하기 어려운 분도 모양으로 안다.
 */
export function Notice({ tone, id, children }: Props) {
  if (tone === 'error') {
    return (
      // role="alert": 화면 읽기 프로그램이 오류가 생긴 순간 바로 읽어 준다
      <div id={id} role="alert" className="flex gap-3 rounded-control bg-error-soft px-4 py-3">
        <ErrorMark />
        <p className="text-ink">{children}</p>
      </div>
    )
  }
  if (tone === 'attention') {
    return (
      <div id={id} className="flex gap-3 rounded-control bg-brass-soft px-4 py-3">
        {/* 황동 점: 색을 구분하기 어려워도 "점이 있다"로 살펴볼 것임을 안다 */}
        <span aria-hidden="true" className="mt-[0.55em] size-2.5 shrink-0 rounded-full bg-brass" />
        <p className="text-ink">{children}</p>
      </div>
    )
  }
  return (
    <div id={id} className="rounded-control bg-water-mist px-4 py-3">
      <p className="text-ink">{children}</p>
    </div>
  )
}

/** 본문 한 줄 높이(28.8px)의 가운데에 오도록 위 여백을 둔다. 글자 크기를 키우면 함께 커진다 */
function ErrorMark() {
  return (
    <svg viewBox="0 0 24 24" aria-hidden="true" className="mt-[0.2em] size-[1.25em] shrink-0 text-error">
      <circle cx="12" cy="12" r="12" fill="currentColor" />
      <path d="M12 6.5v7" stroke="white" strokeWidth="2.6" strokeLinecap="round" />
      <circle cx="12" cy="17.6" r="1.5" fill="white" />
    </svg>
  )
}
