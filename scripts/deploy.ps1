param(
    [ValidateSet('Backup', 'Deploy', 'RunAndVerify', 'Rollback')][string]$Action,
    [ValidateSet('dev', 'test')][string]$Environment = 'dev',
    [Parameter(Mandatory = $true)][string]$DeployRoot,
    [switch]$SimulateFailure
)
$ErrorActionPreference = 'Stop'
$source = Split-Path $PSScriptRoot -Parent
$root = [IO.Path]::GetFullPath($DeployRoot).TrimEnd('\')
$workspace = [IO.Path]::GetFullPath($source).TrimEnd('\')
if ($root -eq $workspace -or $root.StartsWith($workspace + '\', [StringComparison]::OrdinalIgnoreCase)) {
    throw 'Deployment directory must be outside the source workspace'
}
$current = Join-Path $root 'current'
$jar = Join-Path $source 'target/online-store-1.0-SNAPSHOT.jar'

function Invoke-Smoke([string]$Directory, [string]$ConfigFile, [string]$LogName) {
    Push-Location $Directory
    try {
        $stdout = Join-Path $Directory "$LogName.out.log"
        $stderr = Join-Path $Directory "$LogName.err.log"
        $arguments = '-Dfile.encoding=UTF-8 -Dapp.smoke=true "-Dapp.config=' + $ConfigFile + '" -jar application.jar'
        $process = Start-Process -FilePath (Join-Path $env:JAVA_HOME 'bin/java.exe') -ArgumentList $arguments -WindowStyle Hidden -PassThru -RedirectStandardOutput $stdout -RedirectStandardError $stderr
        # Windows PowerShell 5.1 needs an open handle to retain ExitCode after exit.
        $processHandle = $process.Handle
        if (-not $process.WaitForExit(30000)) {
            $process.Kill()
            throw 'Smoke scenario timed out after 30 seconds'
        }
        $process.WaitForExit()
        Get-Content -LiteralPath $stdout
        Get-Content -LiteralPath $stderr
        if ($process.ExitCode -ne 0) { throw "Java exited with code $($process.ExitCode)" }
        if (-not (Select-String -LiteralPath $stdout -SimpleMatch "SMOKE_OK environment=$Environment ")) {
            throw 'Smoke success marker missing or incorrect environment'
        }
    } finally { Pop-Location }
}

function Restore-Previous {
    $previous = (Get-Content -LiteralPath (Join-Path $root 'previous.txt') -Raw).Trim()
    if ($previous) {
        Copy-Item -LiteralPath (Join-Path $previous 'application.jar') -Destination (Join-Path $current 'application.jar') -Force
        foreach ($name in @('dev', 'test')) {
            Copy-Item -LiteralPath (Join-Path $previous "config/$name.properties") -Destination (Join-Path $current "config/$name.properties") -Force
        }
        Invoke-Smoke $current "config/$Environment.properties" 'rollback'
        Set-Content -LiteralPath (Join-Path $current 'status.txt') -Value 'verified'
        Write-Output 'ROLLBACK_OK: previous JAR and configuration restored and verified'
    } else {
        Write-Output 'No previous release exists; deployment is unsuccessful'
    }
}

switch ($Action) {
    'Rollback' { Restore-Previous }
    'Backup' {
        if (-not (Test-Path -LiteralPath $jar)) { throw "Missing artifact: $jar" }
        New-Item -ItemType Directory -Force -Path $root | Out-Null
        $statusFile = Join-Path $current 'status.txt'
        if ((Test-Path -LiteralPath $statusFile) -and
                (Get-Content -LiteralPath $statusFile -Raw).Trim() -eq 'verified') {
            # Keep each backup: a failed first deployment cannot revive a stale backup.
            $backup = Join-Path $root ('backup-' + [guid]::NewGuid().ToString('N'))
            Copy-Item -LiteralPath $current -Destination $backup -Recurse
            Set-Content -LiteralPath (Join-Path $root 'previous.txt') -Value $backup
        } else {
            Set-Content -LiteralPath (Join-Path $root 'previous.txt') -Value ''
        }
    }
    'Deploy' {
        try {
            New-Item -ItemType Directory -Force -Path (Join-Path $current 'config') | Out-Null
            Set-Content -LiteralPath (Join-Path $current 'status.txt') -Value 'pending'
            Copy-Item -LiteralPath $jar -Destination (Join-Path $current 'application.jar') -Force
            foreach ($name in @('dev', 'test')) {
                Copy-Item -LiteralPath (Join-Path $source "config/$name.properties") -Destination (Join-Path $current "config/$name.properties") -Force
            }
            Write-Output "DEPLOYED sha256=$((Get-FileHash (Join-Path $current 'application.jar')).Hash)"
        } catch {
            $failure = $_
            Restore-Previous
            throw $failure
        }
    }
    'RunAndVerify' {
        try {
            $configFile = "config/$Environment.properties"
            if ($SimulateFailure) { $configFile = 'config/intentionally-missing.properties' }
            Invoke-Smoke $current $configFile 'smoke'
            Set-Content -LiteralPath (Join-Path $current 'status.txt') -Value 'verified'
        } catch {
            $failure = $_
            Restore-Previous
            throw $failure
        }
    }
}
