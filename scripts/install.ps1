<#
.SYNOPSIS
    Starts the mock server, boots an emulator if none is running, installs the debug app and sets
    the emulator up so the app shows offers near a chosen city.

.EXAMPLE
    .\scripts\install.ps1                          # Toronto, port 8080
.EXAMPLE
    .\scripts\install.ps1 -City vancouver
.EXAMPLE
    .\scripts\install.ps1 -Lat 45.50 -Lng -73.57
.EXAMPLE
    .\scripts\install.ps1 -Avd Pixel_9_API_37 -Port 9090
.EXAMPLE
    .\scripts\install.ps1 -SetLocation -City montreal   # just move the device and reopen the app
.EXAMPLE
    .\scripts\install.ps1 -Stop                    # stop the mock server (and the emulator, if this script booted it)

.NOTES
    Windows PowerShell 5.1 or PowerShell 7. If scripts are blocked on your machine, run it as
    powershell -ExecutionPolicy Bypass -File scripts\install.ps1
#>
[CmdletBinding()]
param(
    [ValidateSet('toronto', 'vancouver', 'montreal', 'mountain-view')]
    [string]$City = 'toronto',
    # Strings, not doubles, so a locale that writes 45,5 can't change what reaches adb.
    [string]$Lat,
    [string]$Lng,
    [string]$Avd,
    [int]$Port = 8080,
    [switch]$SetLocation,
    [switch]$Stop
)

$ErrorActionPreference = 'Stop'
$Root = Split-Path -Parent $PSScriptRoot
$StateDir = Join-Path $Root 'build\install'
$Package = 'com.check.coupon'
# Not shared with install.sh: Git Bash pids and Windows pids are different things.
$ServerPidFile = Join-Path $StateDir 'mock-server-ps.pid'
$EmulatorSerialFile = Join-Path $StateDir 'emulator.serial'

function Write-Step([string]$Message) { Write-Host "==> $Message" -ForegroundColor Cyan }
function Stop-WithError([string]$Message) { Write-Host "Error: $Message" -ForegroundColor Red; exit 1 }

# --- Locations ------------------------------------------------------------------------------------

$cities = @{
    'toronto'       = @('43.6532', '-79.3832')
    'vancouver'     = @('49.2827', '-123.1207')
    'montreal'      = @('45.5019', '-73.5674')
    'mountain-view' = @('37.4220', '-122.0841')
}
if ($Lat -or $Lng) {
    if (-not ($Lat -and $Lng)) { Stop-WithError '-Lat and -Lng go together' }
    $invariant = [Globalization.CultureInfo]::InvariantCulture
    $parsed = 0.0
    foreach ($value in @($Lat, $Lng)) {
        if (-not [double]::TryParse($value, [Globalization.NumberStyles]::Float, $invariant, [ref]$parsed)) {
            Stop-WithError "'$value' isn't a number. Use a dot for decimals, e.g. 45.50"
        }
    }
} else {
    $Lat, $Lng = $cities[$City]
}

# --- Android SDK ----------------------------------------------------------------------------------

