# Makes a test build for friends: one zip with the runnable jar (RuneLite + Partybase) and Start Partybase.bat.
#
#   .\tools\make-test-build.ps1                 # build the version in build.gradle
#   .\tools\make-test-build.ps1 -Version 0.1.1  # set the version first, then build
#   .\tools\make-test-build.ps1 -OutDir D:\Builds
#
# Runs the tests first (gradlew build) and stops if they fail. The zip goes to your Desktop unless -OutDir is set.
param(
	[string]$Version,
	[string]$OutDir = (Join-Path $HOME "Desktop")
)
$ErrorActionPreference = "Stop"
$repo = Split-Path $PSScriptRoot -Parent
Push-Location $repo
try
{

	# Java 11 from Eclipse Temurin, the version Gradle and RuneLite build with
	$jdk = Get-ChildItem "C:\Program Files\Eclipse Adoptium" -Filter "jdk-11*" -ErrorAction SilentlyContinue |
		Sort-Object Name -Descending | Select-Object -First 1
	if (-not $jdk)
	{
		Write-Host "Java 11 isn't installed. Install it with:" -ForegroundColor Yellow
		Write-Host "    winget install EclipseAdoptium.Temurin.11.JDK"
		exit 1
	}
	$env:JAVA_HOME = $jdk.FullName
	Write-Host "Java: $($jdk.FullName)"

	# the version: set it in build.gradle when given, else read it from there
	$gradle = Join-Path $repo "build.gradle"
	if ($Version)
	{
		if ($Version -notmatch '^\d+\.\d+\.\d+$')
		{
			Write-Host "Version must look like 0.1.1" -ForegroundColor Red
			exit 1
		}
		$text = Get-Content $gradle -Raw
		$text = $text -replace "(?m)^version = '[^']*'", "version = '$Version'"
		[System.IO.File]::WriteAllText($gradle, $text)
		Write-Host "Set version to $Version in build.gradle"
	}
	$match = Select-String -Path $gradle -Pattern "^version = '([^']+)'"
	if (-not $match)
	{
		Write-Host "Can't find the version line in build.gradle" -ForegroundColor Red
		exit 1
	}
	$v = $match.Matches[0].Groups[1].Value

	Write-Host "Building Partybase $v (tests, then the jar)..."
	& .\gradlew.bat build shadowJar --console=plain
	if ($LASTEXITCODE -ne 0)
	{
		Write-Host "The build failed; no zip made." -ForegroundColor Red
		exit $LASTEXITCODE
	}

	$jar = Join-Path $repo "build\libs\partybase-$v-all.jar"
	if (-not (Test-Path $jar))
	{
		Write-Host "Can't find $jar" -ForegroundColor Red
		exit 1
	}

	# a folder with the jar and the launcher, zipped
	New-Item -ItemType Directory -Force $OutDir | Out-Null
	$folder = Join-Path $OutDir "partybase-$v"
	New-Item -ItemType Directory -Force $folder | Out-Null
	Get-ChildItem $folder -Filter "partybase-*-all.jar" | Remove-Item
	Get-ChildItem $folder -Filter "*.ps1" | Remove-Item
	Copy-Item $jar, (Join-Path $repo "tools\Start Partybase.bat") $folder
	$zip = Join-Path $OutDir "partybase-$v.zip"
	Compress-Archive -Path (Join-Path $folder "*") -DestinationPath $zip -Force

	$mb = [math]::Round((Get-Item $zip).Length / 1MB)
	Write-Host ""
	Write-Host "Done: $zip ($mb MB)" -ForegroundColor Green
	Write-Host "Share it with Google Drive or OneDrive, or a GitHub release. Friends unzip it and double-click Start Partybase.bat."
}
finally
{
	Pop-Location
}
