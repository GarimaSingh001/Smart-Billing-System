param([string]$AdminUser = 'root', [string]$CatalogSeed)
$ErrorActionPreference = 'Stop'
$mysql = 'C:\Program Files\MySQL\MySQL Server 8.0\bin\mysql.exe'
if (!(Test-Path -LiteralPath $mysql)) { $mysql = (Get-Command mysql).Source }

$credentialPath = Join-Path $PSScriptRoot 'data/mysql-credential.xml'
if (!$CatalogSeed) { $CatalogSeed = Join-Path $PSScriptRoot 'database/mysql-demo-data.sql' }
$seed = Get-Content -Raw -LiteralPath $CatalogSeed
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
New-Item -ItemType Directory -Force -Path (Split-Path $credentialPath) | Out-Null
$app | Export-Clixml -LiteralPath $credentialPath
$admin = [pscredential]::new($AdminUser, (Read-Host "Enter the local MySQL password for $AdminUser" -AsSecureString))
$previousPassword = $env:MYSQL_PWD
$connection = @('--protocol=TCP', '--host=127.0.0.1', '--port=3306', '--ssl-mode=REQUIRED', '--connect-timeout=5', '--batch')
try {
    $env:MYSQL_PWD = $admin.GetNetworkCredential().Password
    $sql = $schema + @"

CREATE USER IF NOT EXISTS 'supermart_app'@'127.0.0.1' IDENTIFIED BY '$password' REQUIRE SSL;
ALTER USER 'supermart_app'@'127.0.0.1' IDENTIFIED BY '$password' REQUIRE SSL;
CREATE USER IF NOT EXISTS 'supermart_app'@'localhost' IDENTIFIED BY '$password' REQUIRE SSL;
ALTER USER 'supermart_app'@'localhost' IDENTIFIED BY '$password' REQUIRE SSL;
GRANT SELECT, INSERT, DELETE ON supermart.invoices TO 'supermart_app'@'127.0.0.1';
GRANT SELECT, INSERT, DELETE ON supermart.users TO 'supermart_app'@'127.0.0.1';
GRANT SELECT, INSERT, DELETE ON supermart.products TO 'supermart_app'@'127.0.0.1';
GRANT SELECT, INSERT, UPDATE, DELETE ON supermart.customers TO 'supermart_app'@'127.0.0.1';
GRANT SELECT, INSERT ON supermart.inventory_movements TO 'supermart_app'@'127.0.0.1';


GRANT SELECT, INSERT ON supermart.login_history TO 'supermart_app'@'127.0.0.1';

GRANT SELECT, INSERT, DELETE ON supermart.invoices TO 'supermart_app'@'localhost';
GRANT SELECT, INSERT, DELETE ON supermart.users TO 'supermart_app'@'localhost';
GRANT SELECT, INSERT, DELETE ON supermart.products TO 'supermart_app'@'localhost';
GRANT SELECT, INSERT, UPDATE, DELETE ON supermart.customers TO 'supermart_app'@'localhost';
GRANT SELECT, INSERT ON supermart.inventory_movements TO 'supermart_app'@'localhost';
GRANT SELECT, INSERT ON supermart.login_history TO 'supermart_app'@'localhost';
"@
    $setupOutput = ($sql + [Environment]::NewLine + $seed) | & $mysql @connection "--user=$AdminUser" 2>&1
    if ($LASTEXITCODE -ne 0) {
        $safeOutput = ($setupOutput -join [Environment]::NewLine).Replace($password, '[redacted]')
        throw "MySQL setup failed: $safeOutput"
    }
    $env:MYSQL_PWD = $password
    & $mysql @connection '--user=supermart_app' --database=supermart --execute='SELECT COUNT(*) AS invoices FROM invoices; SELECT COUNT(*) AS users FROM users; SELECT COUNT(*) AS products FROM products; SELECT COUNT(*) AS customers FROM customers;'
    if ($LASTEXITCODE -ne 0) { throw 'Could not verify the supermart_app account and tables.' }
    Write-Host 'MySQL schema and account are ready. Start SuperMart with run-console.ps1.'
} finally {
    $env:MYSQL_PWD = $previousPassword
}
