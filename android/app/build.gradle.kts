import java.util.Properties

plugins {
    alias(libs.plugins.agp.app)
}

/**
 * application 模块 —— 只装壳：入口类、设置页注入器、图标、字符串、清单。
 *
 * 业务全部在 `:core-spark`；`edition` flavor 区分 lite（无工具层）与 full（带 `:core-tools`）。
 * 两个 flavor 用不同 applicationId（lite 保持 base 包、full 用 douyinpro），可同时安装；
 * 同装时由 SparkerEntry 的互斥守卫让 lite 让位给 full，避免双注入。
 *
 * 打包：`./gradlew :app:assembleRelease`
 */

// 签名信息读取自根目录 release-signing.properties（不入库），缺失时不签名
val releaseSigning =
    rootProject.file("release-signing.properties").takeIf { it.exists() }?.let { props ->
        Properties().apply { props.inputStream().use { load(it) } }
    }

android {
    namespace = "com.tiantong.spark.shell"
    buildToolsVersion = "36.0.0"
    compileSdk = 36

    if (releaseSigning != null) {
        signingConfigs {
            create("release") {
                storeFile = rootProject.file(releaseSigning.getProperty("storeFile"))
                storePassword = releaseSigning.getProperty("storePassword")
                keyAlias = releaseSigning.getProperty("keyAlias")
                keyPassword = releaseSigning.getProperty("keyPassword")
            }
        }
    }

    defaultConfig {
        // 应用 id 与版本号唯一真源：每次构建前只改下面两行 sparkCode / sparkName
        applicationId = "io.github.tiantong007.douyinspark"
        // versionCode = MAJOR*100000 + MINOR*1000 + PATCH，见 AGENTS.md 版本号段
        val sparkCode = 306022
        val sparkName = "v3.6.22"
        versionCode = sparkCode
        versionName = sparkName
        minSdk = 28
        targetSdk = 36
    }

    // 两种产品形态：
    //   standalone —— 只服务续火花，Provider 仅允许本模块 / 抖音 / root
    //   bridge     —— 额外允许 adb shell 与 AutoJs6 只读，供 dy.js 等外部脚本取数据
    // 两者 applicationId 不同，可同时安装；同装时 lite 自动让位给 full（互斥守卫）。
    flavorDimensions += "edition"
    productFlavors {
        // A 版：只续火花，给别人用，无工具层、无外部接口
        // 独立包名 → 独立商店条目、独立自动更新；lite 保持 base 包（存量用户无感），full 用 douyinpro
        create("lite") {
            dimension = "edition"
            applicationId = "io.github.tiantong007.douyinspark"
            manifestPlaceholders["bridgeEnabled"] = "false"
            manifestPlaceholders["appLabel"] = "抖音续火花cc"
        }
        // B 版：自用全功能，带工具层 + 只读 Provider 接口
        create("full") {
            dimension = "edition"
            versionNameSuffix = "-full"
            applicationId = "io.github.tiantong007.douyinpro"
            manifestPlaceholders["bridgeEnabled"] = "true"
            manifestPlaceholders["appLabel"] = "抖音procc"
        }
    }

    // 不按 ABI 分包：工程无 native 库，纯 Java/Kotlin，一个 APK 通吃所有设备。
    // 之前开 splits.abi 会产出两份 MD5 相同的包（armeabi-v7a 是假的），已关闭。
    splits {
        abi {
            isEnable = false
            reset()
            isUniversalApk = false
        }
    }

    buildFeatures {
        buildConfig = true
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles("proguard-base.pro")
            signingConfig = releaseSigning?.let { signingConfigs["release"] }
        }
        debug {
            // 调试包与发布包同一签名（覆盖安装不丢登录态，便于真机联调）
            signingConfig = releaseSigning?.let { signingConfigs["release"] }
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_21
        targetCompatibility = JavaVersion.VERSION_21
    }

    packaging {
        resources {
            merges += "META-INF/xposed/*"
        }
    }

    lint {
        abortOnError = true
        checkReleaseBuilds = false
    }
}

dependencies {
    implementation(project(":core-spark"))
    "fullImplementation"(project(":core-tools"))
    compileOnly(libs.libxposed.api)

}
