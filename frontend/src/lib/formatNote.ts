const noteFormat = new Intl.NumberFormat("fr-FR", {
  minimumFractionDigits: 2,
  maximumFractionDigits: 2,
});

export function formatNote(value: number | null): string {
  return value === null ? "—" : `${noteFormat.format(value)} / 20`;
}
