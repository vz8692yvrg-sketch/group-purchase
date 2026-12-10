<#
.SYNOPSIS
  One-click start / stop / restart / status for the group-purchase demo (Windows).

.DESCRIPTION
  start   : start MySQL (only if 3306 is down), Redis (only if 6379 is down),
            the Spring Boot jar (8080) and the Vite dev server (5173).
  stop    : stop the backend and frontend started by this script.
            Redis and MySQL are left running unless -StopRedis is given.
  restart : stop + start.
  status  : show listening state of 3306 / 6379 / 8080 / 5173.

  The script never runs schema.sql / data.sql (schema.sql drops the database).
  Tool paths are auto-detected; override with JAVA_HOME / MAVEN_HOME /
  NODE_HOME / REDIS_HOME, or edit the fallback paths below.

.EXAMPLE
  powershell -NoProfile -ExecutionPolicy Bypass -File scripts\app.ps1 start
  powershell -NoProfile -ExecutionPolicy Bypass -File scripts\app.ps1 start -Build
  powershell -NoProfile -ExecutionPolicy Bypass -File scripts\app.ps1 stop
  powershell -NoProfile -ExecutionPolicy Bypass -File scripts\app.ps1 stop -StopRedis
  powershell -NoProfile -ExecutionPolicy Bypass -File scripts\app.ps1 status
#>
[CmdletBinding()]
param(
    [Parameter(Position = 0)]
    [ValidateSet('start', 'stop', 'restart', 'status')]
    [string]$Action = 'start',

    # Force a Maven rebuild of the backend jar.
    [switch]$Build,

    # When stopping, also stop Redis (MySQL is never stopped by this script).
    [switch]$StopRedis
)

$ErrorActionPreference = 'Continue'

# --------------------------------------------------------------------------
# Paths
# --------------------------------------------------------------------------
$Root       = Split-Path -Parent $PSScriptRoot
$ServerDir  = Join-Path $Root 'server'
$WebDir     = Join-Path $Root 'web'
$Jar        = Join-Path $ServerDir 'target\group-purchase-server-1.0.0.jar'
$LogDir     = Join-Path $Root 'logs'
$RunDir     = Join-Path $Root '.run'

$BackendPid  = Join-Path $RunDir 'backend.pid'
$FrontendPid = Join-Path $RunDir 'frontend.pid'
$RedisPid    = Join-Path $RunDir 'redis.pid'

$BackendOut  = Join-Path $LogDir 'backend.out.log'
$BackendErr  = Join-Path $LogDir 'backend.err.log'
$FrontendOut = Join-Path $LogDir 'frontend.out.log'
$FrontendErr = Join-Path $LogDir 'frontend.err.log'

$MysqlService = 'MySQL80'
$MysqlIni     = 'D:\app\app2\Server\my.ini'

if (-not (Test-Path -LiteralPath $ServerDir)) {
    throw "Cannot find server directory: $ServerDir. Run this script from the project root."
}
New-Item -ItemType Directory -Force -Path $LogDir, $RunDir | Out-Null

# --------------------------------------------------------------------------
# Tool discovery (env override -> known local path -> PATH)
# --------------------------------------------------------------------------
function Resolve-Tool {
    param(
        [string[]]$Candidates,
        [string]$Command
    )
    foreach ($candidate in $Candidates) {
        if ($candidate -and (Test-Path -LiteralPath $candidate)) {
            return (Resolve-Path -LiteralPath $candidate).Path
        }
    }
    if ($Command) {
        $cmd = Get-Command $Command -ErrorAction SilentlyContinue
        if ($cmd) { return $cmd.Source }
    }
    return $null
}

$JavaExe = Resolve-Tool -Command 'java.exe' -Candidates @(
    $(if ($env:JAVA_HOME) { Join-Path $env:JAVA_HOME 'bin\java.exe' }),
    'D:\app\jdk17\jdk-17.0.2\bin\java.exe'
)

$MvnExe = Resolve-Tool -Command 'mvn.cmd' -Candidates @(
    $(if ($env:MAVEN_HOME) { Join-Path $env:MAVEN_HOME 'bin\mvn.cmd' }),
    'D:\app\apache-maven-3.9.16-bin\apache-maven-3.9.16\bin\mvn.cmd'
)

$NodeExe = Resolve-Tool -Command 'node.exe' -Candidates @(
    $(if ($env:NODE_HOME) { Join-Path $env:NODE_HOME 'node.exe' }),
    'D:\app\app2\nodejs\node.exe'
)

