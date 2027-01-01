import { api } from "@/lib/api";
import type { Etudiant, Formation } from "@/lib/types";

function createLoader<T>(path: string) {
  const cache = new Map<string, { pending: Promise<T>; expiresAt: number }>();

  async function load(ids: string[]): Promise<Record<string, T>> {
    const entries = await Promise.all(
      [...new Set(ids)].map(async (id) => {
        let entry = cache.get(id);
        if (!entry || entry.expiresAt <= Date.now()) {
          entry = {
            pending: api.get<T>(`${path}/${encodeURIComponent(id)}`),
            expiresAt: Date.now() + 30_000,
          };
          cache.set(id, entry);
        }
        try {
          return [id, await entry.pending] as const;
        } catch {
          if (cache.get(id) === entry) cache.delete(id);
          return null;
        }
      }),
    );
    return Object.fromEntries(entries.filter((entry) => entry !== null));
  }

  return { load, clear: () => cache.clear() };
}

export function createResourceLookups() {
  const courses = createLoader<Formation>("/formations");
  const students = createLoader<Etudiant>("/etudiants");
  return {
    loadCourses: courses.load,
    loadStudents: students.load,
    clear: () => {
      courses.clear();
      students.clear();
    },
  };
}
