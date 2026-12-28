# Windows, Node 24, Ollama. Run from a reviewed checkout, only on loopback.
param([string]$LabRoot = "$env:LOCALAPPDATA\DalveterLab\CompactContext-v1")
$ErrorActionPreference = 'Stop'
$node = "$LabRoot\node-v24.24.0-win-x64\node.exe"
$ollama = "$LabRoot\ollama\ollama.exe"
if (!(Test-Path $node) -or !(Test-Path $ollama)) { throw 'Tools unavailable' }
if (!(Test-Path "$PSScriptRoot\..\..\app\src\main\assets\knowledge\catalog-v1.json")) { throw 'Use repository checkout' }
if (!$env:DALVETER_DEVICES) { throw 'No approved test devices' }
if (Get-Process tuna -ErrorAction SilentlyContinue) { throw 'Tuna must be off for the local test' }
$env:DALVETER_GUESTS = '0'
Remove-Item Env:DALVETER_R59_INDEX -ErrorAction SilentlyContinue
$env:DALVETER_REPLAY_DB = "$LabRoot\r59-replay.sqlite"
$env:OLLAMA_HOST = '127.0.0.1:11449'
$env:OLLAMA_MODELS = "$LabRoot\models"
$env:OLLAMA_NO_CLOUD = '1'
$env:OLLAMA_NUM_PARALLEL = '1'
$env:CUDA_VISIBLE_DEVICES = '-1'
$failures=0
while ($failures -lt 3) {
    $failures++
    $model=$null
    $api=$null
    try {
        $model=Start-Process $ollama -ArgumentList 'serve' -WindowStyle Hidden -PassThru
        Start-Sleep 5
        if ($model.HasExited) { throw 'Ollama start failed' }
        $models=(Invoke-RestMethod 'http://127.0.0.1:11449/api/tags' -TimeoutSec 5).models
        if (!($models.name -contains 'qwen2.5:1.5b')) { throw 'Missing Qwen model' }
        $api=Start-Process $node -WorkingDirectory $PSScriptRoot -ArgumentList 'lab.cjs' -WindowStyle Hidden -PassThru
        while (!$api.HasExited -and !$model.HasExited) { Start-Sleep 3 }
    } catch {
        Write-Warning 'Local test process failed. Retry within restart budget.'
    } finally {
        foreach ($child in @($api,$model)) {
            if ($child -and !$child.HasExited) { Stop-Process -Id $child.Id; $child.WaitForExit() }
        }
    }
    Start-Sleep ($failures * 5)
}
throw 'Restart budget exhausted'
