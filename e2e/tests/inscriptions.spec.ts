import { expect, test, type Page, type Request } from "@playwright/test";

const api = process.env.E2E_API_URL ?? "http://localhost:8080";
const appUrl = process.env.E2E_BASE_URL ?? "http://localhost:3000";

type Reply = { status?: number; body: unknown };
type Handler = (request: Request) => Reply | Promise<Reply>;

/** Answers API calls ("METHOD /path") from fixed replies; no data is written. */
async function mockApi(page: Page, replies: Record<string, Handler>) {
  // Only a presence check for the proxy: the mocked API never reads it.
  await page
    .context()
    .addCookies([{ name: "formation_session", value: "mocked", url: appUrl }]);
  const all: Record<string, Handler> = {
    "GET /auth/csrf": () => ({ body: { token: "csrf-mock" } }),
    "GET /formations/f1": () => ({ body: course }),
    ...replies,
  };
  await page.route(`${api}/**`, async (route) => {
    const request = route.request();
    const key = `${request.method()} ${new URL(request.url()).pathname}`;
    const reply = (await all[key]?.(request)) ?? apiError(404, "Ressource introuvable.");
    await route.fulfill({
      status: reply.status ?? 200,
      json: reply.body,
      headers: {
        "Access-Control-Allow-Origin": new URL(appUrl).origin,
        "Access-Control-Allow-Credentials": "true",
      },
    });
  });
}

function apiError(status: number, message: string): Reply {
  return { status, body: { status, code: "CONFLICT", message, fieldErrors: [] } };
}

function sessionAs(role: string): Handler {
  return () => ({
    body: { id: "user-1", email: "mock@example.test", role, statut: "ACTIF" },
  });
}

const inDays = (days: number) =>
  new Date(Date.now() + days * 24 * 60 * 60 * 1000).toISOString();

const course = {
  id: "f1",
  titre: "Bases MongoDB",
  description: "Introduction",
  categorie: "Données",
  niveau: "M1",
  prix: 100,
  dureeHeures: 10,
  capaciteMax: 5,
  formateurId: "trainer-1",
  dateDebut: inDays(30),
  dateFin: inDays(60),
  statut: "OUVERTE",
};

function enrolment(statut: string, note: number | null = null) {
  return {
    id: "i1",
    etudiantId: "user-1",
    formationId: "f1",
    dateInscription: "2026-01-01T00:00:00Z",
    statut,
    note,
  };
}

function pageOf(...content: unknown[]): Reply {
  return {
    body: {
      content,
      page: 0,
      size: 20,
      totalElements: content.length,
      totalPages: content.length ? 1 : 0,
    },
  };
}

for (const path of ["/inscriptions", "/mes-notes"]) {
  test(`${path} without a session redirects to login`, async ({ page }) => {
    await page.goto(path);
    await expect(page).toHaveURL(/\/login$/);
  });
}

test("personal grades are refused to other roles", async ({ page }) => {
  await mockApi(page, { "GET /auth/me": sessionAs("FORMATEUR") });
  await page.goto("/mes-notes");

  await expect(
    page.getByText("La page des notes personnelles est réservée aux étudiants."),
  ).toBeVisible();
  await expect(page.getByRole("heading", { name: "Mes notes" })).toHaveCount(0);
});

test("a student enrols with their own id and reads API conflicts", async ({
  page,
}) => {
  const bodies: unknown[] = [];
  let full = true;
  await mockApi(page, {
    "GET /auth/me": sessionAs("ETUDIANT"),
    "POST /inscriptions": (request) => {
      bodies.push(request.postDataJSON());
      return full
        ? apiError(409, "La formation est complète.")
        : { status: 201, body: enrolment("EN_ATTENTE") };
    },
  });
  await page.goto("/formations/f1");

  const button = page.getByRole("button", { name: "S’inscrire" });
  await button.click();
  await expect(page.getByText("La formation est complète.")).toBeVisible();

  full = false;
  await button.click();
  await expect(
    page.getByText("Votre demande est en attente de validation."),
  ).toBeVisible();
  await expect(page.getByText("La formation est complète.")).toHaveCount(0);
  await expect(button).toHaveCount(0);
  expect(bodies).toEqual([
    { etudiantId: "user-1", formationId: "f1" },
    { etudiantId: "user-1", formationId: "f1" },
  ]);
});

