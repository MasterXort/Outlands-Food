plugins {
    java
    id("xyz.jpenilla.run-paper") version "3.1.0"
}

group = "ru.outlands"
version = "0.1.0"

java {
    toolchain {
        languageVersion = JavaLanguageVersion.of(21)
    }
}

repositories {
    mavenCentral()
    maven("https://repo.papermc.io/repository/maven-public/")
    maven("https://repo.nexomc.com/releases/") {
        content { includeGroup("com.nexomc") }
    }
}

dependencies {
    compileOnly("io.papermc.paper:paper-api:1.21.11-R0.1-SNAPSHOT")
    // Nexo's published API, same version as on the server. Not transitive and compileOnly:
    // the plugin must also load without Nexo (soft-depend).
    compileOnly("com.nexomc:nexo:1.28.0") {
        isTransitive = false
    }

    // Shopkeepers API of a build that has StockItemPolicy. Not published to a repository: built in a sibling checkout
    // ../Outlands-Shopkeepers (./gradlew build), compileOnly because the plugin must also load without Shopkeepers.
    compileOnly(files("../Outlands-Shopkeepers/modules/api/build/libs/ShopkeepersAPI-2.28.1.jar"))

    testImplementation("io.papermc.paper:paper-api:1.21.11-R0.1-SNAPSHOT")
    testImplementation("org.junit.jupiter:junit-jupiter:6.1.3")
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")
}

tasks.withType<JavaCompile>().configureEach {
    options.encoding = "UTF-8"
}

tasks.processResources {
    val pluginVersion = project.version.toString()
    inputs.property("version", pluginVersion)
    filesMatching("plugin.yml") {
        expand("version" to pluginVersion)
    }
}

tasks.test {
    useJUnitPlatform()
    testLogging {
        events("passed", "failed", "skipped")
        showExceptions = true
    }
}

tasks.runServer {
    // Local test server. run-paper downloads Paper and asks to accept the Minecraft EULA on first start.
    minecraftVersion("1.21.11")
}
