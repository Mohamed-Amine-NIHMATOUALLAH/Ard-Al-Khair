#Requires -Version 5.1
function ConvertTo-NativeArgument {
    param([AllowEmptyString()][string]$Argument)

    if ($Argument.Length -gt 0 -and $Argument -notmatch '[\s"]') { return $Argument }
    $escaped = [regex]::Replace($Argument, '(\\*)"', '$1$1\"')
    $escaped = [regex]::Replace($escaped, '(\\+)$', '$1$1')
    return '"' + $escaped + '"'
}

function Invoke-ValidationNative {
    param(
        [Parameter(Mandatory = $true)][string]$FileName,
        [string[]]$NativeArguments = @(),
        [AllowEmptyString()][string]$StandardInput
    )

    $startInfo = New-Object System.Diagnostics.ProcessStartInfo
    $startInfo.FileName = $FileName
    $startInfo.Arguments = (($NativeArguments | ForEach-Object { ConvertTo-NativeArgument $_ }) -join ' ')
    $startInfo.WorkingDirectory = (Get-Location).ProviderPath
    $startInfo.UseShellExecute = $false
    $startInfo.CreateNoWindow = $true
    $startInfo.RedirectStandardOutput = $true
    $startInfo.RedirectStandardError = $true
    $startInfo.RedirectStandardInput = $PSBoundParameters.ContainsKey('StandardInput')

    $process = New-Object System.Diagnostics.Process
    $process.StartInfo = $startInfo
    $inputFailure = $false
    try {
        try {
            if (!$process.Start()) { throw 'Process start failed.' }
        } catch {
            throw 'Impossible de demarrer le programme natif de validation.'
        }
        $stdout = $process.StandardOutput.ReadToEndAsync()
        $stderr = $process.StandardError.ReadToEndAsync()
        if ($startInfo.RedirectStandardInput) {
            try {
                $process.StandardInput.Write($StandardInput)
            } catch {
                $inputFailure = $true
            } finally {
                try { $process.StandardInput.Close() } catch { $inputFailure = $true }
            }
        }
        $process.WaitForExit()
        $exitCode = $process.ExitCode
        if ($inputFailure -and $exitCode -eq 0) {
            throw 'Echec de transmission de l entree au programme natif.'
        }
        return [pscustomobject]@{
            ExitCode = $exitCode
            Stdout = $stdout.GetAwaiter().GetResult()
            Stderr = $stderr.GetAwaiter().GetResult()
        }
    } finally {
        $process.Dispose()
    }
}

function Get-ValidationNativeDiagnostic {
    param([string]$Stdout, [string]$Stderr)

    $captured = $Stderr + [Environment]::NewLine + $Stdout
    $rules = [ordered]@{
        'permission denied while trying to connect|dockerDesktopLinuxEngine.*access is denied' = 'Acces au moteur Docker refuse.'
        'cannot connect to the docker daemon|error during connect' = 'Connexion au moteur Docker impossible.'
        'port is already allocated|address already in use|ports are not available' = 'Port local deja utilise.'
        'no such host|temporary failure in name resolution|could not resolve' = 'Resolution DNS impossible.'
        'pull access denied|unauthorized|authentication required' = 'Acces a l image ou au registre refuse.'
        'context deadline exceeded|timed out|timeout waiting' = 'Delai d attente depasse.'
        'unhealthy|dependency failed to start' = 'Un conteneur ou une dependance ne satisfait pas son controle de sante.'
        'manifest unknown|not found: manifest' = 'Manifeste d image introuvable.'
        'could not find a valid docker environment' = 'Testcontainers ne trouve aucun moteur Docker utilisable.'
        'compilation error' = 'Compilation Maven en echec.'
        'there are test failures' = 'Maven signale au moins un test en echec.'
        'application run failed|bean creation exception|failed to start bean' = 'Demarrage Spring en echec; consulter les journaux filtres du conteneur.'
        'flyway|migration|validate failed|schema.*does not match' = 'Migration ou validation de schema Flyway en echec.'
        'connection refused|connect timed out|unable to acquire jdbc connection' = 'Connexion a une dependance indisponible.'
        'relation .* does not exist|column .* does not exist' = 'Schema PostgreSQL incomplet ou migration non appliquee.'
        'access denied|permission denied' = 'Acces refuse par le systeme ou une dependance.'
    }
    foreach ($pattern in $rules.Keys) {
        if ($captured -match $pattern) { return $rules[$pattern] }
    }
    return 'Sortie non affichee faute de diagnostic reconnu sans donnees sensibles.'
}

function Assert-ValidationNativeSuccess {
    param([string]$Label, $Result)
    if ($Result.ExitCode -ne 0) {
        $diagnostic = Get-ValidationNativeDiagnostic -Stdout $Result.Stdout -Stderr $Result.Stderr
        throw "$Label : FAIL (code $($Result.ExitCode)). $diagnostic"
    }
}
