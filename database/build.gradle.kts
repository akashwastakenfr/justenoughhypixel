plugins {
    id("java-library")
}

dependencies {
    // SQLite is the primary datastore: one file, WAL mode, zero server process.
    api("org.xerial:sqlite-jdbc:3.46.1.3")
    // BSON Document is kept as the in-memory document type, stored as Extended JSON.
    api("org.mongodb:bson:5.1.4")
    api("com.google.code.gson:gson:2.11.0")

    compileOnly("org.projectlombok:lombok:1.18.44")
    annotationProcessor("org.projectlombok:lombok:1.18.44")
}
