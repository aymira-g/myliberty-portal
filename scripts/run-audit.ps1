<#
.SYNOPSIS
    MyLiberty Portal - Automated 5-Gate Regression, Security & Drift Audit
.DESCRIPTION
    Checks governance rules, documentation sync, Firestore security rules,
    Kotlin business-logic regression tests, and Spark $0 free-tier compliance.
#>
$ErrorActionPreference = 'Continue'
$root = Split-Path -Parent $PSScriptRoot
Set-Location $root

$passed = 0
$failed = 0

function Report-Gate($name, $ok, $detail) {
    if ($ok) {
        $script:passed++
        Write-Host "[PASS] $name" -ForegroundColor Green
        if ($detail) { Write-Host "       $detail" -ForegroundColor DarkGray }
    } else {
        $script:failed++
        Write-Host "[FAIL] $name" -ForegroundColor Red
        if ($detail) { Write-Host "       $detail" -ForegroundColor Yellow }
    }
}

Write-Host "=========================================================" -ForegroundColor Cyan
Write-Host "  MyLiberty Portal - Automated Health & Drift Audit" -ForegroundColor Cyan
Write-Host "=========================================================" -ForegroundColor Cyan
Write-Host ""

# Gate 1: Mandatory Documentation Sync Check
$requiredDocs = @(
    "AGENTS.md",
    "README.md",
    "docs\BLUEPRINT.md",
    "docs\ARCHITECTURE.md",
    "docs\UI_LAYOUT.md",
    "docs\AUDIT_GUIDE.md",
    "docs\CHANGELOG.md"
)
$missingDocs = $requiredDocs | Where-Object { -not (Test-Path (Join-Path $root $_)) -or ((Get-Item (Join-Path $root $_)).Length -lt 50) }
Report-Gate "Gate 1: Mandatory Documentation Files Present" ($missingDocs.Count -eq 0) $(if ($missingDocs.Count -eq 0) { "All $($requiredDocs.Count) baseline docs found." } else { "Missing or empty: $($missingDocs -join ', ')" })

# Gate 2: Governance Terminology & $0 Spark Plan Compliance
$kotlinFiles = Get-ChildItem -Path (Join-Path $root "app\src\main\kotlin") -Recurse -Filter "*.kt" -ErrorAction SilentlyContinue
$bannedTermHits = @()
foreach ($f in $kotlinFiles) {
    $hits = Select-String -Path $f.FullName -Pattern "satellite\s*branch|main\s*branch" -CaseSensitive:$false
    if ($hits) { $bannedTermHits += "$($f.Name): $($hits.LineNumber -join ',')" }
}
$gradleContent = Get-Content (Join-Path $root "app\build.gradle.kts") -Raw
$hasPaidStorageOrFunctions = ($gradleContent -match "firebase-storage|firebase-functions")
$gate2Ok = ($bannedTermHits.Count -eq 0) -and (-not $hasPaidStorageOrFunctions)
$gate2Detail = if ($gate2Ok) { "No main/satellite branch terms; zero paid Blaze-only Firebase SDKs in Gradle." } else { "Banned terms: $($bannedTermHits -join '; ') | Paid SDKs: $hasPaidStorageOrFunctions" }
Report-Gate "Gate 2: Equal-Branch Naming & `$0 Spark Plan Guard" $gate2Ok $gate2Detail

# Gate 3: Stale Template / Dead Code Drift Check
$stalePaths = @(
    "app\src\main\kotlin\com\myliberty\portal\Navigation.kt",
    "app\src\main\kotlin\com\myliberty\portal\data\DataRepository.kt",
    "app\src\main\kotlin\com\myliberty\portal\ui\main"
)
$foundStale = $stalePaths | Where-Object { Test-Path (Join-Path $root $_) }
Report-Gate "Gate 3: No Stale Template / Architectural Drift Files" ($foundStale.Count -eq 0) $(if ($foundStale.Count -eq 0) { "Codebase is clean." } else { "Found unused template files: $($foundStale -join ', ')" })

# Gate 4: Firestore Security Rules Dry-Run Compilation
Write-Host "Running Gate 4: Validating firestore.rules with Firebase CLI..." -ForegroundColor Cyan
$rulesOutput = npx -y firebase-tools@latest deploy --only firestore:rules --dry-run --non-interactive --project myliberty-portal-gtlo 2>&1
$rulesOk = ($LASTEXITCODE -eq 0)
Report-Gate "Gate 4: Firestore Security Rules Compile Cleanly" $rulesOk $(if ($rulesOk) { "firestore.rules passed Firebase CLI dry-run." } else { ($rulesOutput | Select-Object -Last 5) -join " " })

# Gate 5: Automated Kotlin Governance & Regression Unit Tests
Write-Host "Running Gate 5: Running Kotlin unit tests (testDebugUnitTest)..." -ForegroundColor Cyan
$jdkPath = "C:\Users\kifli\AppData\Local\Android\jdk-17\jdk-17.0.21.1+2"
if (Test-Path $jdkPath) {
    $env:JAVA_HOME = $jdkPath
    $env:PATH = "$env:JAVA_HOME\bin;$env:PATH"
}
$testOutput = .\gradlew.bat testDebugUnitTest --no-daemon 2>&1
$testOk = ($LASTEXITCODE -eq 0)
Report-Gate "Gate 5: Kotlin Governance & Regression Unit Tests" $testOk $(if ($testOk) { "All PortalGovernanceAuditTest checks passed." } else { ($testOutput | Select-Object -Last 8) -join " " })

Write-Host ""
Write-Host "=========================================================" -ForegroundColor Cyan
Write-Host "  AUDIT SUMMARY: $passed PASSED / $failed FAILED" -ForegroundColor $(if ($failed -eq 0) { "Green" } else { "Red" })
Write-Host "=========================================================" -ForegroundColor Cyan

if ($failed -gt 0) { exit 1 } else { exit 0 }
