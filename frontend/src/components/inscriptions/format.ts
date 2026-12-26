import { api } from "@/lib/api";
import type { Etudiant, Formation, StatutInscription } from "@/lib/types";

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

/** Items by id; one that could not be loaded is missing, never blocking. */
async function loadByIds<T>(
  path: string,
  ids: string[],
): Promise<Record<string, T>> {
  const entries = await Promise.all(
    [...new Set(ids)].map(async (id) => {
      try {
        const item = await api.get<T>(`${path}/${encodeURIComponent(id)}`);
        return [[id, item] as const];
      } catch {
        return [];
      }
    }),
  );
  return Object.fromEntries(entries.flat());
}

export function loadCourses(ids: string[]): Promise<Record<string, Formation>> {
  return loadByIds<Formation>("/formations", ids);
}

export function courseTitle(course: Formation | undefined, id: string): string {
  return course?.titre ?? `Titre indisponible (${shortRef(id)})`;
}

/** Administrators only: the API refuses student profiles to trainers. */
export function loadStudents(ids: string[]): Promise<Record<string, Etudiant>> {
  return loadByIds<Etudiant>("/etudiants", ids);
}
