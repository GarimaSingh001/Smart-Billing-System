$ErrorActionPreference = 'Stop'
Push-Location $PSScriptRoot
try {
    $jdk = 'C:\Program Files\Java\jdk-26\bin'
    if (Test-Path -LiteralPath "$jdk\javac.exe") {
        $compiler = "$jdk\javac.exe"
        $runtime = "$jdk\java.exe"
    } else {
        $compiler = (Get-Command javac -ErrorAction Stop).Source
        $runtime = (Get-Command java -ErrorAction Stop).Source
    }
    $sources = (Get-ChildItem src -Recurse -Filter '*.java').FullName
    & $compiler --release 21 -d out/console $sources
    if ($LASTEXITCODE -ne 0) { throw 'Compilation failed.' }
    & $runtime -cp out/console Main
    if ($LASTEXITCODE -ne 0) { throw 'Application exited with an error.' }
} finally {
    Pop-Location
}
