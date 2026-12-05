plugins {
    id("org.jetbrains.kotlin.jvm")
}

java {
    sourceCompatibility = JavaVersion.VERSION_17
    targetCompatibility = JavaVersion.VERSION_17
}

kotlin { compilerOptions { jvmTarget = org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17 } }

dependencies {
    testImplementation("com.lemonappdev:konsist:0.17.3")
    testImplementation("junit:junit:4.13.2")
}

// Konsist reads the other modules' sources from the repository root.
tasks.test {
    workingDir = rootDir
    inputs.files(fileTree("$rootDir/designsystem/src/main"), fileTree("$rootDir/app/src/main"))
}
