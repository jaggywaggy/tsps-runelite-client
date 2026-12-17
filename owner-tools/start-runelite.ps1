<#
Starts RuneLite on the local tsps server:
  RuneLite --(RSProx, launched without its window)--> runelite-gateway (43595) --> tsps (43594)

Starts the tsps server and the gateway in their own windows if they are not already running,
writes the RSProx target from the gateway's login key, then launches RuneLite and waits for it
to close. RuneLite and RSProx keep everything under .\home (their own ".runelite" and ".rsprox"),
so the normal RuneLite install and its profiles in %USERPROFILE%\.runelite are never touched.

  -Gui    open the RSProx window instead (pick target "tsps", client RuneLite, then Launch);
          it shows every packet, useful when something looks wrong.
  -NoTestPanel  start RuneLite without the TSPS Test Panel plugin (testpanel-plugin), which is
          otherwise side-loaded at every start when it has been built.
  -NoTaskTracker  start RuneLite without the TSPS League Tasks plugin (tasktracker-plugin), which
          is otherwise side-loaded at every start when it has been built.
#>
param(
    [string]$Tsps = "X:\Development\tsps",
    [switch]$Gui,
    # Do everything except opening RSProx or RuneLite (checks the setup).
    [switch]$NoLaunch,
    # Leave the TSPS Test Panel plugin out of this start.
    [switch]$NoTestPanel,
    # Leave the TSPS League Tasks plugin out of this start.
    [switch]$NoTaskTracker
)
$ErrorActionPreference = "Stop"
$Here = $PSScriptRoot
$Home2 = Join-Path $Here "home"

function Test-Port([int]$Port) {
    $c = Get-NetTCPConnection -State Listen -LocalPort $Port -ErrorAction SilentlyContinue
    return $null -ne $c
}

function Wait-Until([scriptblock]$Check, [int]$Seconds, [string]$What) {
    for ($i = 0; $i -lt $Seconds; $i++) {
        if (& $Check) { return }
        Start-Sleep -Seconds 1
    }
    throw "Timed out after $Seconds s waiting for $What"
}

# 1. The RSProx launcher class (compiled once).
$classes = Join-Path $Here "launch\classes\TspsLaunch.class"
if (-not (Test-Path $classes)) {
    Write-Host "Compiling the RSProx launcher..."
    & javac -proc:none -d (Join-Path $Here "launch\classes") -cp (Join-Path $Here "rsprox\lib\*") (Join-Path $Here "launch\src\TspsLaunch.java")
    if ($LASTEXITCODE -ne 0) { throw "javac failed" }
}

# 1b. Internet play (X:\Development\research\reports\Playing with a friend over the internet.md).
# Off unless public-host.txt (beside dev-username.txt, never committed) names the address the
# friend connects to. On: the gateway's game port (43595) listens on every interface and the
# server's own port (43594) only on this PC; the friend's RuneLite needs 43595 and nothing else.
# It refuses to go on without a username allow-list, or with AGENT_MCP=1 (every login a Developer).
$publicHost = ""
$publicHostFile = Join-Path $Tsps "public-host.txt"
if (Test-Path $publicHostFile) {
    $publicHost = [string](Get-Content $publicHostFile | ForEach-Object { ($_ -replace "#.*$", "").Trim() } | Where-Object { $_ } | Select-Object -First 1)
}
if ($publicHost) {
    $allowFile = Join-Path $Tsps "allowed-usernames.txt"
    $allowed = @()
    if (Test-Path $allowFile) { $allowed = @(Get-Content $allowFile | ForEach-Object { ($_ -replace "#.*$", "").Trim() } | Where-Object { $_ }) }
    if ($allowed.Count -eq 0) { throw "public-host.txt is there (internet play) but allowed-usernames.txt names nobody. Add the usernames that may log in, or delete public-host.txt." }
    if ($env:AGENT_MCP -eq "1") { throw "AGENT_MCP=1 makes every login a Developer: not with public-host.txt (internet play). Clear AGENT_MCP or delete public-host.txt." }
    $env:GATEWAY_BIND_HOST = "0.0.0.0"
    $env:SERVER_BIND_HOST = "127.0.0.1"
    Write-Host "Internet play is ON: the friend connects to ${publicHost}:43595; $($allowed.Count) username(s) allowed, plus the developer name."
} else {
    Remove-Item Env:GATEWAY_BIND_HOST, Env:SERVER_BIND_HOST -ErrorAction SilentlyContinue
}

