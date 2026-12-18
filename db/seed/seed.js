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

const now = new Date("2026-01-15T10:00:00.000Z");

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
  dateCreation: now,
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
    dateCreation: now,
  });

  upsert(etudiants, {
    _id: id,
    nom: `Etudiant${String(number).padStart(3, "0")}`,
    prenom: "Demo",
    email,
    niveau: ["L1", "L2", "L3", "M1", "M2"][(number - 1) % 5],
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
    dateCreation: now,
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

  upsert(formations, {
    _id: id,
    titre: `Formation Demo ${String(index).padStart(2, "0")}`,
    description: "Formation fictive utilisee pour les demonstrations.",
    categorie: ["Developpement", "Data", "Securite", "Gestion"][ (index - 1) % 4 ],
    prix: Decimal128.fromString(String(100 + (index - 1) * 25)),
    dureeHeures: 12 + ((index - 1) % 24),
    capaciteMax: 8 + ((index - 1) % 5),
    formateurId: trainerId(101 + ((index - 1) % 20)),
    dateDebut: new Date(Date.UTC(2026, 0, 10 + ((index - 1) % 20))),
    dateFin: new Date(Date.UTC(2026, 5, 10 + ((index - 1) % 20))),
    statut: "OUVERTE",
  });
}

// Demo grade for a confirmed enrollment, or null for one in four of them.
// Fully deterministic: a level per student (6 to 17) plus a small variation per
// enrollment (0 to 2), in quarter points. These constants give 30 students two
// grades and put two equal averages (17.00) in the top 5 students.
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
  const note = statut === "CONFIRMEE" ? gradeFor(index, studentNumber) : null;

  if (note !== null) {
    gradeCount += 1;
  }

  upsert(inscriptions, {
    _id: id,
    etudiantId: studentId(studentNumber),
    formationId: formationId(formationNumber),
    dateInscription: new Date(Date.UTC(2026, 0, 1 + ((index - 1) % 28))),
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
