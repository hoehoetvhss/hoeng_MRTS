plugins {
    id("com.gradleup.shadow") version "9.6.1"
}

repositories {
    maven("https://hub.spigotmc.org/nexus/content/repositories/snapshots/") {
        name = "spigotmc"
    }
    maven("https://oss.sonatype.org/content/repositories/snapshots/") {
        name = "sonatype"
    }
}

dependencies {
    implementation(project(":common"))
    compileOnly("org.spigotmc:spigot-api:${property("spigot_api_version")}")
}

tasks.processResources {
    val props = mapOf(
        "version" to project.version.toString(),
        "minecraftVersion" to project.property("minecraft_version").toString()
    )
    inputs.properties(props)
    filesMatching("plugin.yml") {
        expand(props)
    }
}

tasks.shadowJar {
    archiveBaseName.set("hoeng_MRTS-bukkit")
    archiveClassifier.set("")
    relocate("org.shredzone.commons.suncalc", "com.hoeng.mrts.libs.suncalc")
    minimize()
}

tasks.jar {
    enabled = false
}

tasks.build {
    dependsOn(tasks.shadowJar)
}
