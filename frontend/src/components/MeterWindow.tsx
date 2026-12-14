import { useId, type Ref } from 'react'

/** 자리 이름: 오른쪽부터 일·십·백·천 … */
const PLACE_NAMES = ['일', '십', '백', '천', '만', '십만', '백만', '천만', '억']

type Props = {
  /** 계량기 자릿수 (설정 값, 욱일은 4) */
  digits: number
  /** 지금까지 적은 숫자 (앞에서부터). 보기만 할 때는 앞을 0으로 채운 값 */
  value: string
  /** 있으면 적을 수 있는 숫자창, 없으면 보기만 하는 숫자창 */
  onChange?: (value: string) => void
  /** 화면 읽기 프로그램이 읽는 이름 (예: 계량기 숫자 4자리) */
  label: string
  /** 칸 아래 안내·오류와 이어 준다 */
  describedBy?: string
  invalid?: boolean
  inputRef?: Ref<HTMLInputElement>
  /** 칸 아래에 천·백·십·일 자리 이름을 보여 줄지 */
  showPlaces?: boolean
  /**
   * 지금은 적을 수 없는 숫자창 (적는 날 전, 기한 지남). 없애지 않고 흐리게 보여 준다.
   * 매달 같은 자리에 같은 모양이 있어야 "고장 났나?" 하지 않고, 이번 달 칸이 비어 있다는 사실도 그대로 보인다 (D-040)
   */
  locked?: boolean
}

/**
 * 계량기 숫자창 (P3, 원칙 1·8). 어두운 창에 흰 숫자 칸이 계량기처럼 나란히 있다.
 *
 * - 실제 계량기와 같은 모양이라, 계량기와 폰을 칸끼리 짝지어 옮겨 적기만 하면 된다 (철학 ③).
 * - 칸 아래 천·백·십·일: 앞자리 0을 빠뜨리거나 자리를 밀려 적지 않게 한다.
 * - 속은 숫자 칸 하나(input)다. 칸을 누르면 숫자 자판이 뜨고, 지우기 키도 그대로 된다. 화면 읽기 프로그램도 보통 입력칸으로 읽는다.
 * - 숫자를 누르면 그 칸에서 아래에서 위로 굴러 올라온다 (0.2초, "동작 줄이기"를 켜면 움직이지 않음).
 * - 다음에 적을 칸 아래에 물빛 막대가 깜빡여 "여기 차례"를 알려 준다.
 */
export function MeterWindow({
  digits,
  value,
  onChange,
  label,
  describedBy,
  invalid,
  inputRef,
  showPlaces = true,
  locked = false,
}: Props) {
  const id = useId()
  const editable = onChange !== undefined
  const cells = Array.from({ length: digits }, (_, i) => value[i] ?? '')
  const nextIndex = value.length < digits ? value.length : -1

  return (
    // 잠겼으면 흐리게: 누를 수 없다는 것이 보이되 모양은 그대로 (바로 아래에 까닭을 적는다)
    <div className={['flex flex-col gap-2', locked ? 'opacity-45' : ''].join(' ')}>
      <div
        className={[
          'relative flex gap-2 rounded-card bg-ink p-3',
          // 틀렸을 때 빨간 테두리. 숫자창 자체는 늘 어둡게 둔다 (계량기 모양을 지킨다)
          invalid ? 'outline-3 outline-offset-2 outline-error' : '',
          editable ? 'has-focus-visible:outline-3 has-focus-visible:outline-offset-3 has-focus-visible:outline-water-deep' : '',
        ].join(' ')}
      >
        {cells.map((digit, i) => (
          <div
            key={i}
            aria-hidden="true"
            className="relative flex h-20 flex-1 items-center justify-center overflow-hidden rounded-[0.75rem] bg-white/10"
          >
            {digit && (
              // key 에 숫자를 넣어, 숫자가 바뀔 때마다 새로 그려지며 굴러 올라온다
              <span key={`${i}-${digit}`} className="text-meter text-white motion-safe:animate-roll">
                {digit}
              </span>
            )}
            {editable && i === nextIndex && (
              <span className="absolute inset-x-4 bottom-3 h-1 rounded-full bg-water-clear motion-safe:animate-pulse" />
            )}
          </div>
        ))}
        {editable && (
          <input
            id={id}
            ref={inputRef}
            aria-label={label}
            aria-describedby={describedBy}
            aria-invalid={invalid || undefined}
            value={value}
            // 숫자만, 자릿수까지만 받는다. 붙여 넣은 글자에 섞인 공백·기호도 걸러 낸다
            onChange={(e) => onChange(e.target.value.replace(/\D/g, '').slice(0, digits))}
            inputMode="numeric"
            pattern="[0-9]*"
            autoComplete="off"
            maxLength={digits}
            // 칸 전체를 덮는 투명한 입력칸. 어느 칸을 눌러도 숫자 자판이 뜬다.
            // 글자 크기 20px: 아이폰은 16px 보다 작은 칸을 누르면 화면을 확대해 버린다
            className="absolute inset-0 h-full w-full cursor-pointer rounded-card text-lead text-transparent caret-transparent opacity-0"
          />
        )}
        {!editable && <span className="sr-only">{`${label} ${value}`}</span>}
      </div>
      {showPlaces && (
        <div aria-hidden="true" className="flex gap-2 px-3 text-center text-ink-soft">
          {cells.map((_, i) => (
            <span key={i} className="flex-1">
              {PLACE_NAMES[digits - 1 - i]}
            </span>
          ))}
        </div>
      )}
    </div>
  )
}