test("a student already enrolled reads why the request is refused", async ({
  page,
}) => {
  await mockApi(page, {
    "GET /auth/me": sessionAs("ETUDIANT"),
    "POST /inscriptions": () =>
      apiError(409, "Une inscription existe déjà pour cette formation."),
  });
  await page.goto("/formations/f1");
  await page.getByRole("button", { name: "S’inscrire" }).click();

  await expect(
    page.getByText("Une inscription existe déjà pour cette formation."),
  ).toBeVisible();
  await expect(page.getByRole("heading", { name: "Bases MongoDB" })).toBeVisible();
  await expect(
    page.getByText("Votre demande est en attente de validation."),
  ).toHaveCount(0);
});

test("a student can only cancel ungraded enrolments of future courses", async ({
  page,
}) => {
  await mockApi(page, {
    "GET /auth/me": sessionAs("ETUDIANT"),
    "GET /formations/past": () => ({
      body: { ...course, id: "past", titre: "Cours commencé", dateDebut: inDays(-1) },
    }),
    "GET /formations/graded": () => ({
      body: { ...course, id: "graded", titre: "Cours noté" },
    }),
    "GET /inscriptions": () =>
      pageOf(
        enrolment("CONFIRMEE"),
        { ...enrolment("CONFIRMEE"), id: "i2", formationId: "past" },
        { ...enrolment("CONFIRMEE", 12), id: "i3", formationId: "graded" },
        { ...enrolment("ANNULEE"), id: "i4", formationId: "closed-abc123" },
      ),
  });
  await page.goto("/inscriptions");

  await expect(page.getByRole("link", { name: "Cours commencé" })).toBeVisible();
  await expect(page.getByRole("button", { name: /^Annuler/ })).toHaveCount(1);
  await expect(
    page.getByRole("button", { name: "Annuler : Bases MongoDB" }),
  ).toBeVisible();
  // A course that cannot be read keeps a readable label, without a dead link.
  await expect(
    page.getByRole("cell", { name: "Titre indisponible (réf. abc123)" }),
  ).toBeVisible();
  await expect(page.getByRole("link", { name: /Titre indisponible/ })).toHaveCount(0);
});

test("a student cancels an enrolment, refusal message included", async ({
  page,
}) => {
  let started = true;
  let statut = "CONFIRMEE";
  await mockApi(page, {
    "GET /auth/me": sessionAs("ETUDIANT"),
    "GET /inscriptions": () => pageOf(enrolment(statut)),
    "POST /inscriptions/i1/annuler": () => {
      if (started) return apiError(409, "La formation a déjà commencé.");
      statut = "ANNULEE";
      return { body: enrolment(statut) };
    },
  });
  page.on("dialog", (dialog) => void dialog.accept());
  await page.goto("/inscriptions");

  const button = page.getByRole("button", { name: "Annuler : Bases MongoDB" });
  await button.click();
  await expect(page.getByText("La formation a déjà commencé.")).toBeVisible();

  started = false;
  await button.click();
  await expect(page.getByRole("cell", { name: "Annulée" })).toBeVisible();
  await expect(button).toHaveCount(0);
});

test("a conflict refreshes the list and keeps the message and focus", async ({ page }) => {
  let statut = "CONFIRMEE";
  let reads = 0;
  await mockApi(page, {
    "GET /auth/me": sessionAs("ETUDIANT"),
    "GET /inscriptions": () => {
      reads++;
      return pageOf(enrolment(statut));
    },
    "POST /inscriptions/i1/annuler": () => {
      statut = "ANNULEE";
      return apiError(409, "Cette inscription a déjà été annulée.");
    },
  });
  page.on("dialog", (dialog) => void dialog.accept());
  await page.goto("/inscriptions");
  await page.getByRole("button", { name: "Annuler : Bases MongoDB" }).click();

  await expect(page.getByRole("cell", { name: "Annulée" })).toBeVisible();
  await expect(page.getByText("Cette inscription a déjà été annulée.")).toBeVisible();
  await expect(page.getByText("1 inscription(s)")).toBeFocused();
  expect(reads).toBe(2);
  await page.getByRole("button", { name: "Fermer le message" }).click();
  await expect(page.getByText("Cette inscription a déjà été annulée.")).toHaveCount(0);
});

