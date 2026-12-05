import type { ComponentProps } from 'react'

type Props = Omit<ComponentProps<'button'>, 'className' | 'children' | 'type'> & {
  label: string
}

/**
 * 글자만 있는 버튼 (예: 비밀번호 바꾸기, 로그아웃). 주 버튼과 겨루지 않도록 면 없이 밑줄 글자로 둔다.
 * 그래도 누르는 자리는 48px 높이를 지킨다.
 */
export function TextButton({ label, ...buttonProps }: Props) {
  return (
    <button
      type="button"
      className="min-h-12 cursor-pointer self-start font-semibold text-water-deep underline underline-offset-4"
      {...buttonProps}
    >
      {label}
    </button>
  )
}
