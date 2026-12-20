export interface BarChartItem {
  label: string;
  value: number;
}

export function BarChart({
  title,
  items,
  valueLabel,
}: {
  title: string;
  items: BarChartItem[];
  valueLabel: string;
}) {
  const maximum = Math.max(1, ...items.map((item) => item.value));

  return (
    <section
      role="group"
      aria-label={title}
      className="rounded-lg border border-border bg-surface p-5"
    >
      <h2 className="font-semibold">{title}</h2>
      {items.length === 0 ? (
        <p className="mt-4 text-sm text-muted-foreground">Aucune donnée à afficher.</p>
      ) : (
        <ol className="mt-4 flex flex-col gap-3">
          {items.map((item, index) => (
            <li key={`${item.label}-${index}`} className="grid gap-1">
              <div className="flex items-center justify-between gap-3 text-sm">
                <span className="min-w-0 truncate">{item.label}</span>
                <span className="shrink-0 font-medium">
                  {item.value} {valueLabel}
                </span>
              </div>
              <div
                role="progressbar"
                aria-label={item.label}
                aria-valuemin={0}
                aria-valuemax={maximum}
                aria-valuenow={item.value}
                className="h-2 overflow-hidden rounded-full bg-muted"
              >
                <div
                  className="h-full rounded-full bg-primary"
                  style={{ width: `${(item.value / maximum) * 100}%` }}
                />
              </div>
            </li>
          ))}
        </ol>
      )}
    </section>
  );
}
