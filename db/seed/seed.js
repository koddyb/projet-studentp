const adminHash = "$2b$10$SHeySaQqGQ3zbRUg3tDZm.ii6yEb75/XBo1P9LstavPOvuru/6upS";
const formateurHash = "$2b$10$iaPkVYu5rSXUUlxQvG3lden5YE9pydwNAvJhLUAULaM9zZyHaUIPi";
const etudiantHash = "$2b$10$xv7tN0EuAwCER.5ixHG9IOGsUIdh4kKYzCO6P4gqxH.WZRSz2d0yK";

const studentId = (number) =>
  ObjectId(String(number).padStart(24, "0"));
const trainerId = (number) =>
  ObjectId(String(number).padStart(24, "0"));
const formationId = (number) =>
  ObjectId(String(number).padStart(24, "0"));
const enrollmentId = (number) =>
  ObjectId(String(number).padStart(24, "0"));

const utilisateurs = db.getCollection("utilisateurs");
const etudiants = db.getCollection("etudiants");
const formateurs = db.getCollection("formateurs");
const formations = db.getCollection("formations");
const inscriptions = db.getCollection("inscriptions");

// Every date is relative to the day the seed runs, computed once at midnight UTC
// so that the whole data set stays consistent (and identical within a day):
//   accounts created: D-120
//   enrollments:      D-90 to D-63
//   formations 1-20:  started D-60 to D-41, end D+90 to D+109 (in progress)
//   formations 21-30: start D+45 to D+54, end D+195 to D+204 (upcoming)
// Upcoming formations therefore stay upcoming for 45 days; then replay the seed.
const DAY_MS = 24 * 60 * 60 * 1000;
const today = new Date();
today.setUTCHours(0, 0, 0, 0);
const daysFromToday = (days) => new Date(today.getTime() + days * DAY_MS);

const niveaux = ["L1", "L2", "L3", "M1", "M2"];
const IN_PROGRESS_FORMATIONS = 20;
const FORMATION_DAYS = 150;
const accountCreation = daysFromToday(-120);

const upsert = (collection, document) => {
  const result = collection.replaceOne(
    { _id: document._id },
    document,
    { upsert: true }
  );

  if (!result.acknowledged) {
    throw new Error(`MongoDB did not acknowledge ${collection.getName()} upsert`);
  }
};

upsert(utilisateurs, {
  _id: studentId(121),
  email: "admin@demo.test",
  motDePasseHash: adminHash,
  role: "ADMIN",
  statut: "ACTIF",
  dateCreation: accountCreation,
});

for (let number = 1; number <= 100; number += 1) {
  const id = studentId(number);
  const email = `etudiant${String(number).padStart(3, "0")}@demo.test`;

  upsert(utilisateurs, {
    _id: id,
    email,
    motDePasseHash: etudiantHash,
    role: "ETUDIANT",
    statut: "ACTIF",
    dateCreation: accountCreation,
  });

  upsert(etudiants, {
    _id: id,
    nom: `Etudiant${String(number).padStart(3, "0")}`,
    prenom: "Demo",
    email,
    niveau: niveaux[(number - 1) % 5],
  });
}

for (let number = 101; number <= 120; number += 1) {
  const id = trainerId(number);
  const suffix = String(number - 100).padStart(2, "0");
  const email = `formateur${suffix}@demo.test`;

  upsert(utilisateurs, {
    _id: id,
    email,
    motDePasseHash: formateurHash,
    role: "FORMATEUR",
    statut: "ACTIF",
    dateCreation: accountCreation,
  });

  upsert(formateurs, {
    _id: id,
    nom: `Formateur${suffix}`,
    prenom: "Demo",
    email,
    specialite: [
      "Developpement web",
      "Bases de donnees",
      "Securite",
      "Data science",
    ][(number - 101) % 4],
  });
}

for (let number = 201; number <= 230; number += 1) {
  const index = number - 200;
  const id = formationId(number);
  const startDay =
    index <= IN_PROGRESS_FORMATIONS
      ? -60 + (index - 1)
      : 45 + (index - IN_PROGRESS_FORMATIONS - 1);

  upsert(formations, {
    _id: id,
    titre: `Formation Demo ${String(index).padStart(2, "0")}`,
    description: "Formation fictive utilisee pour les demonstrations.",
    categorie: ["Developpement", "Data", "Securite", "Gestion"][ (index - 1) % 4 ],
    niveau: niveaux[(index - 1) % 5],
    prix: Decimal128.fromString(String(100 + (index - 1) * 25)),
    dureeHeures: 12 + ((index - 1) % 24),
    capaciteMax: 8 + ((index - 1) % 5),
    formateurId: trainerId(101 + ((index - 1) % 20)),
    dateDebut: daysFromToday(startDay),
    dateFin: daysFromToday(startDay + FORMATION_DAYS),
    statut: "OUVERTE",
  });
}

// Demo grade for a confirmed enrollment, or null for one in four of them.
// Fully deterministic: a level per student (6 to 17) plus a small variation per
// enrollment (0 to 2), in quarter points. Only formations 1-20 are graded, which
// gives 75 grades: 45 students have one and 15 have two (the minimum to be ranked).
const gradeFor = (index, studentNumber) => {
  if (index % 4 === 0) {
    return null;
  }
  const level = 6 + ((studentNumber * 8) % 23) / 2;
  const variation = ((index * 5) % 9) / 4;
  return Decimal128.fromString((level + variation).toFixed(2));
};

let gradeCount = 0;

for (let number = 301; number <= 500; number += 1) {
  const index = number - 300;
  const id = enrollmentId(number);
  const studentNumber = 1 + ((index - 1) % 100);
  const formationNumber = 201 + ((index - 1) % 30);
  const statut = index <= 140 ? "CONFIRMEE" : "EN_ATTENTE";
  // No grade before the formation has started
  const hasStarted = formationNumber <= 200 + IN_PROGRESS_FORMATIONS;
  const note =
    statut === "CONFIRMEE" && hasStarted ? gradeFor(index, studentNumber) : null;

  if (note !== null) {
    gradeCount += 1;
  }

  upsert(inscriptions, {
    _id: id,
    etudiantId: studentId(studentNumber),
    formationId: formationId(formationNumber),
    dateInscription: daysFromToday(-90 + ((index - 1) % 28)),
    statut,
    ...(note === null ? {} : { note }),
  });
}

print("Seed MongoDB termine:");
print("- 100 etudiants");
print("- 20 formateurs");
print("- 30 formations");
print("- 200 inscriptions");
print(`- ${gradeCount} notes`);
print("- Comptes demo: admin@demo.test / Admin123!");
print("- Comptes demo: formateur01@demo.test / Formateur123!");
print("- Comptes demo: etudiant001@demo.test / Etudiant123!");
