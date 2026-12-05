import type { ComponentProps, ReactNode } from 'react'

type Props = Omit<ComponentProps<'form'>, 'className' | 'title'> & {
  /** 제목 위 작은 줄 (예: 욱일아파트 수도 검침). 어느 아파트의 무엇인지 */
  eyebrow?: string
  /** 화면마다 하나. 이 화면에서 할 일을 말한다 */
  title: string
  children: ReactNode
}

/**
 * 화면 한 장의 틀. 위에서부터 [작은 줄 → 제목 → 내용 → 아래 고정 주 버튼] 순서다.
 *
 * - 전체를 form 으로 둔다. 휴대폰 키보드의 "이동/완료"나 PC 의 Enter 로도 주 버튼을 누른 것과 같다.
 * - 폭은 최대 448px. PC 의 넓은 화면에서도 글줄이 너무 길어지지 않아 읽던 줄을 놓치지 않는다.
 * - PC 에서는 가운데에 모은다. 폰에서는 위에서부터 채우고 주 버튼은 아래에 붙인다.
 */
export function Screen({ eyebrow, title, children, ...formProps }: Props) {
  return (
    <form
      noValidate
      className="mx-auto flex min-h-dvh w-full max-w-md flex-col px-6 pt-14 md:justify-center md:py-16"
      {...formProps}
    >
      {eyebrow && <p className="mb-2 font-semibold text-water-deep">{eyebrow}</p>}
      <h1 className="text-title text-ink">{title}</h1>
      {children}
    </form>
  )
}
