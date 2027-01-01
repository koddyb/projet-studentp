import { InscriptionsPage } from "../../pages/inscriptions";
import {
  demo,
  expect,
  expectRefusal,
  expectStatus,
  seedId,
  test,
  type Course,
  type Enrolment,
} from "./support";

interface Grades {
  notes: Enrolment[];
  moyenne: number | null;
}

test("a grade above 20 or below 0 is refused", async ({ page, scenario }) => {
  const trainer = await scenario.newTrainer();
  const course = await scenario.newCourse({ formateurId: trainer.id });
  const student = await scenario.newStudent();
  const { id } = await scenario.enrolConfirmed(student, course);

  await scenario.signIn(page, trainer);
  const inscriptions = new InscriptionsPage(page);
  await inscriptions.open();
  await inscriptions.grade(student.id, course.titre, "21");
  await expect(
    inscriptions.gradeInput(student.id, course.titre),
  ).toHaveAccessibleDescription(
    "Saisissez une note entre 0 et 20, avec deux décimales au plus.",
  );

  // The API applies the rule by itself, whatever the form checks.
  const client = await scenario.clientOf(trainer);
  for (const note of [21, 20.01, -1]) {
    await expectRefusal(
      await client.send("PUT", `/inscriptions/${id}/note`, { note }),
      400,
      "VALIDATION_ERROR",
    );
  }
  expect((await scenario.admin.enrolment(id)).note).toBeNull();
});

test("the grades 0 and 20 are accepted", async ({ scenario }) => {
  const { id } = await scenario.borrowGrade(seedId(361));
  const client = await scenario.clientOf(demo.formateur);

  for (const note of [0, 20]) {
    await expectStatus(
      await client.send("PUT", `/inscriptions/${id}/note`, { note }),
      200,
    );
    expect((await scenario.admin.enrolment(id)).note).toBe(note);
  }
});

test("a trainer grades an enrolment of their own course", async ({
  page,
  scenario,
}) => {
  const enrolment = await scenario.borrowGrade(seedId(331));
  const course = await scenario.admin.read<Course>(
    `/formations/${enrolment.formationId}`,
  );
  expect(course.formateurId).toBe(demo.formateur.id);
  const note = enrolment.note === 13.5 ? 14.5 : 13.5;

  await scenario.signIn(page, demo.formateur);
  const inscriptions = new InscriptionsPage(page);
  await inscriptions.open();
  await inscriptions.grade(
    enrolment.etudiantId,
    course.titre,
    String(note).replace(".", ","),
  );

  await expect(inscriptions.success("Note enregistrée.")).toBeVisible();
  expect((await scenario.admin.enrolment(enrolment.id)).note).toBe(note);
});

test("a trainer can neither see nor grade another trainer's enrolments", async ({
  page,
  scenario,
}) => {
  const other = await scenario.newTrainer();
  const course = await scenario.newCourse({ formateurId: other.id });
  const student = await scenario.newStudent();
  const { id } = await scenario.enrolConfirmed(student, course);

  await scenario.signIn(page, demo.formateur);
  const inscriptions = new InscriptionsPage(page);
  await inscriptions.open();
  // The newest enrolment would come first in the list.
  await expect(inscriptions.row("Formation Demo").first()).toBeVisible();
  await expect(inscriptions.row(course.titre)).toHaveCount(0);

  const client = await scenario.clientOf(demo.formateur);
  await expectRefusal(await client.get(`/inscriptions/${id}`), 403, "FORBIDDEN");
  await expectRefusal(
    await client.get(`/inscriptions?formationId=${course.id}`),
    403,
    "FORBIDDEN",
  );
  await expectRefusal(
    await client.send("PUT", `/inscriptions/${id}/note`, { note: 15 }),
    403,
    "FORBIDDEN",
  );
  expect((await scenario.admin.enrolment(id)).note).toBeNull();
});

test("a student only sees their own grades", async ({ page, scenario }) => {
  const own = await scenario.admin.read<Grades>(
    `/etudiants/${demo.etudiant.id}/notes`,
  );
  expect(own.notes.length).toBeGreaterThan(0);
  expect(own.moyenne).not.toBeNull();
  const format = (note: number | null) =>
    note === null
      ? "—"
      : `${new Intl.NumberFormat("fr-FR", { minimumFractionDigits: 2, maximumFractionDigits: 2 }).format(note)} / 20`;

  await scenario.signIn(page, demo.etudiant);
  await page.goto("/mes-notes");
  const rows = page
    .getByRole("table", { name: "Mes notes par formation" })
    .getByRole("row");
  // One header row, then one row per grade.
  await expect(rows).toHaveCount(own.notes.length + 1);
  for (const [index, { note }] of own.notes.entries()) {
    await expect(rows.nth(index + 1)).toContainText(format(note));
  }
  await expect(
    page.locator("section").filter({ hasText: "Moyenne générale" }),
  ).toContainText(format(own.moyenne));

  // Student 2 and their first enrolment, both from the seed.
  const client = await scenario.clientOf(demo.etudiant);
  for (const path of [
    `/etudiants/${seedId(2)}/notes`,
    `/inscriptions?etudiantId=${seedId(2)}`,
    `/inscriptions/${seedId(302)}`,
  ]) {
    await expectRefusal(await client.get(path), 403, "FORBIDDEN");
  }
  const visible = await client.enrolments("");
  expect(new Set(visible.content.map(({ etudiantId }) => etudiantId))).toEqual(
    new Set([demo.etudiant.id]),
  );
});
