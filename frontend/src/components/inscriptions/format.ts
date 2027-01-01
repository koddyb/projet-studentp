import type { Formation, StatutInscription } from "@/lib/types";

export const statutLabels: Record<StatutInscription, string> = {
  EN_ATTENTE: "En attente",
  CONFIRMEE: "Confirmée",
  ANNULEE: "Annulée",
};

export function formatDate(value: string): string {
  return new Intl.DateTimeFormat("fr-FR", { dateStyle: "medium" }).format(
    new Date(value),
  );
}

export function formatNote(value: number | null): string {
  return value === null
    ? "—"
    : `${new Intl.NumberFormat("fr-FR", { maximumFractionDigits: 2 }).format(value)} / 20`;
}

export function shortRef(id: string): string {
  return `réf. ${id.slice(-6)}`;
}

export function messageOf(error: unknown, fallback: string): string {
  return error instanceof Error ? error.message : fallback;
}

export function courseTitle(course: Formation | undefined, id: string): string {
  return course?.titre ?? `Titre indisponible (${shortRef(id)})`;
}