$NpmExe = Resolve-Tool -Command 'npm.cmd' -Candidates @(
    $(if ($NodeExe) { Join-Path (Split-Path -Parent $NodeExe) 'npm.cmd' }),
    'D:\app\app2\nodejs\npm.cmd'
)

$RedisServerExe = Resolve-Tool -Command 'redis-server.exe' -Candidates @(
    $(if ($env:REDIS_HOME) { Join-Path $env:REDIS_HOME 'redis-server.exe' }),
    'D:\app\app2\Redis\Redis-7.4.11-Windows-x64-msys2-with-Service\redis-server.exe'
)
$RedisConf = $null
if ($RedisServerExe) {
    $candidateConf = Join-Path (Split-Path -Parent $RedisServerExe) 'redis.conf'
    if (Test-Path -LiteralPath $candidateConf) { $RedisConf = $candidateConf }
}

$MysqldExe = Resolve-Tool -Command 'mysqld.exe' -Candidates @(
    $(if ($env:MYSQL_HOME) { Join-Path $env:MYSQL_HOME 'bin\mysqld.exe' }),
    'D:\app\app2\Server\bin\mysqld.exe'
)

# Make java/node visible to child processes (Maven and npm need them).
$pathParts = @()
if ($JavaExe) { $pathParts += (Split-Path -Parent $JavaExe) }
if ($NodeExe) { $pathParts += (Split-Path -Parent $NodeExe) }
if ($pathParts.Count -gt 0) { $env:Path = (($pathParts + $env:Path) -join ';') }
if ($JavaExe -and -not $env:JAVA_HOME) {
    $env:JAVA_HOME = Split-Path -Parent (Split-Path -Parent $JavaExe)
}

# --------------------------------------------------------------------------
# Port helpers
# --------------------------------------------------------------------------
function Test-Port {
    param([int]$Port)
    $client = New-Object System.Net.Sockets.TcpClient
    try {
        $async = $client.BeginConnect('127.0.0.1', $Port, $null, $null)
        if (-not $async.AsyncWaitHandle.WaitOne(400)) { return $false }
        $client.EndConnect($async)
        return $true
    } catch {
        return $false
    } finally {
        $client.Close()
    }
}

function Wait-Port {
    param([int]$Port, [int]$TimeoutSec = 60)
    $deadline = (Get-Date).AddSeconds($TimeoutSec)
    while ((Get-Date) -lt $deadline) {
        if (Test-Port $Port) { return $true }
        Start-Sleep -Milliseconds 700
    }
    return (Test-Port $Port)
}

function Get-PortOwner {
    param([int]$Port)
    try {
        $conn = Get-NetTCPConnection -LocalPort $Port -State Listen -ErrorAction Stop |
                Select-Object -First 1
        if ($conn) { return [int]$conn.OwningProcess }
    } catch { }
    return 0
}

function Get-ProcessNameSafe {
    param([int]$ProcessId)
    if ($ProcessId -le 0) { return '' }
    $p = Get-Process -Id $ProcessId -ErrorAction SilentlyContinue
    if ($p) { return $p.ProcessName }
    return ''
}

function Stop-ProcessTree {
    param([int]$ProcessId)
    if ($ProcessId -le 0) { return }
    if (-not (Get-Process -Id $ProcessId -ErrorAction SilentlyContinue)) { return }
    & taskkill.exe /PID $ProcessId /T /F 2>$null | Out-Null
}

# --------------------------------------------------------------------------
# Infrastructure
# --------------------------------------------------------------------------
function Ensure-MySql {
    if (Test-Port 3306) {
        Write-Host '[ok] MySQL already listening on 3306'
        return
    }
    Write-Host '[..] MySQL is down, trying to start it ...'
    $started = $false

    if (Get-Service -Name $MysqlService -ErrorAction SilentlyContinue) {
        try {
            Start-Service -Name $MysqlService -ErrorAction Stop
            $started = $true
        } catch {
            Write-Host "[!] Start-Service $MysqlService failed: $($_.Exception.Message)"
        }
    }

    if (-not $started -and $MysqldExe) {
        $mysqlArgs = @()
        if (Test-Path -LiteralPath $MysqlIni) { $mysqlArgs += "--defaults-file=$MysqlIni" }
        Start-Process -FilePath $MysqldExe -ArgumentList $mysqlArgs -WindowStyle Hidden | Out-Null
        $started = $true
    }

    if (-not $started) {
        throw 'MySQL is not running and no start method was found. Start MySQL manually.'
    }
    if (-not (Wait-Port 3306 60)) {
        throw 'MySQL did not open port 3306 within 60 seconds.'
    }
    Write-Host '[ok] MySQL started on 3306'
}

