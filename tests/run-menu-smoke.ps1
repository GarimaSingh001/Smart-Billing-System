param([switch]$Jdbc)

$ErrorActionPreference = 'Stop'
$project = Split-Path $PSScriptRoot
$classes = Join-Path $project 'out/billing'
if (!(Test-Path -LiteralPath (Join-Path $classes 'Main.class'))) { throw 'Run tests/run-billing.ps1 first.' }
$launch = @('-cp', $classes, 'Main')
if ($Jdbc) {
    $jar = Join-Path $project 'lib/mysql-connector-j-9.7.0.jar'
    if (!(Test-Path -LiteralPath $jar)) { throw 'Run run-console.ps1 once to install Connector/J.' }
    $testUrl = $env:SUPERMART_MYSQL_TEST_URL
    if ($testUrl -notmatch '^jdbc:mysql://(?:127\.0\.0\.1|localhost):[0-9]+/supermart_test_[a-z0-9]+(?:\?|$)') {
        throw 'Set SUPERMART_MYSQL_TEST_URL to an empty local supermart_test_* schema and supply test credentials through the normal environment variables.'
    }
    $launch = @("-Dsupermart.jdbcUrl=$testUrl", '-cp', "$classes;$jar", 'Main')
}
$temporaryRoot = [System.IO.Path]::GetTempPath()
$runDirectory = Join-Path $temporaryRoot ('supermart-menu-' + [Guid]::NewGuid().ToString('N'))
New-Item -ItemType Directory -Path (Join-Path $runDirectory 'data') -Force | Out-Null
Copy-Item -Path (Join-Path $project 'data/*.csv') -Destination (Join-Path $runDirectory 'data')
# Only the isolated fixtures are changed; existing project CSV data is never touched.
$billFile = Join-Path $runDirectory 'data/bills.csv'
if (Test-Path -LiteralPath $billFile) { Remove-Item -LiteralPath $billFile }
Push-Location $runDirectory
try {
    $cashier = @('1','cashier','cash123','1','1','P005','2','4','','2','10','1','200','4','2')
    $sale = (($cashier -join "`n") | & java @launch 2>&1) -join "`n"
    if ($LASTEXITCODE -ne 0 -or $sale.Contains('[ERROR]') -or !$sale.Contains('124.74') -or !$sale.Contains('75.26')) {
        throw "Cashier sale failed:`n$sale"
    }
    $productsFile = Join-Path $runDirectory 'data/products.csv'
    $milk = Get-Content -LiteralPath $productsFile | Where-Object { $_.StartsWith('P005,') }
    if (($milk -split ',')[4] -ne '58') { throw 'Cashier stock was not persisted.' }
    if ($Jdbc) {
        if (!$sale.Contains('Invoice storage: JDBC (MySQL)') -or
                (Get-Item -LiteralPath $billFile).Length -ne 0) {
            throw 'Expected a JDBC sale with no new invoice in CSV.'
        }
    } else {
        $bills = @(Get-Content -LiteralPath $billFile | Where-Object { $_ -and !$_.StartsWith('#') })
        if ($bills.Count -ne 1 -or ($bills[0] -split ',')[8] -ne '124.74') { throw 'Expected one saved invoice for 124.74.' }
    }
    Write-Output 'PASS: cashier login, percentage discount, change, invoice save and persisted stock.'

    $history = @('1','cashier','cash123','3','SM-0001','5','6','sm-0001, SM-0001','4','2')
    $restart = (($history -join "`n") | & java @launch 2>&1) -join "`n"
    if ($LASTEXITCODE -ne 0 -or $restart.Contains('[ERROR]') -or !$restart.Contains('SM-0001') -or !$restart.Contains('124.74')) {
        throw "Restart invoice lookup failed:`n$restart"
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
    if (Get-Content -LiteralPath $productsFile | Where-Object { $_.StartsWith('P999,') }) { throw 'Product deletion was not persisted.' }
    Write-Output 'PASS: admin add/update, low-stock report, receipt, availability, delete and sales report.'
} finally {
    Pop-Location
    $resolved = [System.IO.Path]::GetFullPath($runDirectory)
    $parent = [System.IO.Path]::GetFullPath($temporaryRoot).TrimEnd('\') + '\'
    if (!$resolved.StartsWith($parent, [System.StringComparison]::OrdinalIgnoreCase) -or
            !(Split-Path $resolved -Leaf).StartsWith('supermart-menu-')) { throw 'Unexpected cleanup path.' }
    Remove-Item -LiteralPath $resolved -Recurse -Force
}
