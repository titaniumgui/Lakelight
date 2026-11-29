# Builds a signed release APK. The password is typed here and never written to a file.
param(
    [string]$Keystore = "$env:USERPROFILE\lakelight-release.jks",
    [string]$Alias = "lakelight"
)
$ErrorActionPreference = 'Stop'
$root = Split-Path $PSScriptRoot -Parent

if (-not (Test-Path $Keystore)) { throw "No keystore at $Keystore. See 'Build from source' in README.md." }
if (-not $env:JAVA_HOME) { $env:JAVA_HOME = "$env:ProgramFiles\Android\Android Studio\jbr" }

$secure = Read-Host -AsSecureString "Keystore password"
$pointer = [Runtime.InteropServices.Marshal]::SecureStringToBSTR($secure)
try {
    $env:LAKELIGHT_KEYSTORE = $Keystore
    $env:LAKELIGHT_KEY_ALIAS = $Alias
    $env:LAKELIGHT_KEY_PASSWORD = [Runtime.InteropServices.Marshal]::PtrToStringBSTR($pointer)
    Push-Location $root
    # No background Gradle process, so none is left holding the password.
    & .\gradlew.bat :app:testDebugUnitTest :app:assembleRelease --no-daemon
    if ($LASTEXITCODE -ne 0) { throw "The build failed." }
}
finally {
    Remove-Item Env:LAKELIGHT_KEY_PASSWORD, Env:LAKELIGHT_KEYSTORE, Env:LAKELIGHT_KEY_ALIAS -ErrorAction SilentlyContinue
    [Runtime.InteropServices.Marshal]::ZeroFreeBSTR($pointer)
    Pop-Location -ErrorAction SilentlyContinue
}

$apk = Join-Path $root "app\build\outputs\apk\release\app-release.apk"
$version = (Select-String -Path (Join-Path $root "app\build.gradle.kts") -Pattern 'versionName = "(.+)"').Matches[0].Groups[1].Value
New-Item -ItemType Directory -Force (Join-Path $root "release") | Out-Null
$target = Join-Path $root "release\Lakelight-$version.apk"
Copy-Item $apk $target -Force
Write-Host "Signed APK: $target"
Write-Host "SHA-256: $((Get-FileHash $target -Algorithm SHA256).Hash.ToLower())"
