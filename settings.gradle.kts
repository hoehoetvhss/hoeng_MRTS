pluginManagement {
    repositories {
        maven("https://maven.fabricmc.net/") {
            name = "Fabric"
        }
        maven("https://repo.papermc.io/repository/maven-public/") {
            name = "PaperMC"
        }
        gradlePluginPortal()
        mavenCentral()
    }
}

rootProject.name = "hoeng_MRTS"

include(":common", ":bukkit", ":fabric")
