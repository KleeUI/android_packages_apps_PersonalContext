plugins {
    `java-library`
}

java {
    sourceCompatibility = JavaVersion.VERSION_1_8
    targetCompatibility = JavaVersion.VERSION_1_8
}

sourceSets {
    main {
        java {
            setSrcDirs(listOf("src"))
        }
        resources {
            setSrcDirs(listOf("resources"))
        }
    }
}

dependencies {
    implementation(libs.guava)
    implementation(libs.javapoet)
    implementation(libs.androidx.annotation)
    implementation(libs.jsilver)
}

// In Gradle, we must ensure the META-INF service file exists.
// This task generates the file based on the 'processor_class' property from your BP file.
val generateServiceFile by tasks.registering {
    val resourcesDir = sourceSets.main.get().output.resourcesDir
    val processorClass = "com.android.personalcontext.safeparcel.SafeParcelProcessor"

    doLast {
        val serviceDir = File(resourcesDir, "META-INF/services")
        serviceDir.mkdirs()
        val file = File(serviceDir, "javax.annotation.processing.Processor")
        file.writeText(processorClass)
    }
}

tasks.named("classes") {
    dependsOn(generateServiceFile)
}
