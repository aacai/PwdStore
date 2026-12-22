import org.jetbrains.kotlin.gradle.plugin.mpp.NativeBuildType

plugins {
    kotlin("multiplatform")
    id("com.google.devtools.ksp")
}

// 与 ohosApp/entry/oh-package.json5 中 @kuikly-open/render 的版本保持一致
val kuiklyVersion = "2.26.0-2.0.21-ohos"

kotlin {
    ohosArm64 {
        binaries.sharedLib("shared") {
            freeCompilerArgs += "-Xadd-light-debug=enable"
            linkerOpts += "--build-id=sha1"
            if (buildType == NativeBuildType.RELEASE) {
                linkerOpts += "--gc-sections"
            }
        }
    }

    sourceSets {
        commonMain.dependencies {
            implementation("com.tencent.kuikly-open:core:$kuiklyVersion")
            implementation("com.tencent.kuikly-open:core-annotations:$kuiklyVersion")
        }
    }
}

dependencies {
    add("kspOhosArm64", "com.tencent.kuikly-open:core-ksp:$kuiklyVersion")
}

ksp {
    arg("catchException", "false")
}
