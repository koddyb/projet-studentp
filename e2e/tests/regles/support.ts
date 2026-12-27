import { randomUUID } from "node:crypto";
import {
  expect,
  test as base,
  type APIRequest,
  type APIRequestContext,
  type APIResponse,
  type Page,
} from "@playwright/test";

const api = process.env.E2E_API_URL ?? "http://localhost:8080";

export interface Credentials {
  email: string;
  password: string;
}

export interface Account extends Credentials {
  id: string;
}

export interface Course {
  id: string;
  titre: string;
  capaciteMax: number;
  formateurId: string;
}

export interface Enrolment {
  id: string;
  etudiantId: string;
  formationId: string;
  statut: "EN_ATTENTE" | "CONFIRMEE" | "ANNULEE";
  note: number | null;
}

interface PageOf<T> {
  content: T[];
  totalElements: number;
}

/** Ids written by db/seed/seed.js: a number padded to 24 digits. */
export const seedId = (number: number) => String(number).padStart(24, "0");

/** Other seed accounts, with the demo password of their role. */
export const seedStudent = (number: number): Account => ({
  id: seedId(number),
  email: `etudiant${String(number).padStart(3, "0")}@demo.test`,
  password: demo.etudiant.password,
});
export const seedTrainer = (number: number): Account => ({
  id: seedId(100 + number),
  email: `formateur${String(number).padStart(2, "0")}@demo.test`,
  password: demo.formateur.password,
});

/** Public demo accounts, documented in README.md and created by the seed. */
export const demo = {
  admin: { id: seedId(121), email: "admin@demo.test", password: "Admin123!" },
  formateur: {
    id: seedId(101),
    email: "formateur01@demo.test",
    password: "Formateur123!",
  },
  etudiant: {
    id: seedId(1),
    email: "etudiant001@demo.test",
    password: "Etudiant123!",
  },
} satisfies Record<string, Account>;

/**
 * Grades of the seed enrolments that tests may change, as computed by
 * db/seed/seed.js. They are written here, not read before the test: a parallel
 * copy of the same test may already have changed the current value.
 */
const seedGrades = new Map([
  [seedId(331), 15.5],
  [seedId(361), 10.5],
]);

export const inDays = (days: number) =>
  new Date(Date.now() + days * 86_400_000).toISOString();

/**
 * Follows the calls of a test. After a timeout the test body keeps running:
 * closing the gate waits for the current calls and refuses the next ones, so
 * that nothing is written during the clean-up.
 */
class Gate {
  private closed = false;
  private readonly pending = new Set<Promise<unknown>>();

  async run<T>(call: () => Promise<T>): Promise<T> {
    if (this.closed) throw new Error("The test is over.");
    const running = call();
    this.pending.add(running);
    try {
      return await running;
    } finally {
      this.pending.delete(running);
    }
  }

  async close() {
    this.closed = true;
    await Promise.allSettled(this.pending);
  }
}

/** Calls the API with its own cookies and a fresh CSRF token per write. */
export class ApiClient {
  constructor(
    private readonly request: APIRequestContext,
    private readonly gate: Gate,
  ) {}

  get(path: string): Promise<APIResponse> {
    return this.gate.run(() => this.request.get(`${api}${path}`));
  }

  send(
    method: "POST" | "PUT" | "DELETE",
    path: string,
    data?: unknown,
  ): Promise<APIResponse> {
    return this.gate.run(() => this.write(method, path, data));
  }

  private async write(
    method: "POST" | "PUT" | "DELETE",
    path: string,
    data?: unknown,
  ): Promise<APIResponse> {
    const csrf = await this.request.get(`${api}/auth/csrf`);
    const { token } = (await csrf.json()) as { token: string };
    return this.request.fetch(`${api}${path}`, {
      method,
      data,
      headers: { "X-CSRF-Token": token },
    });
  }

  async login({ email, password }: Credentials) {
    const response = await this.send("POST", "/auth/login", {
      email,
      motDePasse: password,
    });
    await expectStatus(response, 200);
  }

  /** Reads JSON and fails with the API answer when the call was refused. */
  async read<T>(path: string): Promise<T> {
    const response = await this.get(path);
    await expectStatus(response, 200);
    return (await response.json()) as T;
  }

  enrolments(query: string): Promise<PageOf<Enrolment>> {
    return this.read(`/inscriptions?size=100&${query}`);
  }

