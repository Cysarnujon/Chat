import java.awt.Color
import java.awt.RenderingHints
import java.awt.image.BufferedImage
import java.io.ByteArrayInputStream
import java.util.Base64
import java.util.Properties
import javax.imageio.ImageIO

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

// Assinatura consistente (para atualizar por cima sem desinstalar):
// lê de ~/workspace/tools/chat-signing.properties (fora do repo) ou das
// variáveis de ambiente usadas no GitHub Actions. Sem nenhum dos dois,
// o build usa a assinatura padrão e não quebra.
val signingPropsFile = listOf(
    System.getenv("HOME")?.let { file("$it/workspace/tools/chat-signing.properties") },
    file("${System.getProperty("user.home")}/workspace/tools/chat-signing.properties"),
    file("${rootDir}/../tools/chat-signing.properties")
).firstOrNull { it != null && it.exists() } ?: file("chat-signing.properties")
val signingProps = Properties().apply {
    if (signingPropsFile.exists()) signingPropsFile.inputStream().use { load(it) }
}
fun signingValue(envName: String, propName: String): String? =
    System.getenv(envName)?.takeIf { it.isNotBlank() }
        ?: signingProps.getProperty(propName)?.takeIf { it.isNotBlank() }
val chatStoreFile = signingValue("CHAT_KEYSTORE_PATH", "storeFile")
val chatStorePassword = signingValue("CHAT_KEYSTORE_PASSWORD", "storePassword")
val chatKeyAlias = signingValue("CHAT_KEY_ALIAS", "keyAlias")
val chatKeyPassword = signingValue("CHAT_KEY_PASSWORD", "keyPassword")
val hasChatSigning = chatStoreFile != null && file(chatStoreFile).exists() &&
    chatStorePassword != null && chatKeyAlias != null && chatKeyPassword != null


android {
    namespace = "com.cysarnujon.chat"
    compileSdk = 35
    buildToolsVersion = "35.0.0"

    defaultConfig {
        applicationId = "com.cysarnujon.chat"
        minSdk = 26
        targetSdk = 35
        versionCode = 101
        versionName = "3.23.49"
    }

    signingConfigs {
        if (hasChatSigning) {
            create("chat") {
                storeFile = file(chatStoreFile!!)
                storePassword = chatStorePassword
                keyAlias = chatKeyAlias
                keyPassword = chatKeyPassword
            }
        }
    }

    buildTypes {
        debug {
            if (hasChatSigning) signingConfig = signingConfigs.getByName("chat")
        }
        release {
            if (hasChatSigning) signingConfig = signingConfigs.getByName("chat")
            isMinifyEnabled = false
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions {
        jvmTarget = "17"
    }
    buildFeatures {
        compose = true
    }
    sourceSets {
        getByName("main") {
            // PNGs do ícone gerados no build (v2.7).
            res.srcDirs("src/main/res", "build/generated/appIcon/res")
        }
    }
    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }
}

dependencies {
    val composeBom = platform("androidx.compose:compose-bom:2024.12.01")
    implementation(composeBom)
    androidTestImplementation(composeBom)

    implementation("androidx.core:core-ktx:1.15.0")
    implementation("androidx.activity:activity-compose:1.9.3")
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-graphics")
    implementation("androidx.compose.ui:ui-text-google-fonts:1.7.6")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")
    implementation("androidx.datastore:datastore-preferences:1.1.1")
    implementation("androidx.security:security-crypto:1.1.0-alpha06")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.9.0")
    implementation("com.squareup.okhttp3:okhttp:4.12.0")
    implementation("androidx.work:work-runtime-ktx:2.9.1")
}


// ---- Ícone do aplicativo (v2.7) ----
// O balãozinho enviado pelo usuário fica guardado em texto
// (res/raw/app_icon_base64.txt) para o código poder ser publicado;
// esta tarefa gera os PNGs do ícone adaptativo e dos mipmaps
// legados durante o build, sem deformar a imagem.
val generateAppIcon by tasks.registering {
    val source = layout.projectDirectory.file(
        "src/main/res/raw/app_icon_base64.txt"
    )
    val outDir = layout.projectDirectory.dir("build/generated/appIcon/res")
    inputs.file(source)
    outputs.dir(outDir)
    doLast {
        val bytes = Base64.getMimeDecoder().decode(
            source.asFile.readText().trim()
        )
        val original = ImageIO.read(
            ByteArrayInputStream(bytes)
        )
        fun writePng(relative: String, size: Int, insetFraction: Double) {
            val image = BufferedImage(
                size, size, BufferedImage.TYPE_INT_ARGB
            )
            val g = image.createGraphics()
            g.setRenderingHint(
                RenderingHints.KEY_INTERPOLATION,
                RenderingHints.VALUE_INTERPOLATION_BILINEAR
            )
            g.setRenderingHint(
                RenderingHints.KEY_ANTIALIASING,
                RenderingHints.VALUE_ANTIALIAS_ON
            )
            // Fundo preto combinando com a imagem.
            g.color = Color.BLACK
            g.fillRect(0, 0, size, size)
            val inset = (size * insetFraction).toInt()
            g.drawImage(
                original, inset, inset, size - inset * 2,
                size - inset * 2, null
            )
            g.dispose()
            val file = outDir.file(relative).asFile
            file.parentFile.mkdirs()
            ImageIO.write(image, "png", file)
        }
        // Primeiro plano do ícone adaptativo (108dp; a imagem já
        // tem respiro, então entra quase inteira).
        writePng("drawable/ic_launcher_foreground_img.png", 432, 0.04)
        // Mipmaps legados (aparelhos antigos/sem ícone adaptativo).
        val densities = mapOf(
            "mipmap-mdpi" to 48,
            "mipmap-hdpi" to 72,
            "mipmap-xhdpi" to 96,
            "mipmap-xxhdpi" to 144,
            "mipmap-xxxhdpi" to 192
        )
        for ((folder, size) in densities) {
            writePng("$folder/ic_launcher.png", size, 0.0)
            writePng("$folder/ic_launcher_round.png", size, 0.0)
        }
    }
}

tasks.named("preBuild") { dependsOn(generateAppIcon) }
