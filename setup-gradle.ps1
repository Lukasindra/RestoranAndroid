$ErrorActionPreference = 'Stop'
$root = $PSScriptRoot
if (Test-Path (Join-Path $root 'gradle/wrapper/gradle-wrapper.jar')) { Write-Host 'Gradle Wrapper sudah ada.'; exit 0 }
$temp = Join-Path ([System.IO.Path]::GetTempPath()) ('restoran-gradle-' + [Guid]::NewGuid())
New-Item -ItemType Directory -Path $temp | Out-Null
try {
    $url = 'https://services.gradle.org/distributions/gradle-8.7-bin.zip'
    $zip = Join-Path $temp 'gradle.zip'
    Write-Host 'Mengunduh Gradle resmi 8.7...'
    Invoke-WebRequest -UseBasicParsing -Uri $url -OutFile $zip
    $sha = (Invoke-WebRequest -UseBasicParsing -Uri ($url + '.sha256')).Content
    if ((Get-FileHash -Algorithm SHA256 $zip).Hash.ToLower() -ne $sha.ToString().Trim().ToLower()) { throw 'Checksum Gradle tidak cocok.' }
    Expand-Archive -Path $zip -DestinationPath $temp
    $project = Join-Path $temp 'wrapper-project'
    New-Item -ItemType Directory -Path $project | Out-Null
    Set-Content -Path (Join-Path $project 'settings.gradle') -Value "rootProject.name = 'wrapper-bootstrap'" -Encoding ASCII
    & (Join-Path $temp 'gradle-8.7/bin/gradle.bat') -p $project wrapper --gradle-version 8.7 --distribution-type bin
    if ($LASTEXITCODE -ne 0) { throw 'Pembuatan wrapper gagal.' }
    Copy-Item (Join-Path $project 'gradlew') $root -Force
    Copy-Item (Join-Path $project 'gradlew.bat') $root -Force
    Copy-Item (Join-Path $project 'gradle/wrapper/*') (Join-Path $root 'gradle/wrapper') -Force
    Add-Content -Path (Join-Path $root 'gradle/wrapper/gradle-wrapper.properties') -Value ('distributionSha256Sum=' + $sha.ToString().Trim())
    Write-Host 'Selesai. Buka folder RestoranAndroid melalui Android Studio.'
} finally { Remove-Item -Recurse -Force $temp -ErrorAction SilentlyContinue }