# 2. The tsps server.
if (-not (Test-Port 43594)) {
    Write-Host "Starting the tsps server in its own window..."
    $dev = ""
    $devFile = Join-Path $Tsps "dev-username.txt"
    if (Test-Path $devFile) { $dev = (Get-Content $devFile -TotalCount 1).Trim() }
    $cmd = "title tsps server && set DEV_USERNAME=$dev && npm exec --yes --package @yarnpkg/cli-dist@4.12.0 -- yarn server"
    Start-Process -FilePath "cmd.exe" -ArgumentList "/k", $cmd -WorkingDirectory $Tsps
}

# 3. The gateway (built once with Gradle).
$gatewayBat = Join-Path $Tsps "runelite-gateway\build\install\tsps-gateway\bin\tsps-gateway.bat"
if (-not (Test-Port 43595)) {
    if (-not (Test-Path $gatewayBat)) {
        Write-Host "Building the gateway (first time, about a minute)..."
        & (Join-Path $Tsps "runelite-gateway\gradlew.bat") -p (Join-Path $Tsps "runelite-gateway") --no-daemon --console=plain installDist
        if ($LASTEXITCODE -ne 0) { throw "gateway build failed" }
    }
    Write-Host "Starting the gateway in its own window..."
    Start-Process -FilePath "cmd.exe" -ArgumentList "/k", "title tsps gateway && `"$gatewayBat`"" -WorkingDirectory $Tsps
}

Write-Host "Waiting for the server (43594) and the gateway (43595)..."
Wait-Until { Test-Port 43594 } 300 "the tsps server on port 43594"
Wait-Until { Test-Port 43595 } 180 "the gateway on port 43595"
Wait-Until {
    try { (Invoke-WebRequest -UseBasicParsing -TimeoutSec 3 "http://127.0.0.1:43594/gateway/jav_config.ws").StatusCode -eq 200 } catch { $false }
} 120 "the server's jav_config"

# A gateway or server that was already running keeps the addresses it started with.
$gatewayOpen = @(Get-NetTCPConnection -State Listen -LocalPort 43595 -ErrorAction SilentlyContinue | Where-Object { $_.LocalAddress -notin "127.0.0.1", "::1" }).Count -gt 0
$serverOpen = @(Get-NetTCPConnection -State Listen -LocalPort 43594 -ErrorAction SilentlyContinue | Where-Object { $_.LocalAddress -notin "127.0.0.1", "::1" }).Count -gt 0
if ($publicHost -and -not $gatewayOpen) {
    Write-Warning "Internet play is on, but the gateway that is running only listens on this PC: the friend can't connect. Close the 'tsps gateway' window (Ctrl+C) and run this again."
}
if ($publicHost -and $serverOpen) {
    Write-Warning "Internet play is on, but the server that is running still offers port 43594 to the network. Close the 'tsps server' window (Ctrl+C) and run this again to keep it on this PC."
}
if (-not $publicHost -and $gatewayOpen) {
    Write-Warning "public-host.txt is gone, but the gateway that is running still listens on every interface. Close the 'tsps gateway' window (Ctrl+C) and run this again to make it local."
}

# 4. The RSProx target, with the gateway's login key modulus.
$keyFile = Join-Path $Tsps "runelite-gateway\keys\rsa.txt"
$modulus = ((Get-Content $keyFile) | Where-Object { $_ -like "modulus=*" }) -replace "^modulus=", ""
New-Item -ItemType Directory -Force (Join-Path $Home2 ".rsprox") | Out-Null
$yaml = @"
config:
  - name: tsps
    jav_config_url: http://127.0.0.1:43594/gateway/jav_config.ws
    revision: 243.1
    game_server_port: 43595
    modulus: $modulus
"@
Set-Content -Path (Join-Path $Home2 ".rsprox\proxy-targets.yaml") -Value $yaml -Encoding ascii

# 5. RSProx + RuneLite, with their own home folder.
$env:JAVA_TOOL_OPTIONS = "-Duser.home=$Home2"
$cp = (Join-Path $Here "rsprox\lib\*") + ";" + (Join-Path $Here "launch\classes")
if ($NoLaunch) {
    Write-Host "Setup OK: server, gateway and RSProx target ready (-NoLaunch, nothing opened)."
    return
}
# 6. The TSPS Test Panel plugin (testpanel-plugin), side-loaded. The RuneLite that RSProx patches
# keeps its home in .rlcustom (not .runelite) and runs in developer mode (RSProx passes
# --developer-mode), so it loads every jar in .rlcustom\sideloaded-plugins, once, at start.
$sideload = Join-Path $Home2 ".rlcustom\sideloaded-plugins"
$installed = Join-Path $sideload "tsps-testpanel.jar"
$built = Join-Path $Here "testpanel-plugin\build\libs\tsps-testpanel-1.0.jar"
if ($NoTestPanel) {
    if (Test-Path $installed) { Remove-Item -Force $installed }
} elseif (Test-Path $built) {
    New-Item -ItemType Directory -Force $sideload | Out-Null
    Copy-Item -Force $built $installed
    Write-Host "TSPS Test Panel plugin side-loaded (Ctrl+. in the game opens it)."
} else {
    Write-Host "TSPS Test Panel plugin not built (testpanel-plugin\gradlew.bat build): starting without it."
}

# 7. The TSPS League Tasks plugin (tasktracker-plugin: Tasks Tracker with the server's own task
# list), side-loaded the same way.
$installedTasks = Join-Path $sideload "tsps-tasktracker.jar"
$builtTasks = Join-Path $Here "tasktracker-plugin\build\libs\tsps-tasktracker-1.0.jar"
if ($NoTaskTracker) {
    if (Test-Path $installedTasks) { Remove-Item -Force $installedTasks }
} elseif (Test-Path $builtTasks) {
    New-Item -ItemType Directory -Force $sideload | Out-Null
    Copy-Item -Force $builtTasks $installedTasks
    Write-Host "TSPS League Tasks plugin side-loaded (the task list icon in RuneLite's sidebar)."
} else {
    Write-Host "TSPS League Tasks plugin not built (tasktracker-plugin\gradlew.bat build): starting without it."
}

# 8. The TSPS Companion plugin (companion-plugin: the kill tracker panel and the prestige crest),
# side-loaded the same way. The friend's folder carries the same jar (tsps-runelite-friend\plugins).
$installedCompanion = Join-Path $sideload "tsps-companion.jar"
$builtCompanion = Join-Path $Here "companion-plugin\build\libs\tsps-companion-1.0.jar"
if (Test-Path $builtCompanion) {
    New-Item -ItemType Directory -Force $sideload | Out-Null
    Copy-Item -Force $builtCompanion $installedCompanion
    Write-Host "TSPS Companion plugin side-loaded (the kill tracker icon in RuneLite's sidebar)."
} else {
    Write-Host "TSPS Companion plugin not built (companion-plugin\gradlew.bat build): starting without it."
}

if ($Gui) {
    Write-Host "Opening RSProx. Pick target 'tsps', client RuneLite, then Launch."
    & java -cp $cp net.rsprox.gui.ProxyToolGuiKt
} else {
    Write-Host "Launching RuneLite (first launch downloads RuneLite and the game cache)..."
    & java -cp $cp TspsLaunch tsps
}
Write-Host "RuneLite closed. The server and gateway windows are still running: close them (Ctrl+C) when done."
