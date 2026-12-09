param([string]$AdminUser = 'root')
$ErrorActionPreference = 'Stop'
$mysql = 'C:\Program Files\MySQL\MySQL Server 8.0\bin\mysql.exe'
if (!(Test-Path -LiteralPath $mysql)) { $mysql = (Get-Command mysql).Source }

$credentialPath = Join-Path $PSScriptRoot 'data/mysql-credential.xml'
$schema = Get-Content -Raw -LiteralPath (Join-Path $PSScriptRoot 'database/mysql-schema.sql')
if (Test-Path -LiteralPath $credentialPath) {
    $app = Import-Clixml -LiteralPath $credentialPath
} else {
    $password = [Guid]::NewGuid().ToString('N') + [Guid]::NewGuid().ToString('N') + '!aA1'
    $app = [pscredential]::new('supermart_app', (ConvertTo-SecureString $password -AsPlainText -Force))
}
$password = $app.GetNetworkCredential().Password
if ($app.UserName -ne 'supermart_app' -or $password -cnotmatch '^[0-9a-f]{64}!aA1$') {
    throw 'The local SuperMart credential file does not match the setup format.'
}
$app | Export-Clixml -LiteralPath $credentialPath
$admin = [pscredential]::new($AdminUser, (Read-Host "Enter the local MySQL password for $AdminUser" -AsSecureString))
$previousPassword = $env:MYSQL_PWD
$connection = @('--protocol=TCP', '--host=127.0.0.1', '--port=3306', '--ssl-mode=REQUIRED', '--connect-timeout=5', '--batch')
try {
    $env:MYSQL_PWD = $admin.GetNetworkCredential().Password
    $sql = $schema + @"

CREATE USER IF NOT EXISTS 'supermart_app'@'127.0.0.1' IDENTIFIED BY '$password' REQUIRE SSL;
GRANT SELECT, INSERT, DELETE ON supermart.invoices TO 'supermart_app'@'127.0.0.1';
GRANT SELECT, INSERT ON supermart.invoice_migration TO 'supermart_app'@'127.0.0.1';
"@
    $setupOutput = $sql | & $mysql @connection "--user=$AdminUser" 2>&1
    if ($LASTEXITCODE -ne 0) {
        $safeOutput = ($setupOutput -join [Environment]::NewLine).Replace($password, '[redacted]')
        throw "MySQL setup failed: $safeOutput"
    }
    $env:MYSQL_PWD = $password
    & $mysql @connection '--user=supermart_app' --database=supermart --execute='SELECT COUNT(*) AS invoices FROM invoices; SELECT COUNT(*) AS migration_markers FROM invoice_migration;'
    if ($LASTEXITCODE -ne 0) { throw 'Could not verify the supermart_app account and tables.' }
    Write-Host 'MySQL schema and account are ready. Start SuperMart with run-console.ps1.'
} finally {
    $env:MYSQL_PWD = $previousPassword
}
