plugins {
    id("io.github.goooler.shadow")
}

dependencies {
    compileOnly("com.velocitypowered:velocity-api:3.5.0-SNAPSHOT")
    annotationProcessor("com.velocitypowered:velocity-api:3.5.0-SNAPSHOT")
    
    implementation(project(":commons"))
    // Social services run inside the proxy JVM on the laptop profile (2 fewer JVMs).
    implementation(project(":service.friend"))
    implementation(project(":service.party"))
    implementation(project(":discord-sync"))
    implementation("redis.clients:jedis:5.1.5")
    implementation("com.google.code.gson:gson:2.11.0")
}


tasks.shadowJar {
    archiveFileName.set("CoreProxy.jar")
    mergeServiceFiles()
    // Velocity never loads world or entity classes. Excluding those jars keeps
    // the proxy plugin small instead of shipping a second Minestom copy.
    exclude("net/minestom/**")
    exclude("net/hollowcube/**")
}

tasks.build {
    dependsOn(tasks.shadowJar)
}
