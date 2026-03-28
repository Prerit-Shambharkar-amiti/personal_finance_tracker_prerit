interface SingleTrendDatum {
  label: string;
  value: number;
}

interface SimpleSingleTrendChartProps {
  data: SingleTrendDatum[];
  lineClassName?: string;
  ariaLabel?: string;
}

function buildPath(values: number[], width: number, height: number) {
  const max = Math.max(...values, 1);
  return values
    .map((value, index) => {
      const x = (index / Math.max(values.length - 1, 1)) * width;
      const y = height - (value / max) * height;
      return `${index === 0 ? "M" : "L"} ${x} ${y}`;
    })
    .join(" ");
}

export default function SimpleSingleTrendChart({
  data,
  lineClassName = "trend-line-forecast",
  ariaLabel = "Trend chart",
}: SimpleSingleTrendChartProps) {
  const width = 560;
  const height = 220;
  const values = data.map((item) => item.value);

  if (data.length === 0) {
    return <p className="helper-copy">No trend data available.</p>;
  }

  return (
    <div className="trend-wrapper">
      <svg className="trend-chart" viewBox={`0 0 ${width} ${height}`} role="img" aria-label={ariaLabel}>
        <path d={buildPath(values, width, height)} className={`trend-line ${lineClassName}`} />
      </svg>
      <div className="trend-labels">
        {data.map((item) => (
          <span key={item.label}>{item.label}</span>
        ))}
      </div>
    </div>
  );
}
