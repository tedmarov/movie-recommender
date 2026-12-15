plugins {
    java
    application
}

group = "app.recommender"
version = "1.0-SNAPSHOT"

repositories {
    mavenCentral()
}

java {
    toolchain {
        languageVersion.set(JavaLanguageVersion.of(17))
    }
}

application {
    mainClass.set("app.recommender.Main")
}

tasks.test {
    useJUnitPlatform()
}

tasks.register<JavaExec>("runWeb") {
    classpath = sourceSets.main.get().runtimeClasspath
    mainClass.set("app.recommender.MovieWebServer")
    jvmArgs("-Djava.net.preferIPv4Stack=true")
}

dependencies {
    implementation("org.apache.commons:commons-csv:1.12.0")
    testImplementation(platform("org.junit:junit-bom:5.11.4"))
    testImplementation("org.junit.jupiter:junit-jupiter")
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")
}