function Find-Sdk {
    $dir = $env:ANDROID_HOME
    if (-not $dir) { $dir = $env:ANDROID_SDK_ROOT }
    $localProperties = Join-Path $Root 'local.properties'
    if (-not $dir -and (Test-Path $localProperties)) {
        $line = Select-String -Path $localProperties -Pattern '^sdk\.dir=(.*)$' | Select-Object -First 1
        if ($line) { $dir = $line.Matches[0].Groups[1].Value -replace '\\:', ':' -replace '\\\\', '\' }
    }
    if (-not $dir -or -not (Test-Path $dir)) { Stop-WithError 'Android SDK not found. Set ANDROID_HOME.' }
    return $dir
}

$Sdk = Find-Sdk
$Adb = Join-Path $Sdk 'platform-tools\adb.exe'
if (-not (Test-Path $Adb)) {
    $onPath = Get-Command adb -ErrorAction SilentlyContinue
    if (-not $onPath) { Stop-WithError "adb not found in $Sdk\platform-tools" }
    $Adb = $onPath.Source
}

# Windows PowerShell 5.1 turns a native program's stderr into errors once it's redirected, so adb
# runs with errors relaxed and its stderr dropped. Callers check the output or $LASTEXITCODE.
function Invoke-Adb {
    $previous = $ErrorActionPreference
    $ErrorActionPreference = 'Continue'
    try { & $script:Adb @args 2>$null } finally { $ErrorActionPreference = $previous }
}

# sdkmanager can leave the current emulator in a folder like emulator-2; take the newest one.
function Find-Emulator {
    $best = $null
    $bestVersion = [version]'0.0'
    foreach ($dir in Get-ChildItem -Path $Sdk -Directory -Filter 'emulator*') {
        $exe = Join-Path $dir.FullName 'emulator.exe'
        if (-not (Test-Path $exe)) { continue }
        $version = [version]'0.0'
        $props = Join-Path $dir.FullName 'source.properties'
        if (Test-Path $props) {
            $line = Select-String -Path $props -Pattern '^Pkg\.Revision=([\d.]+)' | Select-Object -First 1
            if ($line) { $version = [version]$line.Matches[0].Groups[1].Value }
        }
        if (-not $best -or $version -gt $bestVersion) { $best = $exe; $bestVersion = $version }
    }
    return $best
}

function Get-RunningEmulator {
    foreach ($line in (Invoke-Adb devices)) {
        if ($line -match '^(emulator-\d+)\s+device$') { return $Matches[1] }
    }
    return $null
}

# --- Stop -----------------------------------------------------------------------------------------

function Stop-All {
    if (Test-Path $ServerPidFile) {
        $serverPid = (Get-Content $ServerPidFile -Raw).Trim()
        # The launcher is a .bat that starts java.exe, so take down the whole process tree.
        & taskkill.exe /PID $serverPid /T /F *> $null
        if ($LASTEXITCODE -eq 0) { Write-Step "Stopped mock server (pid $serverPid)" }
        Remove-Item $ServerPidFile
    } else {
        Write-Step 'No mock server started by this script'
    }
    if ((Invoke-Adb get-state) -match 'device') {
        foreach ($provider in 'gps', 'network') {
            Invoke-Adb shell cmd location providers remove-test-provider $provider | Out-Null
        }
    }
    if (Test-Path $EmulatorSerialFile) {
        $serial = (Get-Content $EmulatorSerialFile -Raw).Trim()
        Invoke-Adb -s $serial emu kill | Out-Null
        Write-Step "Stopped emulator $serial"
        Remove-Item $EmulatorSerialFile
    }
}

# The emulator's console `geo fix` doesn't reach the GPS stack on recent system images, so the
# location is injected through test providers instead. Fused Location reads them like real ones.
function Set-DeviceLocation {
    Invoke-Adb shell cmd location set-location-enabled true | Out-Null
    Invoke-Adb shell appops set com.android.shell android:mock_location allow | Out-Null
    foreach ($provider in 'gps', 'network') {
        Invoke-Adb shell cmd location providers add-test-provider $provider | Out-Null
        Invoke-Adb shell cmd location providers set-test-provider-enabled $provider true | Out-Null
        Invoke-Adb shell cmd location providers set-test-provider-location $provider --location "$Lat,$Lng" --accuracy 20 | Out-Null
    }
    Invoke-Adb emu geo fix $Lng $Lat | Out-Null   # also move the emulator's own GPS (longitude first)
}

function Restart-App {
    Invoke-Adb shell am force-stop $Package | Out-Null
    Invoke-Adb shell am start -n "$Package/.MainActivity" | Out-Null
}

# Start-Process with -RedirectStandardOutput hands the child every inheritable handle, including
# this script's own stdout. Whatever ran the script (a CI step, an editor task) would then wait for
# the server or emulator to exit. ShellExecute inherits nothing, so redirect inside cmd instead.
function Start-Background([string]$Exe, [string]$Arguments, [string]$Log) {
    $command = '/c ""{0}" {1} > "{2}" 2>&1"' -f $Exe, $Arguments, $Log
    return Start-Process -FilePath 'cmd.exe' -ArgumentList $command -WindowStyle Hidden -PassThru
}

function Invoke-Gradle {
    Push-Location $Root
    try { & (Join-Path $Root 'gradlew.bat') -q @args } finally { Pop-Location }
    if ($LASTEXITCODE -ne 0) { Stop-WithError "Gradle failed: $($args -join ' ')" }
}

if ($Stop) { Stop-All; exit 0 }

if ($SetLocation) {
    Write-Step "Moving the device to $Lat, $Lng"
    Set-DeviceLocation
    Restart-App
    exit 0
}

New-Item -ItemType Directory -Force -Path $StateDir | Out-Null
if (-not $env:JAVA_HOME -and -not (Get-Command java -ErrorAction SilentlyContinue)) {
    Stop-WithError 'Java not found. Install JDK 17 or newer.'
}

# --- 1. Mock server -------------------------------------------------------------------------------

function Test-Server {
    try {
        Invoke-WebRequest -Uri "http://localhost:$Port/health" -UseBasicParsing -TimeoutSec 2 | Out-Null
        return $true
    } catch {
        return $false
    }
}

if (Test-Server) {
    Write-Step "Mock server already running on port $Port"
} else {
    Write-Step 'Building the mock server'
    Invoke-Gradle ':mock-server:installDist'
    $bin = Join-Path $Root 'mock-server\build\install\mock-server\bin\mock-server.bat'
    Write-Step "Starting the mock server on port $Port (log: build\install\mock-server.log)"
    $server = Start-Background -Exe $bin -Arguments "--port $Port" -Log (Join-Path $StateDir 'mock-server.log')
    Set-Content -Path $ServerPidFile -Value $server.Id -Encoding ascii
    for ($i = 0; $i -lt 60 -and -not (Test-Server); $i++) { Start-Sleep -Seconds 1 }
    if (-not (Test-Server)) { Stop-WithError "Mock server didn't start. See build\install\mock-server.log" }
}

# --- 2. Emulator ----------------------------------------------------------------------------------

$serial = $env:ANDROID_SERIAL
if (-not $serial) { $serial = Get-RunningEmulator }
if ($serial) {
    Write-Step "Using running emulator $serial"
} else {
    $emulator = Find-Emulator
    if (-not $emulator) { Stop-WithError "No emulator in $Sdk. Install it with: sdkmanager emulator" }
    if (-not $Avd) {
        $Avd = & $emulator -list-avds 2>$null | Where-Object { $_ -and $_ -notmatch '^INFO' } | Select-Object -First 1
        if (-not $Avd) { Stop-WithError "No emulator (AVD) found. Create one in Android Studio's Device Manager, or pass -Avd." }
    }
    Write-Step "Booting emulator '$Avd'"
    # Its console stays hidden; the emulator window itself still opens.
    Start-Background -Exe $emulator -Arguments "-avd $Avd -no-snapshot-save -no-boot-anim" `
        -Log (Join-Path $StateDir 'emulator.log') | Out-Null
    Invoke-Adb wait-for-device | Out-Null
    $serial = Get-RunningEmulator
    if (-not $serial) { Start-Sleep -Seconds 5; $serial = Get-RunningEmulator }
    if (-not $serial) { Stop-WithError "Emulator didn't come up. See build\install\emulator.log" }
    Set-Content -Path $EmulatorSerialFile -Value $serial -Encoding ascii

    Write-Host -NoNewline '    waiting for boot'
    $booted = $false
    for ($i = 0; $i -lt 150; $i++) {
        if ((Invoke-Adb -s $serial shell getprop sys.boot_completed) -match '1') { $booted = $true; break }
        Write-Host -NoNewline '.'
        Start-Sleep -Seconds 2
    }
    Write-Host ''
    if (-not $booted) { Stop-WithError "Emulator didn't finish booting" }
    # boot_completed fires before the launcher is up; launching the app too early on a cold boot
    # tends to trip "System UI isn't responding".
    for ($i = 0; $i -lt 30; $i++) {
        if ((Invoke-Adb -s $serial shell dumpsys window) -match 'mCurrentFocus.*[Ll]auncher') { break }
        Start-Sleep -Seconds 2
    }
}
$env:ANDROID_SERIAL = $serial
$sdkInt = [int]((Invoke-Adb shell getprop ro.build.version.sdk) | Select-Object -First 1)

# --- 3. App ---------------------------------------------------------------------------------------

Write-Step 'Building and installing the debug app'
Invoke-Gradle ':app:installDebug' "-Pcoupon.debugBaseUrl=http://10.0.2.2:$Port/"

# --- 4. Device setup ------------------------------------------------------------------------------

Write-Step 'Granting permissions'
Invoke-Adb shell pm grant $Package android.permission.ACCESS_FINE_LOCATION | Out-Null
Invoke-Adb shell pm grant $Package android.permission.ACCESS_COARSE_LOCATION | Out-Null
if ($sdkInt -ge 37) {
    # Android 17 blocks private addresses like 10.0.2.2 without this.
    Invoke-Adb shell pm grant $Package android.permission.ACCESS_LOCAL_NETWORK | Out-Null
}

Write-Step "Turning on location and moving the device to $Lat, $Lng"
Set-DeviceLocation

Write-Step 'Launching the app'
Restart-App

Write-Host @"

Done. The app on $serial should list offers near $Lat, $Lng.

  Offers near a point:  curl.exe "http://localhost:$Port/c51/coupons.php?lat=$Lat&lng=$Lng"
  Move the device:      .\scripts\install.ps1 -SetLocation -City vancouver
  Server scenarios:     curl.exe -X POST http://localhost:$Port/_mock/scenario/error
  Stop everything:      .\scripts\install.ps1 -Stop
"@
