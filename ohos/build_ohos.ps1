# 构建密码盒的 HarmonyOS Kuikly 业务 so，并拷贝到 DevEco 宿主工程
# 前置条件：安装 DevEco Studio 5.1.0+（HarmonyOS SDK API >= 18）与 JDK 17
param(
    [ValidateSet('Debug', 'Release')]
    [string]$BuildType = 'Debug'
)

$ErrorActionPreference = 'Stop'
$OhosDir = $PSScriptRoot

# 定位 OpenHarmony SDK（Kotlin/Native 需要 OHOS_SDK_HOME）
if (-not $env:OHOS_SDK_HOME) {
    $sdkRoot = $env:DEVECO_SDK_HOME
    if (-not $sdkRoot -and $env:TOOL_HOME) {
        $sdkRoot = Join-Path $env:TOOL_HOME 'sdk'
    }
    if (-not $sdkRoot) {
        throw '请设置 DEVECO_SDK_HOME、TOOL_HOME 或 OHOS_SDK_HOME 指向 DevEco SDK 目录'
    }
    $candidates = @(
        (Join-Path $sdkRoot 'default\openharmony'),
        (Join-Path $sdkRoot 'openharmony')
    )
    $env:OHOS_SDK_HOME = $candidates | Where-Object { Test-Path $_ } | Select-Object -First 1
    if (-not $env:OHOS_SDK_HOME) {
        throw "未在 $sdkRoot 下找到 OpenHarmony SDK"
    }
}
Write-Host "OHOS_SDK_HOME = $env:OHOS_SDK_HOME"

# Kotlin 2.0.21-KBA-010 需要 JDK 17
if (-not $env:JAVA_HOME -or -not (Test-Path (Join-Path $env:JAVA_HOME 'bin\javac.exe'))) {
    $jdk17 = 'C:\Program Files\Java\jdk-17'
    if (Test-Path $jdk17) {
        $env:JAVA_HOME = $jdk17
    }
}
if (-not $env:JAVA_HOME) {
    throw '请设置 JAVA_HOME 指向 JDK 17'
}
$env:PATH = (Join-Path $env:JAVA_HOME 'bin') + ';' + $env:PATH
Write-Host "JAVA_HOME = $env:JAVA_HOME"

$env:KUIKLY_AGP_VERSION = '7.4.2'
$env:KUIKLY_KOTLIN_VERSION = '2.0.21-KBA-010'

$task = if ($BuildType -eq 'Release') {
    ':kuiklyShared:linkSharedReleaseSharedOhosArm64'
} else {
    ':kuiklyShared:linkSharedDebugSharedOhosArm64'
}

Push-Location $OhosDir
try {
    & .\gradlew.bat $task --stacktrace
    if ($LASTEXITCODE -ne 0) {
        throw "Gradle 构建失败（退出码 $LASTEXITCODE）"
    }
} finally {
    Pop-Location
}

$variant = if ($BuildType -eq 'Release') { 'sharedReleaseShared' } else { 'sharedDebugShared' }
$binDir = Join-Path $OhosDir "kuiklyShared\build\bin\ohosArm64\$variant"
$so = Join-Path $binDir 'libshared.so'
$header = Join-Path $binDir 'libshared_api.h'

$soDir = Join-Path $OhosDir 'ohosApp\entry\libs\arm64-v8a'
$headerDir = Join-Path $OhosDir 'ohosApp\entry\src\main\cpp\thirdparty\biz_entry'
New-Item -ItemType Directory -Force $soDir, $headerDir | Out-Null

Copy-Item $so (Join-Path $soDir 'libshared.so') -Force
Copy-Item $header (Join-Path $headerDir 'libshared_api.h') -Force

Write-Host '产物已更新：'
Write-Host "  $soDir\libshared.so"
Write-Host "  $headerDir\libshared_api.h"
Write-Host '接下来用 DevEco Studio 打开 ohos/ohosApp，执行 ohpm install、签名并运行 entry。'
