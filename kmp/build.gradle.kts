plugins {
    id("com.android.application") version "9.3.1"
    // AGP 内置 Kotlin 仍需与 SDK 的元数据版本对齐。
    id("org.jetbrains.kotlin.multiplatform") version "2.4.21" apply false
}

android {
    namespace = "example.review.permissions"
    compileSdk { version = release(37) { minorApiLevel = 1 } }
    defaultConfig {
        minSdk = 24
        targetSdk = 36
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    flavorDimensions += "useCase"
    productFlavors {
        listOf("permissions", "mqtt", "standalone", "combined").forEach { name ->
            create(name) { dimension = "useCase" }
        }
    }
    testOptions.unitTests.isIncludeAndroidResources = true
}

dependencies {
    "mqttImplementation"(jdcr.mqtt)
    "permissionsImplementation"(jdcr.permissions)
    "testPermissionsImplementation"("junit:junit:4.13.2")
    "testPermissionsImplementation"("org.robolectric:robolectric:4.10.3")

    // 保留公共日志链路，纯功能组合不应引入相机预览或播放器界面。
    "standaloneImplementation"(jdcr.player)
    "standaloneImplementation"(jdcr.http)
    "standaloneImplementation"(jdcr.android.qr)
    "standaloneImplementation"(jdcr.android.recorder)
    "standaloneImplementation"(jdcr.android.files)
    "standaloneImplementation"(jdcr.android.server)
    "standaloneImplementation"(jdcr.images)

    val catalog = project.extensions.getByType<VersionCatalogsExtension>().named("jdcr")
    catalog.libraryAliases.forEach { alias ->
        "combinedImplementation"(catalog.findLibrary(alias).get())
    }
}

tasks.register("verifySdkDependencies") {
    doLast {
        for (name in listOf("permissions", "mqtt", "standalone", "combined")) {
            val modules = configurations.getByName("${name}DebugRuntimeClasspath")
                .resolvedConfiguration.resolvedArtifacts.map { it.moduleVersion.id }.distinct()
            val groups = modules.map { it.group }.toSet()
            val logChain = setOf("com.github.ljwx.JdcrDevBase", "com.github.ljwx.jdcrlog")
            check(groups.containsAll(logChain)) { "$name 缺少公共日志依赖 ${logChain - groups}" }
            val hasMqtt = modules.any { it.name == "jdcrmqtt-android" }
            check(hasMqtt == (name == "mqtt" || name == "combined")) { "$name 的 MQTT 依赖与选择不符" }
            for (id in modules) {
                if (name == "mqtt") {
                    check(id.group != "io.ktor" && id.group != "com.ditchoom") { id }
                    if (id.group == "com.github.ljwx.jdcrhttp") check(id.name == "jdcrmqtt-android") { id }
                }
                val module = "${id.group}:${id.name}"
                if (id.group.startsWith("com.github.ljwx") || id.group.startsWith("com.github.jdcr")) {
                    check(id.version == jdcr.versions.sdk.get()) { "$name 依赖了 $id" }
                    check(module != "com.github.ljwx:JdcrPermissions") { "存在旧权限依赖" }
                    if (name == "permissions") {
                        check(id.group == "com.github.ljwx.JdcrPermissions" || id.group in logChain) { id }
                    }
                }
                if (name != "combined") {
                    check(id.name !in setOf("JdcrDevBase", "media3-ui", "appcompat")) { id }
                    check(id.group != "androidx.camera") { id }
                }
            }
        }
    }
}
