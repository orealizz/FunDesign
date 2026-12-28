plugins { kotlin("jvm") version "2.5.20-Beta1" }
group = "su.funtime"
version = "1.0.0"
repositories {
    mavenLocal()
    mavenCentral()
    maven("https://repo.papermc.io/repository/maven-public/")
    maven("https://repo.extendedclip.com/releases/")
}
val serverDir = providers.gradleProperty("serverDir").orElse("../server").get()
val projects = providers.gradleProperty("projectsDir").orElse("../").get()
val libraryJar = providers.gradleProperty("funLibraryJar").orElse("$projects/FunLibrary/target/FunLibrary-1.0-SNAPSHOT.jar").get()
dependencies {
    compileOnly("io.papermc.paper:paper-api:26.3.build.49-alpha")
    compileOnly("net.luckperms:api:5.4")
    compileOnly("me.clip:placeholderapi:2.12.3")
    compileOnly(files("$serverDir/versions/26.3/leaf-26.3.jar"))
    compileOnly(fileTree("$serverDir/libraries") { include("**/netty-*.jar","**/datafixerupper-*.jar","**/fastutil-*.jar","**/authlib-*.jar","**/brigadier-*.jar") })
    compileOnly(files(libraryJar))
    testImplementation(kotlin("test-junit5"))
    testRuntimeOnly("org.junit.platform:junit-platform-launcher:1.12.2")
    testRuntimeOnly("org.junit.jupiter:junit-jupiter-engine:5.12.2")
    testImplementation("io.papermc.paper:paper-api:26.3.build.49-alpha")
    testImplementation("net.kyori:adventure-text-minimessage:5.2.0")
    testImplementation(files(libraryJar))
}
kotlin { jvmToolchain(25) }
tasks.processResources { filesMatching("plugin.yml") { expand("version" to project.version) } }
tasks.test { useJUnitPlatform() }


val distribution by tasks.registering(Zip::class) {
    archiveFileName.set("FunDesign-${project.version}.zip")
    destinationDirectory.set(layout.buildDirectory.dir("distributions"))
    from(tasks.jar)
    from(libraryJar)
    from("README.md")
    from("src/main/resources") {
        exclude("plugin.yml")
        into("defaults")
    }
}
tasks.build { dependsOn(distribution) }

val bridge by sourceSets.creating {
    java.srcDir("integrations/src")
    compileClasspath += sourceSets.main.get().compileClasspath + fileTree("integrations/base") { include("*.jar") }
}
val tools by sourceSets.creating {
    java.srcDir("integrations/tool")
}
dependencies {
    add(tools.implementationConfigurationName, "org.ow2.asm:asm-tree:9.9")
}
val themedPlugins by tasks.registering(JavaExec::class) {
    dependsOn(bridge.classesTaskName, tools.classesTaskName)
    classpath = tools.runtimeClasspath
    mainClass.set("BuildPlugins")
    args(layout.buildDirectory.dir("classes/java/bridge").get().asFile, file("integrations/base"), layout.buildDirectory.dir("themed").get().asFile)
}

if (file("integrations/base/TAB.v6.2.1.jar").isFile) {
    distribution.configure {
        dependsOn(themedPlugins)
        from(layout.buildDirectory.dir("themed")) { include("*.jar") }
        from(layout.buildDirectory.file("themed/messages.yml")) { into("WorldGuard") }
    }
}