test("a failed cancellation returns focus to its action", async ({ page }) => {
  await mockApi(page, {
    "GET /auth/me": sessionAs("ETUDIANT"),
    "GET /inscriptions": () => pageOf(enrolment("CONFIRMEE")),
    "POST /inscriptions/i1/annuler": () => apiError(500, "Une erreur est survenue."),
  });
  page.on("dialog", (dialog) => void dialog.accept());
  await page.goto("/inscriptions");
  const button = page.getByRole("button", { name: "Annuler : Bases MongoDB" });
  await button.click();
  await expect(page.getByText("Une erreur est survenue.")).toBeVisible();
  await expect(button).toBeFocused();
});

test("a grading conflict survives removal of the row", async ({ page }) => {
  let confirmed = true;
  await mockApi(page, {
    "GET /auth/me": sessionAs("FORMATEUR"),
    "GET /inscriptions": () => pageOf(...(confirmed ? [enrolment("CONFIRMEE")] : [])),
    "PUT /inscriptions/i1/note": () => {
      confirmed = false;
      return apiError(409, "L'inscription n'est plus confirmée.");
    },
  });
  await page.goto("/inscriptions");
  await page.getByRole("textbox", { name: /^Note sur 20/ }).fill("12");
  await page.getByRole("button", { name: /^Enregistrer la note/ }).click();

  await expect(page.getByText("Aucune inscription à afficher.")).toBeVisible();
  await expect(page.getByText("L'inscription n'est plus confirmée.")).toBeVisible();
  await expect(page.getByText("0 inscription(s)")).toBeFocused();
});

test("admin lookups are cached across list reloads and failed lookups can retry", async ({ page }) => {
  let courses = 0;
  let students = 0;
  await mockApi(page, {
    "GET /auth/me": sessionAs("ADMIN"),
    "GET /inscriptions": () => pageOf(enrolment("EN_ATTENTE")),
    "GET /formations/f1": () => {
      courses++;
      return { body: course };
    },
    "GET /etudiants/user-1": () => {
      students++;
      return students === 1
        ? apiError(500, "Profil temporairement indisponible.")
        : { body: { prenom: "Ada", nom: "Test" } };
    },
  });
  await page.goto("/inscriptions");
  await expect(page.getByText("Étudiant réf. user-1")).toBeVisible();
  await page.getByRole("button", { name: "Filtrer" }).click();
  await expect(page.getByText("Ada Test")).toBeVisible();
  await page.getByRole("button", { name: "Filtrer" }).click();
  await expect(page.getByText("Ada Test")).toBeVisible();
  expect(courses).toBe(1);
  expect(students).toBe(2);
});

