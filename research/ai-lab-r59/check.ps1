$ErrorActionPreference='Stop'
$d=Join-Path $env:LOCALAPPDATA 'DalveterLab\CompactContext-v1'
$env:Path="$d\node-v24.24.0-win-x64;$env:Path"
Set-Location $d
node context-test.cjs
if($LASTEXITCODE){throw 'MCP'}
if((Get-ScheduledTask -TaskName DALVETER-Online-Qwen).State -ne 'Disabled'){throw 'public task not disabled'}
$env:OLLAMA_HOST='127.0.0.1:11449'
$env:OLLAMA_MODELS="$d\models"
$env:OLLAMA_NO_CLOUD='1'
$env:CUDA_VISIBLE_DEVICES='-1'
$env:OLLAMA_NUM_PARALLEL='1'
$p=Start-Process "$d\ollama\ollama.exe" -ArgumentList serve -PassThru -WindowStyle Hidden -RedirectStandardError "$d\lab-start.log"
try{
Start-Sleep 5
if($p.HasExited){throw 'start'}
(Invoke-RestMethod 'http://127.0.0.1:11449/api/version').version
node bench.cjs --live
if($LASTEXITCODE){throw 'bench'}
}finally{if(!$p.HasExited){Stop-Process -Id $p.Id}}