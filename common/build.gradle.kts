plugins {
    `java-library`
}

dependencies {
    api("org.shredzone.commons:commons-suncalc:${property("suncalc_version")}")

    testImplementation("org.junit.jupiter:junit-jupiter:${property("junit_version")}")
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")
}