test("a trainer grades a confirmed enrolment from 0 to 20 only", async ({
  page,
}) => {
  const bodies: unknown[] = [];
  const filters: (string | null)[] = [];
  let confirmed = false;
  await mockApi(page, {
    "GET /auth/me": sessionAs("FORMATEUR"),
    "GET /inscriptions": (request) => {
      filters.push(new URL(request.url()).searchParams.get("statut"));
      return pageOf(enrolment("CONFIRMEE"));
    },
    "PUT /inscriptions/i1/note": (request) => {
      bodies.push(request.postDataJSON());
      return confirmed
        ? { body: enrolment("CONFIRMEE", 12.5) }
        : apiError(409, "Seule une inscription confirmée peut être notée.");
    },
  });
  await page.goto("/inscriptions");

  const input = page.getByRole("textbox", { name: /^Note sur 20/ });
  const save = page.getByRole("button", { name: /^Enregistrer la note/ });
  for (const invalid of ["", "20,5", "-1", "abc", "12,345"]) {
    await input.fill(invalid);
    await save.click();
    await expect(page.getByText(/Saisissez une note entre 0 et 20/)).toBeVisible();
  }
  expect(bodies).toEqual([]);

  await input.fill("12,5");
  await save.click();
  await expect(
    page.getByText("Seule une inscription confirmée peut être notée."),
  ).toBeVisible();

  confirmed = true;
  await save.click();
  await expect(page.getByText("Note enregistrée.")).toBeVisible();
  await expect(input).toBeFocused();
  expect(bodies).toEqual([{ note: 12.5 }, { note: 12.5 }]);
  expect(filters[0]).toBe("CONFIRMEE");
  await expect(page.getByRole("button", { name: /^(Valider|Annuler)/ })).toHaveCount(0);
});

test("a student sees grades with course titles and the average", async ({
  page,
}) => {
  await mockApi(page, {
    "GET /auth/me": sessionAs("ETUDIANT"),
    "GET /etudiants/user-1/notes": () => ({
      body: {
        etudiantId: "user-1",
        notes: [enrolment("CONFIRMEE", 14.5)],
        moyenne: 14.25,
      },
    }),
  });
  await page.goto("/mes-notes");

  await expect(page.getByRole("row", { name: /Bases MongoDB/ })).toContainText(
    "14,5 / 20",
  );
  await expect(page.getByText("14,25 / 20")).toBeVisible();
});

test("an administrator filters pending enrolments and decides", async ({
  page,
}) => {
  let pending = [
    enrolment("EN_ATTENTE"),
    { ...enrolment("EN_ATTENTE"), id: "i2", etudiantId: "user-2" },
  ];
  const calls: string[] = [];
  let release = () => {};
  let held: Promise<void> | null = null;
  const decide = (id: string, statut: string): Handler => () => {
    calls.push(`${id} ${statut}`);
    pending = pending.filter((item) => item.id !== id);
    return { body: { ...enrolment(statut), id } };
  };
  await mockApi(page, {
    "GET /auth/me": sessionAs("ADMIN"),
    "GET /etudiants/user-1": () => ({ body: { prenom: "Ada", nom: "Test" } }),
    "GET /etudiants/user-2": () => ({ body: { prenom: "Bob", nom: "Test" } }),
    "GET /inscriptions": async (request) => {
      await held;
      return new URL(request.url()).searchParams.get("statut") === "EN_ATTENTE"
        ? pageOf(...pending)
        : pageOf({ ...enrolment("CONFIRMEE"), id: "i3" });
    },
    "POST /inscriptions/i1/valider": decide("i1", "CONFIRMEE"),
    "POST /inscriptions/i2/refuser": decide("i2", "ANNULEE"),
  });
  page.on("dialog", (dialog) => void dialog.accept());
  await page.goto("/inscriptions");

  await expect(page.getByRole("cell", { name: "Confirmée" })).toBeVisible();
  await expect(page.getByRole("button", { name: /^Valider/ })).toHaveCount(0);

  await page.getByLabel("Statut").selectOption("EN_ATTENTE");
  await page.getByRole("button", { name: "Filtrer" }).click();
  const validate = page.getByRole("button", {
    name: "Valider : Ada Test, Bases MongoDB",
  });
  await expect(validate).toBeEnabled();
  held = new Promise<void>((resolve) => {
    release = resolve;
  });
  await validate.click();
  // The list is still reloading: a second click must not be possible.
  await expect(page.getByText("Inscription validée.")).toBeVisible();
  await expect(validate).toBeDisabled();
  release();
  await expect(page.getByText("1 inscription(s)")).toBeVisible();
  await page.getByRole("button", { name: "Refuser : Bob Test, Bases MongoDB" }).click();
  await expect(page.getByText("Aucune inscription à afficher.")).toBeVisible();
  expect(calls).toEqual(["i1 CONFIRMEE", "i2 ANNULEE"]);
});
