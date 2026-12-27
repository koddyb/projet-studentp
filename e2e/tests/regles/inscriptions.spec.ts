import { FormationsPage } from "../../pages/formations";
import { InscriptionsPage } from "../../pages/inscriptions";
import {
  demo,
  expect,
  expectRefusal,
  seedId,
  test,
  type Course,
} from "./support";

const pending = "Votre demande est en attente de validation.";

test("a student cannot enrol twice in the same course", async ({
  page,
  scenario,
}) => {
  const course = await scenario.newCourse();
  const student = await scenario.newStudent();
  const formations = new FormationsPage(page);
  await scenario.signIn(page, student);

  await formations.open(course.id, course.titre);
  await formations.enrolButton.click();
  await expect(formations.success(pending)).toBeVisible();

  await formations.open(course.id, course.titre);
  await formations.enrolButton.click();
  await expect(
    formations.error("Une inscription existe déjà pour cette formation."),
  ).toBeVisible();

  const { content } = await scenario.admin.enrolments(`formationId=${course.id}`);
  expect(content).toHaveLength(1);
  expect(content[0]).toMatchObject({
    etudiantId: student.id,
    statut: "EN_ATTENTE",
  });
});

test("a course with one seat refuses a second student", async ({
  page,
  scenario,
}) => {
  const formations = new FormationsPage(page);
  const values = scenario.courseValues({ capaciteMax: 1 });
  await scenario.signIn(page, demo.admin);
  const created = page.waitForResponse(
    (response) =>
      response.url().endsWith("/formations") &&
      response.request().method() === "POST",
  );
  await formations.create({
    ...values,
    dateDebut: values.dateDebut.slice(0, 16),
    dateFin: values.dateFin.slice(0, 16),
  });
  const response = await created;
  expect(response.status()).toBe(201);
  const course = (await response.json()) as Course;
  await expect(formations.heading(course.titre)).toBeVisible();
  expect(course.capaciteMax).toBe(1);

  const first = await scenario.newStudent();
  await scenario.signIn(page, first);
  await formations.open(course.id, course.titre);
  await formations.enrolButton.click();
  await expect(formations.success(pending)).toBeVisible();

  const second = await scenario.newStudent();
  await scenario.signIn(page, second);
  await formations.open(course.id, course.titre);
  await formations.enrolButton.click();
  await expect(formations.error("La formation est complète.")).toBeVisible();

  const { content } = await scenario.admin.enrolments(`formationId=${course.id}`);
  expect(content.map(({ etudiantId }) => etudiantId)).toEqual([first.id]);
});

test("a student cannot cancel once the course has started", async ({
  page,
  scenario,
}) => {
  // Every seed course started in January 2026. This one has only 5 free seats:
  // more than 5 parallel copies of this test (--repeat-each) would fill it.
  const course = await scenario.admin.read<Course & { dateDebut: string }>(
    `/formations/${seedId(205)}`,
  );
  expect(Date.parse(course.dateDebut)).toBeLessThan(Date.now());
  const student = await scenario.newStudent();
  const enrolment = await scenario.enrol(student, course);

  await scenario.signIn(page, student);
  const inscriptions = new InscriptionsPage(page);
  await inscriptions.open();
  await expect(inscriptions.row(course.titre)).toContainText("En attente");
  await expect(inscriptions.cancelButton(course.titre)).toHaveCount(0);

  const client = await scenario.clientOf(student);
  await expectRefusal(
    await client.send("POST", `/inscriptions/${enrolment.id}/annuler`),
    409,
    "CONFLICT",
    "La formation a déjà commencé.",
  );
  expect((await scenario.admin.enrolment(enrolment.id)).statut).toBe("EN_ATTENTE");
});

test("a student can cancel before the course starts", async ({
  page,
  scenario,
}) => {
  const course = await scenario.newCourse();
  const student = await scenario.newStudent();
  const enrolment = await scenario.enrolConfirmed(student, course);

  await scenario.signIn(page, student);
  const inscriptions = new InscriptionsPage(page);
  await inscriptions.open();
  await expect(inscriptions.row(course.titre)).toContainText("Confirmée");
  await inscriptions.cancel(course.titre);

  await expect(inscriptions.success("Inscription annulée.")).toBeVisible();
  await expect(inscriptions.row(course.titre)).toContainText("Annulée");
  await expect(inscriptions.cancelButton(course.titre)).toHaveCount(0);
  expect((await scenario.admin.enrolment(enrolment.id)).statut).toBe("ANNULEE");
});

test("a graded enrolment cannot be cancelled, even by an administrator", async ({
  scenario,
}) => {
  // Graded by the seed, and never changed by any test.
  const id = seedId(302);
  const before = await scenario.admin.enrolment(id);
  expect(before.statut).toBe("CONFIRMEE");
  expect(before.note).not.toBeNull();

  await expectRefusal(
    await scenario.admin.send("POST", `/inscriptions/${id}/annuler`),
    409,
    "CONFLICT",
    "Une inscription notée ne peut pas être annulée.",
  );
  expect(await scenario.admin.enrolment(id)).toEqual(before);
});
