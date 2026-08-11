param(
    [switch]$SkipFrontend,
    [switch]$SkipAiPrompt
)

$ErrorActionPreference = 'Stop'
$projectRoot = Split-Path -Parent $MyInvocation.MyCommand.Path
$backendDir = Join-Path $projectRoot 'backend'
$frontendDir = Join-Path $projectRoot 'frontend'
$composeFile = Join-Path $backendDir 'docker-compose.yml'
$containerName = 'zk-energy-check-mysql'
$dbHost = '127.0.0.1'
$dbPort = 3307
$backendPort = 8080
$frontendHost = '127.0.0.1'
$backendLog = Join-Path $env:TEMP 'zk-energy-check-backend-local.log'
$backendErrorLog = Join-Path $env:TEMP 'zk-energy-check-backend-local.err.log'
$frontendLog = Join-Path $env:TEMP 'zk-energy-check-frontend-local.log'
$frontendErrorLog = Join-Path $env:TEMP 'zk-energy-check-frontend-local.err.log'

Set-Location $projectRoot

function Get-CommandPath([string]$name) {
    $command = Get-Command $name -ErrorAction SilentlyContinue
    if ($null -eq $command) {
        throw "Command not found: $name"
    }
    return $command.Source
}

function Get-ContainerEnv([string]$name) {
    $lines = docker inspect --format '{{range .Config.Env}}{{println .}}{{end}}' $name 2>$null
    if ($LASTEXITCODE -ne 0) {
        return @{}
    }
    $result = @{}
    foreach ($line in $lines) {
        $parts = $line -split '=', 2
        if ($parts.Count -eq 2) {
            $result[$parts[0]] = $parts[1]
        }
    }
    return $result
}

function Stop-ExistingProjectProcesses {
    $processes = @(Get-CimInstance Win32_Process | Where-Object {
        $_.ProcessId -ne $PID -and
        $_.Name -in @('java.exe', 'node.exe', 'cmd.exe') -and
        $_.CommandLine -and
        ($_.CommandLine.Contains($projectRoot) -or $_.CommandLine.Contains('zk-energy-check-backend'))
    })
    foreach ($process in $processes) {
        Stop-Process -Id $process.ProcessId -Force -ErrorAction SilentlyContinue
    }
    if ($processes.Count -gt 0) {
        Start-Sleep -Seconds 2
    }
}

Write-Host '[1/5] Checking Docker Engine...'
$docker = Get-CommandPath 'docker.exe'
docker info --format '{{.ServerVersion}}' | Out-Null
if ($LASTEXITCODE -ne 0) {
    throw 'Docker Engine is unavailable. Start Docker Desktop first.'
}

Write-Host '[2/5] Checking MySQL container...'
$containerState = docker inspect --format '{{.State.Status}}' $containerName 2>$null
if ($LASTEXITCODE -ne 0) {
    docker compose -f $composeFile up -d mysql | Out-Host
} elseif ($containerState -ne 'running') {
    docker start $containerName | Out-Null
}

$dbEnv = @{}
for ($attempt = 1; $attempt -le 30; $attempt++) {
    $dbEnv = Get-ContainerEnv $containerName
    if ($dbEnv.ContainsKey('MYSQL_DATABASE') -and $dbEnv.ContainsKey('MYSQL_USER') -and $dbEnv.ContainsKey('MYSQL_PASSWORD')) {
        break
    }
    Start-Sleep -Seconds 1
}
if (-not $dbEnv.ContainsKey('MYSQL_DATABASE') -or -not $dbEnv.ContainsKey('MYSQL_USER') -or -not $dbEnv.ContainsKey('MYSQL_PASSWORD')) {
    throw 'Could not read database connection variables from the MySQL container.'
}

$databaseName = [string]$dbEnv['MYSQL_DATABASE']
$databaseUser = [string]$dbEnv['MYSQL_USER']
$databasePassword = [string]$dbEnv['MYSQL_PASSWORD']
$env:DB_URL = 'jdbc:mysql://{0}:{1}/{2}?useUnicode=true&characterEncoding=utf8&serverTimezone=Asia/Shanghai&allowPublicKeyRetrieval=true&useSSL=false' -f $dbHost, $dbPort, $databaseName
$env:DB_USERNAME = $databaseUser
$env:DB_PASSWORD = $databasePassword
$env:FLYWAY_ENABLED = 'true'
$env:AI_ENABLED = 'true'

