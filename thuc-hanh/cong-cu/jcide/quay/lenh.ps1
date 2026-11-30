param([string]$Viec, [string]$Phan, [string]$Log)
$Host.UI.RawUI.WindowTitle = 'PowerShell - thuc hanh'
[Console]::OutputEncoding = [Text.Encoding]::UTF8
Set-Location (Resolve-Path "$PSScriptRoot\..\..\..").Path
Clear-Host
Write-Host "PS $((Get-Location).Path)> " -NoNewline
Start-Sleep -Milliseconds 700
switch ($Viec) {
    'mo' {
        Write-Host ".\jcide.cmd mo $Phan" -ForegroundColor Yellow
        Start-Sleep -Seconds 2
        & .\jcide.cmd mo $Phan
        Start-Sleep -Seconds 3
    }
    'kiem' {
        Write-Host ".\jcide.cmd kiem $Phan" -ForegroundColor Yellow
        Start-Sleep -Milliseconds 1500
        "`n" | & .\jcide.cmd kiem $Phan | Tee-Object -FilePath $Log
        Start-Sleep -Seconds 10
    }
    'matma' {
        Write-Host ".\kiem-mat-ma.cmd --pcsc" -ForegroundColor Yellow
        Start-Sleep -Milliseconds 1500
        "`n`n`n" | & .\kiem-mat-ma.cmd '--pcsc=JAVACOS Virtual Contact Reader' | Tee-Object -FilePath $Log
        Start-Sleep -Seconds 10
    }
}
