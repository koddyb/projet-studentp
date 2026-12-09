// Runs once on first Mongo startup (empty volume). Creates the app user and indexes.
const dbName = process.env.MONGO_DB || "formation";
const appDb = db.getSiblingDB(dbName);

appDb.createUser({
  user: process.env.MONGO_APP_USER,
  pwd: process.env.MONGO_APP_PASSWORD,
  roles: [{ role: "readWrite", db: dbName }],
});

["utilisateurs", "etudiants", "formateurs", "formations", "inscriptions"].forEach((c) =>
  appDb.createCollection(c)
);

appDb.utilisateurs.createIndex({ email: 1 }, { unique: true });
appDb.etudiants.createIndex({ email: 1 }, { unique: true });
appDb.formateurs.createIndex({ email: 1 }, { unique: true });
appDb.formations.createIndex({ categorie: 1 });
appDb.formations.createIndex({ formateurId: 1 });
appDb.inscriptions.createIndex({ formationId: 1 });
// Composite unique index: a student cannot enroll twice in the same course
appDb.inscriptions.createIndex({ etudiantId: 1, formationId: 1 }, { unique: true });
