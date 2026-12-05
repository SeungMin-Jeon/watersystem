type Props = {
  value: number
  max: number
  /** 막대 위에 늘 보이는 글 (예: 72집 중 63집 적었어요) */
  label: string
}

/**
 * 얼마나 찼는지 보여 주는 막대. 낸 만큼 깊은 물로 차오른다 ("물이 찼다", 원칙 3).
 * 숫자를 글로도 함께 적는다. 막대 길이만으로는 정확한 수를 알 수 없고, 색을 구분하기 어려운 분도 있다.
 */
export function ProgressBar({ value, max, label }: Props) {
  const percent = max === 0 ? 0 : Math.round((value / max) * 100)
  return (
    <div className="flex flex-col gap-2">
      <p className="text-lead font-semibold">{label}</p>
      <div
        role="progressbar"
        aria-valuemin={0}
        aria-valuemax={max}
        aria-valuenow={value}
        aria-label={label}
        className="h-3 overflow-hidden rounded-full bg-water-mist"
      >
        <div className="h-full rounded-full bg-water-deep transition-[width] duration-300" style={{ width: `${percent}%` }} />
      </div>
    </div>
  )
}
