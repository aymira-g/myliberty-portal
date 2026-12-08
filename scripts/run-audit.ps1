<#
.SYNOPSIS
    MyLiberty Portal - Automated 8-Gate Regression, Security, E2E & Drift Audit
.DESCRIPTION
    Checks governance rules, documentation sync, Firestore security rules,
    Kotlin business-logic regression tests, Spark $0 free-tier compliance,
    live local Firestore Rules allow/deny tests, and the 5-Flow End-to-End Sandbox Suite.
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

# Gate 1: Mandatory Documentation Present & Live Test-Count Sync Check
$requiredDocs = @(
    "AGENTS.md",
    "README.md",
    "docs\BLUEPRINT.md",
    "docs\ARCHITECTURE.md",
    "docs\UI_LAYOUT.md",
    "docs\AUDIT_GUIDE.md",
    "docs\PILOT_LAUNCH_CHECKLIST.md",
    "docs\E2E_TESTING_RUNDOWN.md",
    "docs\GOOGLE_FORM_BRIDGE.md",
    "docs\maker-checker-schema.json",
    "docs\CHANGELOG.md"
)
$missingDocs = $requiredDocs | Where-Object { -not (Test-Path (Join-Path $root $_)) -or ((Get-Item (Join-Path $root $_)).Length -lt 50) }
$kotlinTestCount = (Select-String -Path (Join-Path $root "app\src\test\kotlin\com\myliberty\portal\PortalGovernanceAuditTest.kt") -Pattern '^\s*@Test\b').Count
$rulesTestCount = (Select-String -Path (Join-Path $root "rules-tests\firestore.rules.test.mjs") -Pattern '^\s*test\(').Count
$readmeText = Get-Content (Join-Path $root "README.md") -Raw
$auditGuideText = Get-Content (Join-Path $root "docs\AUDIT_GUIDE.md") -Raw
$docSyncErrors = @()
if ($readmeText -notmatch "\b$kotlinTestCount\s+Kotlin unit tests\b") {
    $docSyncErrors += "README.md does not match live Kotlin unit test count ($kotlinTestCount)."
}
if ($readmeText -notmatch "\b$rulesTestCount\s+live Firestore rules emulator tests\b") {
    $docSyncErrors += "README.md does not match live Firestore rules test count ($rulesTestCount)."
}
if ($auditGuideText -notmatch "\*\*$kotlinTestCount\*\*") {
    $docSyncErrors += "docs/AUDIT_GUIDE.md does not match live Kotlin unit test count ($kotlinTestCount)."
}
if ($auditGuideText -notmatch "\*\*$rulesTestCount\s+real allow/deny tests\*\*") {
    $docSyncErrors += "docs/AUDIT_GUIDE.md does not match live Firestore rules test count ($rulesTestCount)."
}
$gate1Ok = ($missingDocs.Count -eq 0) -and ($docSyncErrors.Count -eq 0)
$gate1Detail = if ($gate1Ok) {
    "All $($requiredDocs.Count) baseline docs present; README.md & AUDIT_GUIDE.md synced ($kotlinTestCount Kotlin tests, $rulesTestCount Rules tests)."
} else {
    (@($missingDocs | ForEach-Object { "Missing: $_" }) + $docSyncErrors) -join " | "
}
Report-Gate "Gate 1: Baseline Docs Present & Test-Count Sync" $gate1Ok $gate1Detail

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

# Gate 4: Firestore Security Rules Dry-Run Compilation (0 errors & 0 warnings)
Write-Host "Running Gate 4: Validating firestore.rules with Firebase CLI..." -ForegroundColor Cyan
$rulesOutput = npx -y firebase-tools@latest deploy --only firestore:rules --dry-run --non-interactive --project myliberty-portal-gtlo 2>&1
$rulesHasWarnings = (($rulesOutput | Out-String) -match '\[W\]')
$rulesOk = ($LASTEXITCODE -eq 0) -and (-not $rulesHasWarnings)
Report-Gate "Gate 4: Firestore Security Rules Compile Cleanly (0 Warnings)" $rulesOk $(if ($rulesOk) { "firestore.rules passed Firebase CLI dry-run with 0 errors and 0 warnings." } elseif ($rulesHasWarnings) { "firestore.rules compiled with [W] warnings - keep rules warning-free." } else { ($rulesOutput | Select-Object -Last 5) -join " " })

# Gate 5: Automated Kotlin Governance & Regression Unit Tests
Write-Host "Running Gate 5: Running Kotlin unit tests (testDebugUnitTest)..." -ForegroundColor Cyan
$origJavaHome = $env:JAVA_HOME
$origPath = $env:PATH
$jdkPath = "C:\Users\kifli\AppData\Local\Android\jdk-17\jdk-17.0.21.1+2"
if (Test-Path $jdkPath) {
    $env:JAVA_HOME = $jdkPath
    $env:PATH = "$env:JAVA_HOME\bin;$env:PATH"
}
$testOutput = .\gradlew.bat testDebugUnitTest --no-daemon 2>&1
$testOk = ($LASTEXITCODE -eq 0)
# Restore original Java (Java 21) so Firebase Firestore Emulator uses Java 21+
$env:JAVA_HOME = $origJavaHome
$env:PATH = $origPath
Report-Gate "Gate 5: Kotlin Governance & Regression Unit Tests ($kotlinTestCount Cases)" $testOk $(if ($testOk) { "All $kotlinTestCount PortalGovernanceAuditTest checks passed." } else { ($testOutput | Select-Object -Last 8) -join " " })

