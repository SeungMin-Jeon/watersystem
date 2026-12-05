import type { ComponentProps } from 'react'

type Props = Omit<ComponentProps<'button'>, 'className' | 'children' | 'disabled'> & {
  label: string
  /** 서버에 보내는 중이면 true. 버튼 글자가 busyLabel 로 바뀌고, 다시 눌러도 두 번 보내지 않는다 */
  busy?: boolean
  busyLabel?: string
  /** 화면 아래에 붙이지 않고 그 자리에 둔다. 목록 가운데에 펼쳐지는 작은 입력(세대 상세의 고치기)에 쓴다 */
  inline?: boolean
}

/**
 * 화면의 주 버튼. 한 화면에 하나만 둔다 (원칙 7).
 *
 * - 폰에서는 화면 아래(엄지가 닿는 자리)에 붙어 있다. 내용이 길어 내려도 따라온다. 한 손에 장바구니를 들었어도 누를 수 있다.
 * - PC(넓은 화면)에서는 아래에 붙이지 않고 입력칸 바로 밑에 둔다. 마우스는 엄지와 달리 화면 아래가 멀다.
 * - 높이 56px, 전체 너비: 떨리는 손끝으로도 빗나가지 않는다.
 * - 회색으로 꺼 두지(disabled) 않는다. 꺼진 버튼은 왜 안 눌리는지 알려 주지 않는다. 대신 누르면 무엇이 빠졌는지 칸 아래에 알려 준다.
 * - 아래 고정 영역의 바닥 여백은 아이폰 홈 막대 높이(safe-area)를 피한다.
 */
export function PrimaryButton({
  label,
  busy = false,
  busyLabel,
  inline = false,
  type = 'submit',
  onClick,
  ...buttonProps
}: Props) {
  return (
    <div
      className={
        inline
          ? ''
          : [
        'sticky bottom-0 -mx-6 mt-auto px-6 pt-6',
        'pb-[max(1.5rem,env(safe-area-inset-bottom))]',
        // 내용이 버튼 아래로 지나갈 때 글자가 버튼과 겹쳐 보이지 않도록 바탕색으로 서서히 덮는다
        'bg-linear-to-t from-water-clear from-70% to-water-clear/0',
        'md:static md:mx-0 md:mt-10 md:bg-none md:p-0',
            ].join(' ')
      }
    >
      <button
        type={type}
        aria-busy={busy || undefined}
        onClick={(event) => {
          if (busy) {
            event.preventDefault()
            return
          }
          onClick?.(event)
        }}
        className={[
          'h-14 w-full rounded-control text-lead font-semibold text-white',
          // 누르는 동안 한 단계 짙어지고 살짝 눌린다. "눌렸나?" 하는 불안을 없앤다
          'transition-[background-color,scale] duration-100 active:scale-[0.98] active:bg-water-deeper',
          busy ? 'cursor-progress bg-water-deeper' : 'cursor-pointer bg-water-deep hover:bg-water-deeper',
        ].join(' ')}
        {...buttonProps}
      >
        {busy && busyLabel ? busyLabel : label}
      </button>
    </div>
  )
}
