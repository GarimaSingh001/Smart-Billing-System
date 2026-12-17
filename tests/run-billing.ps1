$ErrorActionPreference = 'Stop'
Push-Location (Split-Path $PSScriptRoot)
try {
    & (Join-Path $PSScriptRoot 'check-syllabus.ps1')
    $sources = Get-ChildItem src -Recurse -Filter '*.java' |
        ForEach-Object { $_.FullName }
    $tests = Get-ChildItem tests -Filter '*.java' | ForEach-Object { $_.FullName }
    $jdkCandidates = @('C:\Program Files\Java\jdk-26.0.1\bin', 'C:\Program Files\Java\jdk-26\bin', 'C:\Program Files\Java\jdk-22\bin')
    $jdkBin = $jdkCandidates | Where-Object { Test-Path -LiteralPath (Join-Path $_ 'javac.exe') } | Select-Object -First 1
    if ($jdkBin) { $compiler = Join-Path $jdkBin 'javac.exe'; $runtime = Join-Path $jdkBin 'java.exe' }
    else { $compiler = (Get-Command javac -ErrorAction Stop).Source; $runtime = (Get-Command java -ErrorAction Stop).Source }
    & $compiler --release 21 -d out/billing $sources $tests
    if ($LASTEXITCODE -ne 0) { throw 'Compilation failed' }
<<<<<<< HEAD
    foreach ($test in @('Ce4BillingTest', 'InventoryServiceTest', 'BillingTest', 'CartItemTest', 'RepositoryTest', 'PaymentTest', 'InsufficientStockExceptionTest', 'test.RunAllTests', 'test.ProductPart1Test', 'test.InventoryPart2Test', 'test.ProductPart3Test', 'ProductCsvServiceTest', 'BoundedMessageQueueTest', 'InventoryMovementTest')) {
=======
    foreach ($test in @('Ce4BillingTest', 'InventoryServiceTest', 'BillingTest', 'CartItemTest', 'MemberDServicesTest', 'DiscountTest', 'PaymentTest', 'InsufficientStockExceptionTest', 'test.RunAllTests', 'test.ProductPart1Test', 'test.InventoryPart2Test', 'test.ProductPart3Test', 'ProductCsvServiceTest', 'BoundedMessageQueueTest', 'InventoryMovementTest')) {
>>>>>>> 137b142 (Remove unused XML data repositories)
        & $runtime -cp out/billing $test
        if ($LASTEXITCODE -ne 0) { throw "Failed: $test" }
    }
} finally {
    Pop-Location
}