  enrolment(id: string): Promise<Enrolment> {
    return this.read(`/inscriptions/${id}`);
  }
}

export async function expectStatus(response: APIResponse, status: number) {
  expect(
    response.status(),
    `${response.url()} answered ${await response.text()}`,
  ).toBe(status);
}

/**
 * Repeats a clean-up write that lost against a simultaneous one, 10 times at
 * most. Business refusals, also answered with 409, fail at once.
 */
async function writeWithRetry(write: () => Promise<APIResponse>, status: number) {
  let response = await write();
  for (let retry = 1; retry < 10 && (await isWriteConflict(response)); retry += 1) {
    await new Promise((resolve) => setTimeout(resolve, 100 * retry));
    response = await write();
  }
  await expectStatus(response, status);
}

async function isWriteConflict(response: APIResponse): Promise<boolean> {
  return (
    response.status() === 409 &&
    (await response.text()).includes("Modification simultanée")
  );
}

/** Checks a refusal: HTTP status, error code and, when given, its message. */
export async function expectRefusal(
  response: APIResponse,
  status: number,
  code: string,
  message?: string,
) {
  await expectStatus(response, status);
  expect(await response.json()).toMatchObject(
    message ? { status, code, message } : { status, code },
  );
}

/**
 * Creates the data of one test and removes it afterwards, through the API only.
 * Titles and e-mail addresses are recorded before each creation, so the
 * clean-up finds the data even when the test stopped before reading the answer.
 * A graded enrolment can be neither cancelled nor deleted by any route: tests
 * must never grade an enrolment created here.
 */
export class Scenario {
  private readonly gate = new Gate();
  private readonly contexts: APIRequestContext[] = [];
  private readonly pages = new Set<Page>();
  private readonly borrowed: { id: string; note: number }[] = [];
  private readonly courses: string[] = [];
  private readonly students: string[] = [];
  private readonly trainers: string[] = [];
  private adminClient?: ApiClient;

  constructor(private readonly factory: APIRequest) {}

  async start() {
    this.adminClient = await this.clientOf(demo.admin);
  }

  get admin(): ApiClient {
    if (!this.adminClient) throw new Error("The scenario is not started.");
    return this.adminClient;
  }

  /** API client signed in with this account, apart from the browser. */
  clientOf(account: Credentials): Promise<ApiClient> {
    return this.connect(account, this.gate);
  }

  /** Signs the browser in; the login form has its own tests. */
  async signIn(page: Page, account: Credentials) {
    this.pages.add(page);
    await page.context().clearCookies();
    await new ApiClient(page.context().request, this.gate).login(account);
  }

  newStudent(): Promise<Account> {
    return this.newAccount("/etudiants", this.students, { niveau: "M1" });
  }

  /**
   * Runs the public registration of a test, through the interface or the API,
   * and removes the student account afterwards.
   */
  registerStudent<T>(
    page: Page,
    email: string,
    register: () => Promise<T>,
  ): Promise<T> {
    this.pages.add(page);
    this.students.push(email);
    return this.gate.run(register);
  }

  newTrainer(): Promise<Account> {
    return this.newAccount("/formateurs", this.trainers, { specialite: "Tests" });
  }

  /**
   * Values of an open course that starts in 30 days, with a unique title. A
   * course created with them, even through the interface, is removed afterwards.
   */
  courseValues(overrides: { formateurId?: string; capaciteMax?: number } = {}) {
    const titre = `E2E ${randomUUID()}`;
    this.courses.push(titre);
    return {
      titre,
      description: "Formation fictive créée par un test.",
      categorie: "Tests",
      niveau: "M1",
      prix: 100,
      dureeHeures: 10,
      capaciteMax: 5,
      formateurId: demo.formateur.id,
      dateDebut: inDays(30),
      dateFin: inDays(60),
      statut: "OUVERTE",
      ...overrides,
    };
  }

  async newCourse(
    overrides: { formateurId?: string; capaciteMax?: number } = {},
  ): Promise<Course> {
    const values = this.courseValues(overrides);
    const response = await this.admin.send("POST", "/formations", values);
    await expectStatus(response, 201);
    return (await response.json()) as Course;
  }

  async enrol(student: Account, course: Course): Promise<Enrolment> {
    const response = await this.admin.send("POST", "/inscriptions", {
      etudiantId: student.id,
      formationId: course.id,
    });
    await expectStatus(response, 201);
    return (await response.json()) as Enrolment;
  }

