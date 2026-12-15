$ErrorActionPreference = 'Stop'
$project = Split-Path $PSScriptRoot
# CE4 permits the named JDBC, reporting and monitor concepts in these modules.
# Elsewhere the project retains its original Java teaching style.
$pattern = '->|::|\.\s*(stream|parallelStream|codePoints)\s*\(|java\.util\.(function|stream|concurrent)|java\.sql|javax\.sql|@FunctionalInterface|\bOptional(?:Int|Long|Double)?\b|\bvar\s+\w+'
$findings = @()
foreach ($file in (Get-ChildItem (Join-Path $project 'src'), (Join-Path $project 'tests') -Recurse -Filter '*.java')) {
    $allowed = @('BillingSummary.java', 'JdbcBillRepository.java', 'JdbcCatalog.java')
    if ($file.Name -in $allowed) { continue } # Stream reporting and JDBC are in the CE4 syllabus.
    $filePattern = $pattern
    # CE4 also introduces stream reports, comparator references and Runnable lambdas.
    if ($file.Name -eq 'SalesReport.java') { $filePattern = 'java\.sql|javax\.sql|parallelStream|java\.util\.concurrent|\bvar\s+\w+' }
    if ($file.Name -eq 'Discount.java') { $filePattern = $pattern.Replace('->|', '').Replace('@FunctionalInterface|', '') }
    if ($file.Name -eq 'ProducerConsumerDemo.java') { $filePattern = $pattern.Replace('->|', '') }
    if ($file.Name -eq 'ProductCsvService.java') { $filePattern = $pattern.Replace('::|', '') }
    if ($file.Name -notin @('SessionMonitor.java', 'BoundedMessageQueue.java')) { $filePattern += '|\b(wait|notify|notifyAll)\s*\(' }
    $findings += @(Select-String -LiteralPath $file.FullName -Pattern $filePattern -CaseSensitive)
}
if ($findings.Count -gt 0) {
    $findings | ForEach-Object { Write-Output "$($_.Path):$($_.LineNumber): $($_.Line.Trim())" }
    throw 'Found a construct outside the agreed lecture 1-31 source policy.'
}
Write-Output 'PASS: source policy; CE4 report streams, monitor signaling and JDBC allowed, earlier modules retain lecture 1-31 style.'
