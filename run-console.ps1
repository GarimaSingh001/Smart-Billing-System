param([switch]$CheckDatabase, [switch]$DemoProducerConsumer, [switch]$DemoFileStreams)

$ErrorActionPreference = 'Stop'
Push-Location $PSScriptRoot
try {
    $jdkCandidates = @('C:\Program Files\Java\jdk-26.0.1\bin', 'C:\Program Files\Java\jdk-26\bin', 'C:\Program Files\Java\jdk-22\bin')
    $jdkBin = $jdkCandidates | Where-Object { Test-Path -LiteralPath (Join-Path $_ 'javac.exe') } | Select-Object -First 1
    if ($jdkBin) { $compiler = Join-Path $jdkBin 'javac.exe'; $runtime = Join-Path $jdkBin 'java.exe' }
    else { $compiler = (Get-Command javac -ErrorAction Stop).Source; $runtime = (Get-Command java -ErrorAction Stop).Source }
    $sources = (Get-ChildItem src -Recurse -Filter '*.java').FullName
    & $compiler --release 21 -d out/console $sources
    if ($LASTEXITCODE -ne 0) { throw 'Compilation failed.' }
    if ($DemoProducerConsumer) {
        & $runtime -cp 'out/console' Main --demo-producer-consumer
        if ($LASTEXITCODE -ne 0) { throw 'Producer-consumer demo exited with an error.' }
        return
    }
    if ($DemoFileStreams) {
        & $runtime -cp 'out/console' Main --demo-file-streams
        if ($LASTEXITCODE -ne 0) { throw 'File streams demo exited with an error.' }
        return
    }
    $jar = Join-Path $PSScriptRoot 'lib/mysql-connector-j-9.7.0.jar'
    $sha256 = '0353648EAA1C91E0F4020C959ABF756BC866FFD583DF22AE6B6F6E0CBD43EB44'
    if (!(Test-Path -LiteralPath $jar)) {
        New-Item -ItemType Directory -Path (Split-Path $jar) -Force | Out-Null
        $download = "$jar.download"
        try {
            Invoke-WebRequest 'https://repo.maven.apache.org/maven2/com/mysql/mysql-connector-j/9.7.0/mysql-connector-j-9.7.0.jar' -OutFile $download -TimeoutSec 30
            if ((Get-FileHash -LiteralPath $download).Hash -ne $sha256) { throw 'Connector/J download checksum mismatch.' }
            Move-Item -LiteralPath $download -Destination $jar
        } finally {
            if (Test-Path -LiteralPath $download) { Remove-Item -LiteralPath $download }
        }
    }
    if ((Get-FileHash -LiteralPath $jar).Hash -ne $sha256) { throw 'Connector/J driver checksum mismatch.' }
    $previousUser = $env:SUPERMART_MYSQL_USER
    $previousPassword = $env:SUPERMART_MYSQL_PASSWORD
    try {
        if (!$env:SUPERMART_MYSQL_USER -or !$env:SUPERMART_MYSQL_PASSWORD) {
            $credentialPath = Join-Path $PSScriptRoot 'data/mysql-credential.xml'
            if (!(Test-Path -LiteralPath $credentialPath)) {
                throw 'MySQL credentials are missing. Run .\setup-mysql.ps1 first.'
            }
            $credential = Import-Clixml -LiteralPath $credentialPath
            $env:SUPERMART_MYSQL_USER = $credential.UserName
            $env:SUPERMART_MYSQL_PASSWORD = $credential.GetNetworkCredential().Password
        }
        $url = $env:SUPERMART_MYSQL_URL
        if (!$url) { $url = 'jdbc:mysql://127.0.0.1:3306/supermart?sslMode=REQUIRED' }
        $appArgs = @()
        if ($CheckDatabase) { $appArgs = @('--check-database') }
        & $runtime "-Dsupermart.jdbcUrl=$url" -cp "out/console;$jar" Main @appArgs
    } finally {
        $env:SUPERMART_MYSQL_USER = $previousUser
        $env:SUPERMART_MYSQL_PASSWORD = $previousPassword
    }
    if ($LASTEXITCODE -ne 0) { throw 'Application exited with an error.' }
} finally {
    Pop-Location
}
