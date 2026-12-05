import { useId, type Ref } from 'react'
import { Notice } from './Notice'

type Option = { value: string; label: string }

type Props = {
  /** 무리 위에 늘 보이는 이름표 (예: 동) */
  legend: string
  options: Option[]
  value: string | undefined
  onChange: (value: string) => void
  error?: string
  /** 첫 번째 버튼. 빠진 값을 알려 줄 때 여기로 초점을 옮긴다 */
  firstRef?: Ref<HTMLInputElement>
  /** 한 줄에 몇 개 (기본 3: 동 버튼). 둘 중 하나를 고를 때는 2 */
  columns?: 2 | 3
  /** 이름표를 화면에는 숨기고 화면 읽기 프로그램에만 읽힌다 (제목이 이미 무엇을 고르는지 말할 때) */
  hideLegend?: boolean
  /** 넓은 화면(PC)에서는 모두 한 줄에 늘어놓는다. 버튼이 많아도(동 7개) 한눈에 보인다 */
  oneRowWhenWide?: boolean
}

/**
 * 여러 개 중 하나를 고르는 큰 버튼 (예: 가동 나동 다동).
 *
 * - 목록(드롭다운)으로 숨기지 않고 모두 펼쳐 둔다. 펼쳐진 목록은 한 번 더 눌러야 보이고, 작은 글씨로 스크롤해야 한다.
 *   동은 몇 개뿐이라 모두 보여도 화면이 넘치지 않는다.
 * - 고른 것은 깊은 물로 채운다. "물이 찼다 = 골랐다" (원칙 3). 색만이 아니라 채움과 비움의 차이라 색을 구분하기 어려워도 보인다.
 * - 속은 진짜 라디오 버튼이다. 화면 읽기 프로그램이 "동, 3개 중 1번째, 선택됨"처럼 읽고, 키보드 화살표로도 고를 수 있다.
 */
export function ChoiceButtons({ legend, options, value, onChange, error, firstRef, columns = 3, hideLegend, oneRowWhenWide }: Props) {
  const name = useId()
  const errorId = `${name}-error`

  return (
    <fieldset className="flex flex-col gap-2" aria-describedby={error ? errorId : undefined}>
      <legend className={hideLegend ? 'sr-only' : 'mb-2 font-semibold text-ink'}>{legend}</legend>
      <div
        className={[
          'grid gap-2',
          columns === 2 ? 'grid-cols-2' : 'grid-cols-3',
          oneRowWhenWide ? 'md:flex md:*:flex-1' : '',
        ].join(' ')}
      >
        {options.map((option, index) => (
          <label
            key={option.value}
            className={[
              'flex h-14 cursor-pointer items-center justify-center rounded-control border-2 text-lead font-semibold',
              'transition-[background-color,border-color,color,scale] duration-150 active:scale-[0.97]',
              'bg-white text-ink',
              error ? 'border-error' : 'border-line',
              'has-checked:border-water-deep has-checked:bg-water-deep has-checked:text-white',
              'has-focus-visible:outline-3 has-focus-visible:outline-offset-3 has-focus-visible:outline-water-deep',
            ].join(' ')}
          >
            <input
              ref={index === 0 ? firstRef : undefined}
              type="radio"
              name={name}
              value={option.value}
              checked={value === option.value}
              onChange={() => onChange(option.value)}
              className="sr-only"
            />
            {option.label}
          </label>
        ))}
      </div>
      {error && (
        <Notice tone="error" id={errorId}>
          {error}
        </Notice>
      )}
    </fieldset>
  )
}
