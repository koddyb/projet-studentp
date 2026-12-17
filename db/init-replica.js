const admin = db.getSiblingDB("admin");
if (!admin.auth(process.env.MONGO_ROOT_USER, process.env.MONGO_ROOT_PASSWORD)) {
  throw new Error("MongoDB administrator authentication failed");
}

try {
  const status = rs.status();
  if (status.set !== "rs0") {
    throw new Error("Unexpected MongoDB replica set");
  }
} catch (error) {
  if (error.code !== 94) {
    throw error;
  }
  const result = rs.initiate({ _id: "rs0", members: [{ _id: 0, host: "mongo:27017" }] });
  if (result.ok !== 1) {
    throw new Error("MongoDB replica set initialization failed");
  }
}

for (let attempt = 0; attempt < 60; attempt += 1) {
  if (admin.hello().isWritablePrimary) {
    print("MongoDB replica set is ready");
    quit(0);
  }
  sleep(1000);
}
throw new Error("MongoDB replica set did not elect a primary");
