export interface BarChartItem {
  label: string;
  value: number;
}

const valueFormat = new Intl.NumberFormat("fr-FR", { maximumFractionDigits: 2 });

export function BarChart({
  title,
  items,
  valueLabel,
  max,
  formatValue,
}: {
  title: string;
  items: BarChartItem[];
  valueLabel: string;
  /** Fixed scale of the bars; defaults to the highest value. */
  max?: number;
  formatValue?: (value: number) => string;
}) {
  const maximum = max ?? Math.max(1, ...items.map((item) => item.value));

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
              <div className="flex items-start justify-between gap-3 text-sm">
                <span className="min-w-0 break-words">{item.label}</span>
                <span className="shrink-0 font-medium">
                  {formatValue ? formatValue(item.value) : `${valueFormat.format(item.value)} ${valueLabel}`}
                </span>
              </div>
              <div
                aria-hidden="true"
                className="h-2 overflow-hidden rounded-full bg-muted"
              >
                <div
                  className="h-full rounded-full bg-primary"
                  style={{ width: `${Math.min(100, (item.value / maximum) * 100)}%` }}
                />
              </div>
            </li>
          ))}
        </ol>
      )}
    </section>
  );
}