  async enrolConfirmed(student: Account, course: Course): Promise<Enrolment> {
    const { id } = await this.enrol(student, course);
    const response = await this.admin.send("POST", `/inscriptions/${id}/valider`);
    await expectStatus(response, 200);
    return (await response.json()) as Enrolment;
  }

  /**
   * Reads a seed enrolment of `seedGrades` and puts its seed grade back after
   * the test. Parallel copies of one test (--repeat-each) share the enrolment:
   * the last clean-up leaves the seed grade, but a copy may read the grade that
   * another one has just written.
   */
  async borrowGrade(id: string): Promise<Enrolment> {
    const note = seedGrades.get(id);
    if (note === undefined) throw new Error(`No seed grade known for ${id}.`);
    this.borrowed.push({ id, note });
    return this.admin.enrolment(id);
  }

  /** Runs every step, even after a failure, then reports what is left. */
  async cleanUp(timedOut: boolean) {
    // A page still at work could write after the clean-up.
    if (timedOut) await Promise.all([...this.pages].map((page) => page.close()));
    await this.gate.close();
    const errors: unknown[] = [];
    const attempt = async (step: () => Promise<unknown>) => {
      try {
        await step();
      } catch (error) {
        errors.push(error);
      }
    };

    await attempt(async () => {
      const admin = await this.connect(demo.admin, new Gate());
      for (const { id, note } of this.borrowed) {
        await attempt(() =>
          writeWithRetry(
            () => admin.send("PUT", `/inscriptions/${id}/note`, { note }),
            200,
          ),
        );
      }
      // Trainers last: a course keeps its trainer from being deleted.
      for (const [path, names, filter] of [
        ["/formations", this.courses, "formationId"],
        ["/etudiants", this.students, "etudiantId"],
        ["/formateurs", this.trainers, null],
      ] as const) {
        for (const name of names) {
          await attempt(() => this.remove(admin, path, name, filter));
        }
      }
    });
    for (const context of this.contexts) await attempt(() => context.dispose());
    if (errors.length > 0) {
      throw new AggregateError(errors, `Clean-up failed: ${errors.join("\n")}`);
    }
  }

  private async connect(account: Credentials, gate: Gate): Promise<ApiClient> {
    const context = await this.factory.newContext();
    this.contexts.push(context);
    const client = new ApiClient(context, gate);
    await client.login(account);
    return client;
  }

  private async newAccount(
    path: string,
    created: string[],
    extra: object,
  ): Promise<Account> {
    const credentials = {
      email: `regles-${randomUUID()}@example.test`,
      password: `e2e-${randomUUID()}`,
    };
    created.push(credentials.email);
    const response = await this.admin.send("POST", path, {
      nom: "Test",
      prenom: "E2E",
      email: credentials.email,
      motDePasse: credentials.password,
      ...extra,
    });
    await expectStatus(response, 201);
    const { id } = (await response.json()) as { id: string };
    return { id, ...credentials };
  }

  /**
   * Cancels the enrolments, which would block the deletion, then deletes the
   * item: the API purges cancelled enrolments with it. No match means that the
   * test deleted it, or stopped before creating it.
   */
  private async remove(
    admin: ApiClient,
    path: string,
    name: string,
    enrolmentFilter: string | null,
  ) {
    const found = await admin.read<PageOf<{ id: string }>>(
      `${path}?q=${encodeURIComponent(name)}`,
    );
    for (const { id } of found.content) {
      if (enrolmentFilter) {
        const { content } = await admin.enrolments(`${enrolmentFilter}=${id}`);
        for (const enrolment of content) {
          if (enrolment.statut === "ANNULEE") continue;
          // Administrators may cancel after the start of the course.
          await writeWithRetry(
            () => admin.send("POST", `/inscriptions/${enrolment.id}/annuler`),
            200,
          );
        }
      }
      await writeWithRetry(() => admin.send("DELETE", `${path}/${id}`), 204);
    }
  }
}

export const test = base.extend<{ scenario: Scenario }>({
  scenario: [
    async ({ playwright }, use, testInfo) => {
      const scenario = new Scenario(playwright.request);
      try {
        await scenario.start();
        await use(scenario);
      } finally {
        await scenario.cleanUp(testInfo.status === "timedOut");
      }
    },
    // Its own time limit: a test that times out must still be cleaned up.
    { timeout: 30_000 },
  ],
});

export { expect };