# Gate 6: Firestore Write-Contract, Error Reporting & Release Safety Alignment
$syncFile = Get-Content (Join-Path $root "app\src\main\kotlin\com\myliberty\portal\data\FirebasePortalSync.kt") -Raw
$vmFile = Get-Content (Join-Path $root "app\src\main\kotlin\com\myliberty\portal\ui\PortalViewModel.kt") -Raw
$loginFile = Get-Content (Join-Path $root "app\src\main\kotlin\com\myliberty\portal\ui\screens\LoginScreen.kt") -Raw
$contractErrors = @()
if ($syncFile -match '"timezone"\s+to' -or ($syncFile -notmatch '"displayName"\s+to\s+branch\.displayName')) {
    $contractErrors += "Branch cloud setup payload does not match isValidBranch() in firestore.rules."
}
if ($syncFile -notmatch 'fun\s+updateStudentAttendanceStatus' -or $syncFile -notmatch 'docRef\.update\(updates\)|\.update\(updates\)') {
    $contractErrors += "Missing immutable-safe attendance status .update() method in FirebasePortalSync.kt."
}
if ($vmFile -notmatch 'Cloud save failed') {
    $contractErrors += "PortalViewModel.kt must surface explicit cloud save failure messages (no silent failures)."
}
if ($loginFile -notmatch 'if\s*\(BuildConfig\.DEBUG\)') {
    $contractErrors += "LoginScreen.kt must guard Quick Pilot Preview behind BuildConfig.DEBUG."
}
$rawClockHits = @()
foreach ($f in $kotlinFiles) {
    if ($f.Name -eq "WitaClock.kt") { continue }
    $hits = Select-String -Path $f.FullName -Pattern "LocalDate\.now\(|LocalTime\.now\("
    if ($hits) { $rawClockHits += "$($f.Name):$($hits.LineNumber -join ',')" }
}
if ($rawClockHits.Count -gt 0) {
    $contractErrors += "Found unguarded device-timezone calls (use WitaClock instead): $($rawClockHits -join '; ')"
}
$trackedSecrets = git ls-files | Select-String "\.(jks|keystore)$|keystore\.properties$"
if ($trackedSecrets) {
    $contractErrors += "Private signing keystore or keystore.properties must NEVER be tracked in git!"
}
$gate6Ok = ($contractErrors.Count -eq 0)
Report-Gate "Gate 6: Firestore Write-Contract, WITA Clock & Release Safety" $gate6Ok $(if ($gate6Ok) { "Branch schema, immutable-safe updates, error banners, WitaClock, and DEBUG-only demo guard verified." } else { $contractErrors -join " | " })

# Gate 7: Real Local Firestore Rules Emulator Tests (Allow / Deny Execution)
Write-Host "Running Gate 7: Executing real Firestore Rules Emulator allow/deny tests..." -ForegroundColor Cyan
$rulesTestDir = Join-Path $root "rules-tests"
if (-not (Test-Path (Join-Path $rulesTestDir "node_modules"))) {
    Push-Location $rulesTestDir
    npm install --no-audit --no-fund 2>&1 | Out-Null
    Pop-Location
}
$emuOutput = npx -y firebase-tools@latest emulators:exec --only firestore --project myliberty-portal-gtlo "node --test rules-tests/firestore.rules.test.mjs" 2>&1
$emuOk = ($LASTEXITCODE -eq 0)
Report-Gate "Gate 7: Real Firestore Rules Emulator Tests ($rulesTestCount Allow/Deny Cases)" $emuOk $(if ($emuOk) { "All $rulesTestCount live Firestore Security Rules emulator assertions passed." } else { ($emuOutput | Select-Object -Last 10) -join " " })

# Gate 8: Automated 5-Flow End-to-End Sandbox Suite (Real Local Auth + Firestore Emulators)
Write-Host "Running Gate 8: Executing automated 5-Flow End-to-End Sandbox Suite (Auth + Firestore)..." -ForegroundColor Cyan
$e2eOutput = npx -y firebase-tools@latest emulators:exec --only auth,firestore --project myliberty-portal-gtlo "node --test rules-tests/e2e.sandbox.test.mjs" 2>&1
$e2eOk = ($LASTEXITCODE -eq 0)
Report-Gate "Gate 8: Automated 5-Flow End-to-End Sandbox Suite (Auth + Firestore)" $e2eOk $(if ($e2eOk) { "All 5 full-stack role flows (Owner, Front Office, Instructor+Parent, Op Admin, Student) passed cleanly." } else { ($e2eOutput | Select-Object -Last 12) -join " " })

Write-Host ""
Write-Host "=========================================================" -ForegroundColor Cyan
Write-Host "  AUDIT SUMMARY: $passed PASSED / $failed FAILED" -ForegroundColor $(if ($failed -eq 0) { "Green" } else { "Red" })
Write-Host "=========================================================" -ForegroundColor Cyan

if ($failed -gt 0) { exit 1 } else { exit 0 }
