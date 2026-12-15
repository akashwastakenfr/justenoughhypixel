plugins {
    id("java-library")
}

dependencies {
    compileOnly("com.velocitypowered:velocity-api:3.5.0-SNAPSHOT")
    annotationProcessor("com.velocitypowered:velocity-api:3.5.0-SNAPSHOT")

    implementation(project(":commons"))
    implementation(project(":database"))
}

java {
    toolchain.languageVersion.set(JavaLanguageVersion.of(25))
}
