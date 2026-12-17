function executionStats(explanation) {
  return explanation.executionStats;
}

function firstStage(explanation) {
  if (explanation.queryPlanner.winningPlan.queryPlan) {
    return explanation.queryPlanner.winningPlan.queryPlan.stage;
  }
  return explanation.queryPlanner.winningPlan.stage;
}

function printComparison(name, collectionName, query, indexName, indexHint) {
  const collection = db.getCollection(collectionName);

  const collscanPlan = collection
    .find(query)
    .hint({ $natural: 1 })
    .explain("executionStats");
  const ixscanPlan = collection
    .find(query)
    .hint(indexHint)
    .explain("executionStats");

  const collscanStats = executionStats(collscanPlan);
  const ixscanStats = executionStats(ixscanPlan);

  print(name);
  print("  COLLSCAN");
  print("    stage=" + firstStage(collscanPlan));
  print("    nReturned=" + collscanStats.nReturned);
  print("    totalKeysExamined=" + collscanStats.totalKeysExamined);
  print("    totalDocsExamined=" + collscanStats.totalDocsExamined);
  print("    executionTimeMillis=" + collscanStats.executionTimeMillis);

  print("  IXSCAN (" + indexName + ")");
  print("    stage=" + firstStage(ixscanPlan));
  print("    nReturned=" + ixscanStats.nReturned);
  print("    totalKeysExamined=" + ixscanStats.totalKeysExamined);
  print("    totalDocsExamined=" + ixscanStats.totalDocsExamined);
  print("    executionTimeMillis=" + ixscanStats.executionTimeMillis);
}

printComparison(
  "Requete 1: formations par categorie",
  "formations",
  { categorie: "Data" },
  "categorie_1",
  { categorie: 1 }
);

printComparison(
  "Requete 2: inscriptions par formation",
  "inscriptions",
  { formationId: ObjectId("000000000000000000000201") },
  "formationId_1",
  { formationId: 1 }
);

printComparison(
  "Requete 3: index compose etudiantId + formationId",
  "inscriptions",
  {
    etudiantId: ObjectId("000000000000000000000001"),
    formationId: ObjectId("000000000000000000000201"),
  },
  "etudiantId_1_formationId_1",
  { etudiantId: 1, formationId: 1 }
);
