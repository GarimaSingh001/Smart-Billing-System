$ErrorActionPreference = 'Stop'
$project = Split-Path $PSScriptRoot
$classes = Join-Path $project 'out/billing'
if (!(Test-Path -LiteralPath (Join-Path $classes 'Main.class'))) { throw 'Run tests/run-billing.ps1 first.' }
$jar = Join-Path $project 'lib/mysql-connector-j-9.7.0.jar'
if (!(Test-Path -LiteralPath $jar)) { throw 'Run run-console.ps1 once to install Connector/J.' }
$testUrl = $env:SUPERMART_MYSQL_TEST_URL
if ($testUrl -notmatch '^jdbc:mysql://(?:127\.0\.0\.1|localhost):[0-9]+/supermart_test_[a-z0-9]+(?:\?|$)') {
    throw 'Set SUPERMART_MYSQL_TEST_URL to a seeded local supermart_test_* schema with test credentials.'
}
$launch = @("-Dsupermart.jdbcUrl=$testUrl", '-cp', "$classes;$jar", 'Main')
$temporaryRoot = [System.IO.Path]::GetTempPath()
$runDirectory = Join-Path $temporaryRoot ('supermart-menu-' + [Guid]::NewGuid().ToString('N'))
New-Item -ItemType Directory -Path $runDirectory -Force | Out-Null
Push-Location $runDirectory
try {
    $cashier = @('1','cashier','cash123','1','1','P005','2','4','','2','10','1','200','4','2')
    $sale = (($cashier -join "`n") | & java @launch 2>&1) -join "`n"
    if ($LASTEXITCODE -ne 0 -or $sale.Contains('[ERROR]') -or !$sale.Contains('124.74') -or !$sale.Contains('75.26')) {
        throw "Cashier sale failed:`n$sale"
    }
    if (!$sale.Contains('Storage: JDBC (MySQL)') -or (Test-Path -LiteralPath 'data')) {
        throw 'Expected MySQL checkout without local catalog or invoice files.'
    }
    Write-Output 'PASS: cashier login, percentage discount, change, invoice save and persisted stock.'

    $history = @('1','cashier','cash123','3','SM-0001','2','1','P005','5','6','sm-0001, SM-0001','4','2')
    $restart = (($history -join "`n") | & java @launch 2>&1) -join "`n"
    if ($LASTEXITCODE -ne 0 -or $restart.Contains('[ERROR]') -or !$restart.Contains('SM-0001') -or !$restart.Contains('124.74')) {
        throw "Restart invoice lookup failed:`n$restart"
    }
    if ($restart -notmatch '(?m)P005[^\r\n]*\b58\b') {
        throw "Expected MySQL product stock to reload at 58:`n$restart"
    }
    if (!$restart.Contains('MY SALES SUMMARY') -or !$restart.Contains('Bills: 1')) { throw 'Summary menu failed.' }
    if (!(Test-Path -LiteralPath (Join-Path $runDirectory 'exports/SM-0001.txt'))) { throw 'Export menu failed.' }
    Write-Output 'PASS: CE4 summary and saved invoice export through cashier menu.'
    Write-Output 'PASS: a new application process reloads and prints the saved invoice.'

    $admin = @('1','admin','admin123','1','1','P999','Test Milk','2','10','3','2',
        '4','P999','12.50','2','6','2','2','1','P999','3','3','P999','5','4',
        '1','5','P999','y','6','3','5','2')
    $management = (($admin -join "`n") | & java @launch 2>&1) -join "`n"
    if ($LASTEXITCODE -ne 0 -or $management.Contains('[ERROR]') -or !$management.Contains('P999') -or !$management.Contains('124.74')) {
        throw "Admin flow failed:`n$management"
    }
    $adminRestart = @('1','admin','admin123','1','2','1','6','5','2')
    $catalog = (($adminRestart -join "`n") | & java @launch 2>&1) -join "`n"
    if ($LASTEXITCODE -ne 0 -or $catalog.Contains('[ERROR]') -or !$catalog.Contains('P005') -or
            $catalog.Contains('P999') -or (Test-Path -LiteralPath 'data')) {
        throw "Expected persisted product deletion and no local data folder:`n$catalog"
    }
    Write-Output 'PASS: admin add/update, low-stock report, receipt, availability, delete and sales report.'
} finally {
    Pop-Location
    $resolved = [System.IO.Path]::GetFullPath($runDirectory)
    $parent = [System.IO.Path]::GetFullPath($temporaryRoot).TrimEnd('\') + '\'
    if (!$resolved.StartsWith($parent, [System.StringComparison]::OrdinalIgnoreCase) -or
            !(Split-Path $resolved -Leaf).StartsWith('supermart-menu-')) { throw 'Unexpected cleanup path.' }
    Remove-Item -LiteralPath $resolved -Recurse -Force
}
