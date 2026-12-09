param([switch]$Csv)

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
    if ($Csv) {
        & $runtime -cp out/console Main
    } else {
        $jar = Join-Path $PSScriptRoot 'lib/h2-2.4.240.jar'
        $sha256 = '29B70E427CC1C40CDC376283ADBB0CC62853073797BB5FE5761F81FE73D57CE0'
        if (!(Test-Path -LiteralPath $jar)) {
            New-Item -ItemType Directory -Path (Split-Path $jar) -Force | Out-Null
            $download = "$jar.download"
            try {
                Invoke-WebRequest 'https://repo.maven.apache.org/maven2/com/h2database/h2/2.4.240/h2-2.4.240.jar' -OutFile $download -TimeoutSec 30
                if ((Get-FileHash -LiteralPath $download).Hash -ne $sha256) { throw 'H2 download checksum mismatch.' }
                Move-Item -LiteralPath $download -Destination $jar
            } finally {
                if (Test-Path -LiteralPath $download) { Remove-Item -LiteralPath $download }
            }
        }
        if ((Get-FileHash -LiteralPath $jar).Hash -ne $sha256) { throw 'H2 driver checksum mismatch.' }
        & $runtime '-Dsupermart.jdbcUrl=jdbc:h2:file:./data/supermart' -cp "out/console;$jar" Main
    }
    if ($LASTEXITCODE -ne 0) { throw 'Application exited with an error.' }
} finally {
    Pop-Location
}
