import com.vanniktech.maven.publish.AndroidSingleVariantLibrary
import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    alias(libs.plugins.android.library)
    alias(libs.plugins.kotlin.android)
    id("com.vanniktech.maven.publish") version "0.35.0"
}

group = "com.qasimha.android"
version = "0.1.0"

android {
    namespace = "com.qasimha.android.sdk"
    compileSdk = 35

    defaultConfig {
        minSdk = 24
        consumerProguardFiles("consumer-rules.pro")
        aarMetadata {
            minCompileSdk = 35
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }

    lint {
        abortOnError = true
        warningsAsErrors = false
        checkReleaseBuilds = true
    }
}

kotlin {
    explicitApi()
    compilerOptions {
        jvmTarget.set(JvmTarget.JVM_11)
    }
}

dependencies {
    api(libs.androidx.appcompat)
    implementation(libs.androidx.browser)
    implementation(libs.androidx.core.ktx)

    testImplementation(libs.junit)
    testImplementation(libs.json)
}

mavenPublishing {
    coordinates("com.qasimha.android", "sdk", version.toString())

    configure(
        AndroidSingleVariantLibrary(
            variant = "release",
            sourcesJar = true,
            publishJavadocJar = true,
        )
    )

    publishToMavenCentral()
    signAllPublications()

    pom {
        name.set("Qasimha SDK for Android")
        description.set("Presents a Qasimha hosted checkout from a merchant app and reports the outcome.")
        url.set("https://github.com/Qasimah-com/android-sdk")
        licenses {
            license {
                name.set("MIT License")
                url.set("https://opensource.org/licenses/MIT")
            }
        }
        developers {
            developer {
                name.set("Qasimha Integration Support")
                email.set("customercare@qasimha.com")
                organization.set("Qasimha")
                organizationUrl.set("https://github.com/Qasimah-com")
            }
        }
        scm {
            url.set("https://github.com/Qasimah-com/android-sdk")
            connection.set("scm:git:https://github.com/Qasimah-com/android-sdk.git")
            developerConnection.set("scm:git:ssh://git@github.com/Qasimah-com/android-sdk.git")
        }
    }
}
