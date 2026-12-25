// Demonstration of the CRUD operators required by the specification (section 11):
// $lt, $lte, $gt, updateOne, updateMany, deleteOne, deleteMany.
// Everything runs in a throwaway collection created by this script, with a unique
// "_demo_" name, and dropped at the end. Business collections are never touched.
// Usage (from the repository root): see README.md, "Démonstration des opérateurs".

const demoName = "_demo_crud_" + new ObjectId().toString();
db.createCollection(demoName);
const demo = db.getCollection(demoName);

function show(title, value) {
  print("\n=== " + title + " ===");
  printjson(value);
}

try {
  demo.insertMany([
    { _id: 1, titre: "Cours A", prix: 100, places: 10, statut: "OUVERTE" },
    { _id: 2, titre: "Cours B", prix: 250, places: 0, statut: "OUVERTE" },
    { _id: 3, titre: "Cours C", prix: 400, places: 25, statut: "BROUILLON" },
    { _id: 4, titre: "Cours D", prix: 550, places: 5, statut: "TERMINEE" },
    { _id: 5, titre: "Cours E", prix: 700, places: 0, statut: "TERMINEE" },
  ]);

  // $lt: strictly lower than
  show("$lt: prix < 250", demo.find({ prix: { $lt: 250 } }).toArray());
  // $lte: lower than or equal to
  show("$lte: prix <= 250", demo.find({ prix: { $lte: 250 } }).toArray());
  // $gt: strictly greater than
  show("$gt: places > 5", demo.find({ places: { $gt: 5 } }).toArray());

  // updateOne: modifies the first matching document only
  show("updateOne", demo.updateOne({ _id: 3 }, { $set: { statut: "OUVERTE" } }));
  // updateMany: modifies every matching document
  show("updateMany", demo.updateMany({ statut: "OUVERTE" }, { $inc: { prix: 10 } }));
  show("after updates", demo.find().sort({ _id: 1 }).toArray());

  // deleteOne: removes the first matching document only
  show("deleteOne", demo.deleteOne({ places: 0 }));
  // deleteMany: removes every matching document
  show("deleteMany", demo.deleteMany({ statut: "TERMINEE" }));
  show("after deletes", demo.find().sort({ _id: 1 }).toArray());
} finally {
  // Only the collection created above is dropped.
  demo.drop();
}