Write-Host ('Database: {0}:{1}/{2}; business credentials loaded from container' -f $dbHost, $dbPort, $databaseName)
if ([string]::IsNullOrWhiteSpace($env:AI_API_KEY) -and [string]::IsNullOrWhiteSpace($env:DEEPSEEK_API_KEY)) {
    if ($SkipAiPrompt) {
        Write-Host 'AI_API_KEY: not set (prompt skipped; real AI consultation is unavailable)'
    } else {
        $secureKey = Read-Host 'Enter AI_API_KEY (input hidden; press Enter to continue without AI)' -AsSecureString
        $keyPointer = [Runtime.InteropServices.Marshal]::SecureStringToBSTR($secureKey)
        try {
            $plainKey = [Runtime.InteropServices.Marshal]::PtrToStringBSTR($keyPointer)
        } finally {
            [Runtime.InteropServices.Marshal]::ZeroFreeBSTR($keyPointer)
        }
        if (-not [string]::IsNullOrWhiteSpace($plainKey)) {
            $env:AI_API_KEY = $plainKey
            Write-Host 'AI_API_KEY: set for this process only (value hidden)'
        } else {
            Write-Host 'AI_API_KEY: not set (real AI consultation is unavailable)'
        }
        $plainKey = $null
    }
} else {
    Write-Host 'AI_API_KEY: set (value hidden)'
}

Write-Host '[3/5] Starting Spring Boot backend...'
Stop-ExistingProjectProcesses
$mvnCommand = Get-Command 'mvn.cmd' -ErrorAction SilentlyContinue
if ($null -ne $mvnCommand) {
    $mvn = $mvnCommand.Source
} else {
    $mvn = 'D:\developtools\apache-maven-3.9.6-bin\apache-maven-3.9.6\bin\mvn.cmd'
    if (-not (Test-Path -LiteralPath $mvn)) {
        throw 'Maven was not found in PATH or the configured local installation path.'
    }
}
Remove-Item -LiteralPath $backendLog, $backendErrorLog -Force -ErrorAction SilentlyContinue
Start-Process -FilePath $mvn -ArgumentList @('spring-boot:run') -WorkingDirectory $backendDir -WindowStyle Hidden -RedirectStandardOutput $backendLog -RedirectStandardError $backendErrorLog | Out-Null

Write-Host '[4/5] Starting Vue/Vite frontend...'
$frontendUrl = $null
if (-not $SkipFrontend) {
    $npm = Get-CommandPath 'npm.cmd'
    Remove-Item -LiteralPath $frontendLog, $frontendErrorLog -Force -ErrorAction SilentlyContinue
    Start-Process -FilePath $npm -ArgumentList @('run', 'dev', '--', '--host', $frontendHost) -WorkingDirectory $frontendDir -WindowStyle Hidden -RedirectStandardOutput $frontendLog -RedirectStandardError $frontendErrorLog | Out-Null
}

Write-Host '[5/5] Waiting for services...'
for ($attempt = 1; $attempt -le 45; $attempt++) {
    if ($null -eq $frontendUrl -and -not $SkipFrontend -and (Test-Path $frontendLog)) {
        $match = Select-String -Path $frontendLog -Pattern 'http://127\.0\.0\.1:\d+/' | Select-Object -Last 1
        if ($null -ne $match -and $match.Line -match '(http://127\.0\.0\.1:\d+/)') {
            $frontendUrl = $Matches[1]
        }
    }
    try {
        $health = Invoke-WebRequest -Uri ("http://127.0.0.1:{0}/" -f $backendPort) -UseBasicParsing -TimeoutSec 2
        if ($health.StatusCode -ge 200 -and $health.StatusCode -lt 500 -and ($SkipFrontend -or $null -ne $frontendUrl)) {
            break
        }
    } catch {
        # Backend is still starting.
    }
    Start-Sleep -Seconds 1
}

if ($null -eq $frontendUrl -and -not $SkipFrontend) {
    $frontendUrl = 'http://127.0.0.1:5173/'
}
Write-Host ('Backend: http://127.0.0.1:{0}' -f $backendPort)
if (-not $SkipFrontend) {
    Write-Host ('Frontend: {0}' -f $frontendUrl)
}
Write-Host 'Logs are stored in the system temp directory, not in the Git workspace.'
