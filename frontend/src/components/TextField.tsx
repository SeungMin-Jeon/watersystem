import { useId, type ComponentProps } from 'react'
import { Notice } from './Notice'

type Props = Omit<ComponentProps<'input'>, 'id' | 'className'> & {
  /** 칸 위에 늘 보이는 이름표 */
  label: string
  /** 칸 아래 안내 (예: 무엇을 어떻게 적는지) */
  hint?: string
  /** 칸 아래 오류. 있으면 칸 테두리도 빨갛게 바뀐다 */
  error?: string
  /** 칸 안 오른쪽에 붙는 글자 (예: 501 '호'). 문 앞에 적힌 모양과 같게 한다 */
  suffix?: string
  /** 칸 안 오른쪽의 작은 버튼 (예: 비밀번호 '보기') */
  action?: { label: string; onClick: () => void; pressed: boolean }
}

/**
 * 이름표가 있는 입력칸.
 *
 * - 이름표는 칸 안의 흐린 글씨(placeholder)로 두지 않고 칸 위에 늘 보이게 둔다. 칸 안 글씨는 적기 시작하면 사라져서
 *   "여기가 뭘 적는 칸이었지?"를 기억해야 하고, 흐려서 잘 보이지도 않는다.
 * - 칸 높이 56px: 손끝이 떨려도 옆 칸을 잘못 누르지 않는다. 주 버튼과 높이·모서리가 같아 "손으로 다루는 것"끼리 한 모양이다.
 * - 적은 글자는 20px 로 본문보다 크다. 내가 적은 것이 맞는지 다시 보기 쉽다.
 * - 테두리는 남긴다. 선을 줄이는 원칙(4)이 있지만 "여기에 적는다"는 경계는 이유가 있는 선이다.
 */
export function TextField({ label, hint, error, suffix, action, ...inputProps }: Props) {
  const id = useId()
  const hintId = `${id}-hint`
  const errorId = `${id}-error`
  const describedBy = [error && errorId, hint && hintId].filter(Boolean).join(' ') || undefined

  return (
    <div className="flex flex-col gap-2">
      <label htmlFor={id} className="font-semibold text-ink">
        {label}
      </label>
      <div className="relative">
        <input
          id={id}
          aria-invalid={error ? true : undefined}
          aria-describedby={describedBy}
          className={[
            'h-14 w-full rounded-control border-2 bg-white px-4 text-lead text-ink',
            'transition-[border-color,box-shadow] duration-150',
            // 칸을 누르면 깊은 물빛 테두리와 옅은 물결 띠로 "지금 여기에 적는다"를 알려 준다
            'focus-visible:outline-none focus:border-water-deep focus:ring-4 focus:ring-water-deep/20',
            error ? 'border-error' : 'border-line',
            suffix || action ? 'pr-24' : '',
          ].join(' ')}
          {...inputProps}
        />
        {suffix && (
          <span
            aria-hidden="true"
            className="pointer-events-none absolute inset-y-0 right-5 flex items-center text-lead text-ink-soft"
          >
            {suffix}
          </span>
        )}
        {action && (
          <button
            type="button"
            aria-pressed={action.pressed}
            onClick={action.onClick}
            // 칸 높이를 다 쓰는 버튼이라 손끝으로 누르기 쉽다. 글자는 깊은 물빛으로 "누를 수 있다"를 알린다
            className="absolute inset-y-1 right-1 cursor-pointer rounded-[0.75rem] px-4 font-semibold text-water-deep hover:bg-water-mist"
          >
            {action.label}
          </button>
        )}
      </div>
      {/* 오류가 안내보다 칸에 가깝다. 지금 고쳐야 할 것이 먼저 눈에 들어온다 */}
      {error && (
        <Notice tone="error" id={errorId}>
          {error}
        </Notice>
      )}
      {hint && (
        <Notice tone="info" id={hintId}>
          {hint}
        </Notice>
      )}
    </div>
  )
}