function Ensure-Redis {
    if (Test-Port 6379) {
        Write-Host '[ok] Redis already listening on 6379'
        return
    }
    if (-not $RedisServerExe) {
        throw 'Redis is not running and redis-server.exe was not found. Set REDIS_HOME.'
    }
    Write-Host '[..] Redis is down, starting it ...'

    # 这个 msys2 版 redis-server 不认 Windows 绝对路径：传 "D:\...\redis.conf" 会被当成
    # "/工作目录/D:\...\redis.conf" 而报 "can't open config file"。
    # 所以必须切成工作目录 + 相对配置文件名，绝不能传绝对路径。
    $redisDir = Split-Path -Parent $RedisServerExe
    $attempts = @()
    if ($RedisConf) { $attempts += @{ Name = 'redis.conf'; Args = @('redis.conf') } }
    $attempts += @{ Name = '内置默认配置'; Args = @() }

    $proc = $null
    foreach ($attempt in $attempts) {
        $proc = Start-Process -FilePath $RedisServerExe `
                              -ArgumentList $attempt.Args `
                              -WorkingDirectory $redisDir `
                              -WindowStyle Hidden -PassThru
        if (Wait-Port 6379 15) { break }
        Write-Host "[!] Redis 用 $($attempt.Name) 未能启动，换下一种方式 ..."
        if (Get-Process -Id $proc.Id -ErrorAction SilentlyContinue) {
            Stop-Process -Id $proc.Id -Force -ErrorAction SilentlyContinue
        }
        $proc = $null
    }

    if (-not $proc -or -not (Test-Port 6379)) {
        $redisLog = 'D:\app\app2\Redis\redis.log'
        if (Test-Path -LiteralPath $redisLog) {
            Write-Host '[x] Redis 启动失败，redis.log 末尾：'
            Get-Content -LiteralPath $redisLog -Tail 10
        }
        throw 'Redis did not open port 6379 within 15 seconds.'
    }

    $proc.Id | Set-Content -LiteralPath $RedisPid -Encoding ascii
    Write-Host "[ok] Redis started on 6379 (PID $($proc.Id))"
}

# --------------------------------------------------------------------------
# Backend / frontend
# --------------------------------------------------------------------------
function Test-NeedsBuild {
    if (-not (Test-Path -LiteralPath $Jar)) { return $true }
    $jarTime = (Get-Item -LiteralPath $Jar).LastWriteTimeUtc
    $sourceRoot = Join-Path $ServerDir 'src\main'
    $newest = Get-ChildItem -LiteralPath $sourceRoot -Recurse -File -Include *.java, *.xml, *.yml -ErrorAction SilentlyContinue |
              Sort-Object LastWriteTimeUtc -Descending |
              Select-Object -First 1
    if ($newest -and $newest.LastWriteTimeUtc -gt $jarTime) { return $true }
    return $false
}

function Set-DefaultEnv {
    param(
        [Parameter(Mandatory = $true)][string]$Name,
        [Parameter(Mandatory = $true)][string]$Value
    )
    $current = [Environment]::GetEnvironmentVariable($Name)
    if ([string]::IsNullOrEmpty($current)) {
        [Environment]::SetEnvironmentVariable($Name, $Value, 'Process')
    }
}

function Start-Backend {
    if (Test-Port 8080) {
        Write-Host "[ok] backend already listening on 8080 (PID $(Get-PortOwner 8080))"
        return
    }
    if (-not $JavaExe) {
        throw 'java.exe not found. Install JDK 17 or set JAVA_HOME.'
    }

    # 本地演示默认值：只在外部未注入时兜底，生产环境请用真实环境变量覆盖。
    # 用 [Environment] 读写，避免 $env:NAME.Length 被解析成变量名的一部分。
    Set-DefaultEnv -Name 'MYSQL_PASSWORD' -Value '123456'
    Set-DefaultEnv -Name 'JWT_SECRET'     -Value 'local-demo-jwt-secret-key-please-change-in-production-2026'
    Set-DefaultEnv -Name 'PAY_SECRET'     -Value 'local-demo-pay-secret-please-change'

    $needBuild = $Build -or (Test-NeedsBuild)
    if ($needBuild -and -not $MvnExe -and (Test-Path -LiteralPath $Jar)) {
        Write-Host '[!] mvn.cmd not found; using the existing jar (it may be stale).'
        $needBuild = $false
    }
    if ($needBuild) {
        if (-not $MvnExe) {
            throw "Backend jar is missing and mvn.cmd was not found: $Jar"
        }
        Write-Host '[..] building backend: mvn clean package -DskipTests'
        & $MvnExe -f (Join-Path $ServerDir 'pom.xml') clean package -DskipTests
        if ($LASTEXITCODE -ne 0) { throw 'Backend build failed (mvn exit code nonzero).' }
        if (-not (Test-Path -LiteralPath $Jar)) {
            throw "Build finished but jar was not found: $Jar"
        }
    }

    Write-Host '[..] starting backend ...'
    $p = Start-Process -FilePath $JavaExe `
                       -ArgumentList @('-jar', "`"$Jar`"") `
                       -WorkingDirectory $ServerDir `
                       -RedirectStandardOutput $BackendOut `
                       -RedirectStandardError $BackendErr `
                       -WindowStyle Hidden -PassThru
    $p.Id | Set-Content -LiteralPath $BackendPid -Encoding ascii

    if (-not (Wait-Port 8080 120)) {
        Write-Host '[x] backend did not open 8080. Last log lines:'
        if (Test-Path -LiteralPath $BackendOut) { Get-Content -LiteralPath $BackendOut -Tail 25 }
        if (Test-Path -LiteralPath $BackendErr) { Get-Content -LiteralPath $BackendErr -Tail 25 }
        throw 'Backend failed to start.'
    }
    Write-Host "[ok] backend started on 8080 (PID $($p.Id))"
}

function Start-Frontend {
    if (Test-Port 5173) {
        Write-Host "[ok] frontend already listening on 5173 (PID $(Get-PortOwner 5173))"
        return
    }
    if (-not $NpmExe) {
        throw 'npm.cmd not found. Install Node.js 18+ or set NODE_HOME.'
    }

    if (-not (Test-Path -LiteralPath (Join-Path $WebDir 'node_modules'))) {
        Write-Host '[..] node_modules missing, running npm install (first run may take a while) ...'
        & $NpmExe install --no-audit --no-fund
        if ($LASTEXITCODE -ne 0) { throw 'npm install failed.' }
    }

    Write-Host '[..] starting frontend (vite dev server) ...'
    $p = Start-Process -FilePath $env:ComSpec `
                       -ArgumentList @('/c', "`"$NpmExe`" run dev") `
                       -WorkingDirectory $WebDir `
                       -RedirectStandardOutput $FrontendOut `
                       -RedirectStandardError $FrontendErr `
                       -WindowStyle Hidden -PassThru
    $p.Id | Set-Content -LiteralPath $FrontendPid -Encoding ascii

    if (-not (Wait-Port 5173 90)) {
        Write-Host '[x] frontend did not open 5173. Last log lines:'
        if (Test-Path -LiteralPath $FrontendOut) { Get-Content -LiteralPath $FrontendOut -Tail 25 }
        if (Test-Path -LiteralPath $FrontendErr) { Get-Content -LiteralPath $FrontendErr -Tail 25 }
        throw 'Frontend failed to start.'
    }
    Write-Host "[ok] frontend started on 5173 (PID $($p.Id))"
}

# --------------------------------------------------------------------------
# Stop
# --------------------------------------------------------------------------
function Stop-App {
    $targets = @(
        @{ Name = 'backend';  Port = 8080; PidFile = $BackendPid;  Match = 'group-purchase-server' },
        @{ Name = 'frontend'; Port = 5173; PidFile = $FrontendPid; Match = 'vite' }
    )

    foreach ($t in $targets) {
        $stopped = $false

        if (Test-Path -LiteralPath $t.PidFile) {
            $raw = Get-Content -LiteralPath $t.PidFile -Raw -ErrorAction SilentlyContinue
            if ($null -ne $raw) { $raw = $raw.Trim() }
            $procId = 0
            if ($raw -and [int]::TryParse($raw, [ref]$procId) -and
                (Get-Process -Id $procId -ErrorAction SilentlyContinue)) {
                Write-Host "[..] stopping $($t.Name) (PID $procId)"
                Stop-ProcessTree $procId
                $stopped = $true
            }
            Remove-Item -LiteralPath $t.PidFile -Force -ErrorAction SilentlyContinue
        }

        if (Test-Port $t.Port) {
            $owner = Get-PortOwner $t.Port
            if ($owner -gt 0) {
                $cmdline = (Get-CimInstance Win32_Process -Filter "ProcessId=$owner" -ErrorAction SilentlyContinue).CommandLine
                if ($cmdline -and $cmdline -match $t.Match) {
                    Write-Host "[..] stopping $($t.Name) on port $($t.Port) (PID $owner)"
                    Stop-ProcessTree $owner
                    $stopped = $true
                } else {
                    Write-Host "[!] port $($t.Port) is held by PID $owner, which does not look like $($t.Name); left untouched"
                }
            }
        }

        if ($stopped) {
            for ($i = 0; $i -lt 20 -and (Test-Port $t.Port); $i++) {
                Start-Sleep -Milliseconds 300
            }
            Write-Host "[ok] $($t.Name) stopped"
        } elseif (-not (Test-Port $t.Port)) {
            Write-Host "[ok] $($t.Name) is not running"
        }
    }
}

function Stop-Redis {
    $stopped = $false
    if (Test-Path -LiteralPath $RedisPid) {
        $raw = Get-Content -LiteralPath $RedisPid -Raw -ErrorAction SilentlyContinue
        if ($null -ne $raw) { $raw = $raw.Trim() }
        $procId = 0
        if ($raw -and [int]::TryParse($raw, [ref]$procId) -and
            (Get-Process -Id $procId -ErrorAction SilentlyContinue)) {
            Stop-ProcessTree $procId
            $stopped = $true
        }
        Remove-Item -LiteralPath $RedisPid -Force -ErrorAction SilentlyContinue
    }
    if (-not $stopped -and (Test-Port 6379)) {
        $owner = Get-PortOwner 6379
        $cmdline = (Get-CimInstance Win32_Process -Filter "ProcessId=$owner" -ErrorAction SilentlyContinue).CommandLine
        if ($cmdline -and $cmdline -match 'redis-server') {
            Stop-ProcessTree $owner
            $stopped = $true
        }
    }
    if ($stopped) { Write-Host '[ok] Redis stopped' }
    else { Write-Host '[ok] Redis is not running' }
}

# --------------------------------------------------------------------------
# Status
# --------------------------------------------------------------------------
function Show-Status {
    Write-Host ''
    Write-Host 'Service    Port   State   PID    Process'
    Write-Host '---------  -----  ------  -----  -------'

    $services = @(
        @{ Name = 'MySQL';    Port = 3306 },
        @{ Name = 'Redis';    Port = 6379 },
        @{ Name = 'Backend';  Port = 8080 },
        @{ Name = 'Frontend'; Port = 5173 }
    )
    foreach ($s in $services) {
        $up = Test-Port $s.Port
        $owner = 0
        if ($up) { $owner = Get-PortOwner $s.Port }
        $state = 'DOWN'
        if ($up) { $state = 'UP' }
        $pidText = '-'
        if ($owner -gt 0) { $pidText = [string]$owner }
        $procName = Get-ProcessNameSafe $owner
        Write-Host ("{0,-9}  {1,-5}  {2,-6}  {3,-5}  {4}" -f $s.Name, $s.Port, $state, $pidText, $procName)
    }

    if (Test-Port 8080) {
        try {
            $code = (Invoke-WebRequest -Uri 'http://127.0.0.1:8080/doc.html' -UseBasicParsing -TimeoutSec 3).StatusCode
            Write-Host ''
            Write-Host "API docs : http://127.0.0.1:8080/doc.html  (HTTP $code)"
        } catch {
            Write-Host ''
            Write-Host 'API docs : http://127.0.0.1:8080/doc.html  (not responding yet)'
        }
    }
    if (Test-Port 5173) {
        Write-Host 'Frontend : http://127.0.0.1:5173'
    }
    Write-Host "Logs     : $LogDir"
}

# --------------------------------------------------------------------------
# Actions
# --------------------------------------------------------------------------
function Start-All {
    Ensure-MySql
    Ensure-Redis
    Start-Backend
    Start-Frontend

    Write-Host ''
    Write-Host '------------------------------------------------------------'
    Write-Host ' Frontend : http://127.0.0.1:5173'
    Write-Host ' Backend  : http://127.0.0.1:8080'
    Write-Host ' API docs : http://127.0.0.1:8080/doc.html'
    Write-Host " Logs     : $LogDir"
    Write-Host ' Accounts : admin / leader01 / user03   password: 123456'
    Write-Host '------------------------------------------------------------'
}

function Stop-All {
    Stop-App
    if ($StopRedis) {
        Stop-Redis
    } else {
        Write-Host '[i] Redis left running (use -StopRedis to stop it)'
    }
    Write-Host '[i] MySQL is never stopped by this script'
}

try {
    switch ($Action) {
        'start'   { Start-All }
        'stop'    { Stop-All }
        'restart' { Stop-All; Start-Sleep -Seconds 1; Start-All }
        'status'  { Show-Status }
    }
    exit 0
} catch {
    Write-Host "[x] $($_.Exception.Message)" -ForegroundColor Red
    exit 1
}
