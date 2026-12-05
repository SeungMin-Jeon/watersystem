import type { ComponentProps } from 'react'

type Props = Omit<ComponentProps<'button'>, 'className' | 'children' | 'type'> & {
  label: string
}

/**
 * 주 버튼 옆의 다른 길 (예: "다시 적기"). 주 버튼과 같은 크기·모양이라 누르기 쉽지만,
 * 속이 비어 있어(테두리만) 주 버튼과 헷갈리지 않는다. "물이 찬 것 = 주 행동" (원칙 3).
 */
export function SecondaryButton({ label, ...buttonProps }: Props) {
  return (
    <button
      type="button"
      className={[
        'h-14 w-full cursor-pointer rounded-control border-2 border-water-deep bg-white text-lead font-semibold text-water-deep',
        'transition-[background-color,scale] duration-100 hover:bg-water-mist active:scale-[0.98]',
      ].join(' ')}
      {...buttonProps}
    >
      {label}
    </button>
  )
}
