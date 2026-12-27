import { FormationsPage } from "../../pages/formations";
import {
  demo,
  expect,
  expectRefusal,
  expectStatus,
  seedStudent,
  seedTrainer,
  test,
} from "./support";

test("only an administrator can delete", async ({ page, scenario }) => {
  const trainer = await scenario.newTrainer();
  const student = await scenario.newStudent();
  const course = await scenario.newCourse({ formateurId: trainer.id });
  const formations = new FormationsPage(page);

  // Even the trainer of the course is refused.
  for (const account of [student, trainer]) {
    await scenario.signIn(page, account);
    await formations.open(course.id, course.titre);
    await expect(page.getByText(account.email)).toBeVisible();
    await expect(formations.deleteButton).toHaveCount(0);

    const client = await scenario.clientOf(account);
    for (const path of [
      `/formations/${course.id}`,
      `/etudiants/${student.id}`,
      `/formateurs/${trainer.id}`,
    ]) {
      await expectRefusal(await client.send("DELETE", path), 403, "FORBIDDEN");
      await expectStatus(await scenario.admin.get(path), 200);
    }
  }
});

test("an administrator deletes a course without enrolments", async ({
  page,
  scenario,
}) => {
  const course = await scenario.newCourse();
  const formations = new FormationsPage(page);
  await scenario.signIn(page, demo.admin);
  await formations.open(course.id, course.titre);
  await formations.delete();

  await expect(formations.success("Formation supprimée.")).toBeVisible();
  await expect(page).toHaveURL(/\/formations$/);
  await expectRefusal(
    await scenario.admin.get(`/formations/${course.id}`),
    404,
    "NOT_FOUND",
  );
});

test("a course with enrolments cannot be deleted", async ({ page, scenario }) => {
  const course = await scenario.newCourse();
  const student = await scenario.newStudent();
  const enrolment = await scenario.enrol(student, course);
  const message = "La formation possède des inscriptions.";

  const formations = new FormationsPage(page);
  await scenario.signIn(page, demo.admin);
  await formations.open(course.id, course.titre);
  await formations.delete();
  await expect(formations.error(message)).toBeVisible();
  await expect(formations.heading(course.titre)).toBeVisible();

  await expectRefusal(
    await scenario.admin.send("DELETE", `/formations/${course.id}`),
    409,
    "CONFLICT",
    message,
  );
  expect((await scenario.admin.enrolment(enrolment.id)).statut).toBe("EN_ATTENTE");

  // Once the enrolment is cancelled, nothing blocks the deletion any more.
  await expectStatus(
    await scenario.admin.send("POST", `/inscriptions/${enrolment.id}/annuler`),
    200,
  );
  await formations.delete();
  await expect(formations.success("Formation supprimée.")).toBeVisible();
});

for (const { person, path, dependency, message } of [
  {
    person: seedStudent(2),
    path: "/etudiants",
    dependency: `/inscriptions?etudiantId=${seedStudent(2).id}`,
    message: "L'étudiant possède des inscriptions.",
  },
  {
    person: seedTrainer(2),
    path: "/formateurs",
    dependency: `/formations?formateurId=${seedTrainer(2).id}`,
    message: "Le formateur possède des formations.",
  },
]) {
  test(`${person.email} cannot be deleted while data depends on it`, async ({
    scenario,
  }) => {
    const profile = `${path}/${person.id}`;
    const before = await scenario.admin.read(profile);
    const { totalElements } = await scenario.admin.read<{ totalElements: number }>(
      dependency,
    );
    expect(totalElements).toBeGreaterThan(0);

    await expectRefusal(
      await scenario.admin.send("DELETE", profile),
      409,
      "CONFLICT",
      message,
    );
    expect(await scenario.admin.read(profile)).toEqual(before);
    // The account is still there too: it can sign in.
    await scenario.clientOf(person);
  });
}
