plugins {
    id("net.fabricmc.fabric-loom") version "1.19.7"
}

base {
    archivesName.set("hoeng_MRTS-fabric")
}

dependencies {
    minecraft("com.mojang:minecraft:${property("minecraft_version")}")
    implementation("net.fabricmc:fabric-loader:${property("fabric_loader_version")}")
    implementation("net.fabricmc.fabric-api:fabric-api:${property("fabric_api_version")}")

    implementation(project(":common"))
    include(project(":common"))
    include("org.shredzone.commons:commons-suncalc:${property("suncalc_version")}")
}

tasks.processResources {
    val props = mapOf(
        "version" to project.version.toString(),
        "minecraftVersion" to project.property("minecraft_version").toString(),
        "loaderVersion" to project.property("fabric_loader_version").toString()
    )
    inputs.properties(props)
    filesMatching("fabric.mod.json") {
        expand(props)
    }
}
