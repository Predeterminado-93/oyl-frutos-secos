 import java.util.Properties
import java.io.FileInputStream

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.ksp)
    id("jacoco")
}

android {
    namespace = "com.OYL.frutossecos"
    compileSdk {
        version = release(37)
    }

    defaultConfig {
        applicationId = "com.OYL.frutossecos"
        minSdk = 26
        targetSdk = 37
        versionCode = 1
        versionName = "1.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    val keystorePropertiesFile = rootProject.file("keystore.properties")
    val keystoreProperties = Properties()
    val hasKeystore = keystorePropertiesFile.exists()
    if (hasKeystore) {
        keystoreProperties.load(FileInputStream(keystorePropertiesFile))
    }

    signingConfigs {
        create("release") {
            if (hasKeystore) {
                storeFile = rootProject.file(keystoreProperties.getProperty("storeFile") ?: "oyl-release-key.jks")
                storePassword = keystoreProperties.getProperty("storePassword") ?: ""
                keyAlias = keystoreProperties.getProperty("keyAlias") ?: ""
                keyPassword = keystoreProperties.getProperty("keyPassword") ?: ""
            }
        }
    }

    buildTypes {
        debug {
            enableUnitTestCoverage = true
        }
        release {
            if (hasKeystore) {
                signingConfig = signingConfigs.getByName("release")
            }
            optimization {
                enable = false
            }
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
    buildFeatures {
        compose = true
    }
    testOptions {
        unitTests {
            isReturnDefaultValues = true
        }
    }
}

kotlin {
    jvmToolchain(11)
}

dependencies {
    // Compose BOM
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.material.icons.extended)
    implementation(libs.androidx.compose.animation)


    // Core
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.splashscreen)

    // Navigation
    implementation(libs.androidx.navigation.compose)

    // Room
    implementation(libs.androidx.room.runtime)
    implementation(libs.androidx.room.ktx)
    ksp(libs.androidx.room.compiler)

    // Retrofit + OkHttp
    implementation(libs.retrofit)
    implementation(libs.retrofit.gson)
    implementation(libs.okhttp.logging)

    // Coroutines
    implementation(libs.kotlinx.coroutines.android)

    // Coil (imágenes)
    implementation(libs.coil.compose)
    implementation(libs.coil.network)

    // Accompanist Permissions
    implementation(libs.accompanist.permissions)

    // ZXing (QR)
    implementation(libs.zxing.core)
    implementation("androidx.camera:camera-core:1.4.2")
    implementation("androidx.camera:camera-camera2:1.4.2")
    implementation("androidx.camera:camera-lifecycle:1.4.2")
    implementation("androidx.camera:camera-view:1.4.2")

    // Maps
    implementation(libs.maps.compose)
    implementation(libs.play.services.maps)

    // Tests
    testImplementation(libs.junit)
    testImplementation("io.kotest:kotest-assertions-core:5.9.1")
    testImplementation("io.mockk:mockk:1.14.5")
    testImplementation("org.jetbrains.kotlinx:kotlinx-coroutines-test:1.10.2")
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(libs.androidx.junit)
    debugImplementation(libs.androidx.compose.ui.test.manifest)
    debugImplementation(libs.androidx.compose.ui.tooling)
}

tasks.register<JacocoReport>("coveragePresentacion") {
    dependsOn("testDebugUnitTest")
    group = "verification"
    description = "Genera un reporte de coverage limpio enfocado en las clases con pruebas unitarias."

    reports {
        html.required.set(true)
        xml.required.set(false)
        csv.required.set(false)
        html.outputLocation.set(layout.buildDirectory.dir("reports/coverage/test/debug"))
    }

    val clasesProbadas = fileTree(
        layout.buildDirectory.dir("intermediates/built_in_kotlinc/debug/compileDebugKotlin/classes")
    ) {
        include(
            // Repositories
            "**/ProductoRepository.class",          "**/ProductoRepository\$*.class",
            "**/CarritoRepository.class",           "**/CarritoRepository\$*.class",
            "**/UsuarioRepository.class",           "**/UsuarioRepository\$*.class",
            "**/NotificacionRepository.class",      "**/NotificacionRepository\$*.class",
            "**/PedidoRepository.class",            "**/PedidoRepository\$*.class",
            "**/PedidoConfirmacionResultado.class", "**/ProductoConStockBajo.class",
            "**/PedidoRepositoryKt.class",
            // ViewModels e UiStates
            "**/CatalogoViewModel.class",           "**/CatalogoViewModel\$*.class",          "**/CatalogoUiState.class",
            "**/LoginViewModel.class",              "**/LoginViewModel\$*.class",             "**/LoginUiState.class",
            "**/RegistroViewModel.class",           "**/RegistroViewModel\$*.class",          "**/RegistroUiState.class",
            "**/PerfilViewModel.class",             "**/PerfilViewModel\$*.class",            "**/PerfilUiState.class",
            "**/CarritoViewModel.class",            "**/CarritoViewModel\$*.class",           "**/CarritoUiState.class",
            "**/DetalleViewModel.class",            "**/DetalleViewModel\$*.class",           "**/DetalleUiState.class",
            "**/NotificacionesViewModel.class",     "**/NotificacionesViewModel\$*.class",    "**/NotificacionesUiState.class",
            "**/GestionInventarioViewModel.class",  "**/GestionInventarioViewModel\$*.class", "**/GestionInventarioUiState.class",
            "**/GestionProductosViewModel.class",   "**/GestionProductosViewModel\$*.class",  "**/GestionProductosUiState.class",
            "**/EscanerQrViewModel.class",          "**/EscanerQrViewModel\$*.class",         "**/EscanerUiState.class",
            "**/MapaViewModel.class",               "**/MapaViewModel\$*.class",              "**/MapaUiState.class",
            "**/PedidosViewModel.class",            "**/PedidosViewModel\$*.class",           "**/PedidosUiState.class",
            "**/DashboardViewModel.class",          "**/DashboardViewModel\$*.class",         "**/DashboardUiState.class",
            "**/ConfirmacionViewModel.class",       "**/ConfirmacionViewModel\$*.class",      "**/ConfirmacionUiState.class"
        )
    }

    classDirectories.setFrom(clasesProbadas)
    sourceDirectories.setFrom(files("src/main/java"))
    executionData.setFrom(
        layout.buildDirectory.file("outputs/unit_test_code_coverage/debugUnitTest/testDebugUnitTest.exec")
    )
}