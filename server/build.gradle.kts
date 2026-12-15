plugins {
    id("io.github.goooler.shadow")
}

dependencies {
    // One shared classpath for every Minestom role. This avoids shipping the
    // same ~45 MB of dependencies once per server jar.
    implementation(project(":commons"))
    implementation(project(":database"))
    implementation(project(":core-skyblock"))
    implementation(project(":skyblock.hub"))
    implementation(project(":skyblock.island"))
    implementation(project(":skyblock.dungeon"))
    implementation(project(":skyblock.dungeon_hub"))
    implementation(project(":core-lobby"))
}

tasks.shadowJar {
    archiveFileName.set("JustEnoughHypixelServer.jar")
    mergeServiceFiles()
    manifest {
        attributes("Main-Class" to "fun.ascent.server.Bootstrap")
    }
}

tasks.build {
    dependsOn(tasks.shadowJar)
}
