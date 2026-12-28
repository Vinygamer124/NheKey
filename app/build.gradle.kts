plugins { id("com.android.application"); id("org.jetbrains.kotlin.android") }
android {
  namespace = "com.alex.nhekey"; compileSdk = 35
  defaultConfig { applicationId = "com.alex.nhekey"; minSdk = 28; targetSdk = 35; versionCode = System.getenv("GITHUB_RUN_NUMBER")?.toInt() ?: 1; versionName = "1.0" }
  androidResources { noCompress += listOf("xz", "bin") }
  signingConfigs { create("fixed") {
    storeFile = rootProject.file("nhekey.p12"); storeType = "pkcs12"; keyAlias = "nhekey"
    storePassword = System.getenv("KEYSTORE_PASSWORD"); keyPassword = storePassword } }
  buildTypes { release { isMinifyEnabled = true; isShrinkResources = true
    proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"))
    signingConfig = signingConfigs.getByName("fixed") } }
  compileOptions { sourceCompatibility = JavaVersion.VERSION_17; targetCompatibility = JavaVersion.VERSION_17 }
  kotlinOptions { jvmTarget = "17" }
}
dependencies { implementation("com.google.android.material:material:1.12.0"); implementation("org.tukaani:xz:1.10"); implementation("androidx.autofill:autofill:1.1.0") }
