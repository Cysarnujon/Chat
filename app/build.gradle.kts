import java.util.Properties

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
        versionCode = 17
        versionName = "2.6"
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
}
