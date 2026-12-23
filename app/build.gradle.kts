plugins {
	alias(libs.plugins.android.application)
	alias(libs.plugins.ksp)
}

android {
	namespace = "com.riseup.werisedfw"
	compileSdk = 37

	defaultConfig {
		applicationId = "com.riseup.werisedfw"
		minSdk = 24
		targetSdk = 37
		versionCode = 3
		versionName = "1.3"

		testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
	}

	buildTypes {
		release {
			isMinifyEnabled = true
			isShrinkResources = true
			proguardFiles(
				getDefaultProguardFile("proguard-android-optimize.txt"),
				"proguard-rules.pro",
			             )
		}
		debug {
		}
	}

	compileOptions {
		sourceCompatibility = JavaVersion.VERSION_17
		targetCompatibility = JavaVersion.VERSION_17
	}
}

// Export the Room schema so every database version is on record and
// migrations can be checked against it. Commit the files under app/schemas/.
ksp {
	arg("room.schemaLocation", "$projectDir/schemas")
}

dependencies {
	implementation(libs.androidx.core.ktx)
	implementation(libs.androidx.activity.ktx)
	implementation(libs.androidx.appcompat)
	implementation(libs.material)
	implementation(libs.androidx.constraintlayout)
	implementation(libs.androidx.recyclerview)
	implementation(libs.androidx.viewpager2)
	implementation(libs.androidx.fragment.ktx)
	implementation(libs.androidx.preference.ktx)
	implementation(libs.androidx.lifecycle.runtime.ktx)
	implementation(libs.androidx.lifecycle.viewmodel.ktx)

	// Coroutines
	implementation(libs.kotlinx.coroutines.android)

	// Room
	implementation(libs.androidx.room.runtime)
	implementation(libs.androidx.room.ktx)
	ksp(libs.androidx.room.compiler)

	// OSMDroid
	implementation(libs.osmdroid.android)

	// ML Kit
	implementation(libs.mlkit.translate)
	implementation(libs.play.services.tasks)

	// Patch known vulnerabilities in transitive okhttp 3.0.0 / okio 1.6.0 pulled by mlkit:translate
	constraints {
		implementation(libs.okhttp) {
			because("Upgrade vulnerable transitive okhttp 3.0.0 and okio 1.6.0 pulled by com.google.mlkit:translate")
		}
	}

	testImplementation(libs.junit)
	androidTestImplementation(libs.androidx.junit)
	androidTestImplementation(libs.androidx.espresso.core)
}
