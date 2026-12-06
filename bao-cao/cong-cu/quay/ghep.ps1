# Ghep cac khung hinh (thu muc khung\, thoi-gian.txt) thanh MP4 bang Windows.Media.Editing.
# Thoi luong moi khung = khoang cach toi khung sau, bi chan tren: 3500 ms (khung thuong), 8000 ms (khung giu lau, chu thich bat dau bang *).
param([string]$ThuMucRa, [string]$Ten, [int]$TranThuong = 3500, [int]$TranLau = 8000, [int]$Bitrate = 550000, [switch]$KhongTieng, [int]$Fps = 0)
$ErrorActionPreference = 'Stop'
$goc = $PSScriptRoot
Add-Type -AssemblyName System.Runtime.WindowsRuntime
$null = [Windows.Storage.StorageFile, Windows.Storage, ContentType = WindowsRuntime]
$null = [Windows.Storage.StorageFolder, Windows.Storage, ContentType = WindowsRuntime]
$null = [Windows.Media.Editing.MediaComposition, Windows.Media.Editing, ContentType = WindowsRuntime]
$null = [Windows.Media.Editing.MediaClip, Windows.Media.Editing, ContentType = WindowsRuntime]
$null = [Windows.Media.MediaProperties.MediaEncodingProfile, Windows.Media.MediaProperties, ContentType = WindowsRuntime]
$null = [Windows.Media.Transcoding.TranscodeFailureReason, Windows.Media.Transcoding, ContentType = WindowsRuntime]
$ext = [System.WindowsRuntimeSystemExtensions].GetMethods() | Where-Object { $_.Name -eq 'AsTask' -and $_.GetParameters().Count -eq 1 }
$mOp = $ext | Where-Object { $_.GetParameters()[0].ParameterType.Name -eq 'IAsyncOperation`1' } | Select-Object -First 1
$mProg = $ext | Where-Object { $_.GetParameters()[0].ParameterType.Name -eq 'IAsyncOperationWithProgress`2' } | Select-Object -First 1
function Wait-Op($op, [Type]$kieu) { $t = $mOp.MakeGenericMethod($kieu).Invoke($null, @($op)); $null = $t.Wait(-1); $t.Result }

$dong = Get-Content "$goc\thoi-gian.txt" | ForEach-Object { $p = $_ -split ';'; [pscustomobject]@{ ten = $p[0]; ms = [long]$p[1]; loai = $p[2] } }
$ghep = New-Object Windows.Media.Editing.MediaComposition
$ds = $ghep.Clips
for ($i = 0; $i -lt $dong.Count - 1; $i++) {
    $tran = if ($dong[$i].loai -eq 'k') { $TranLau } else { $TranThuong }
    $ms = [Math]::Min($tran, [Math]::Max(300, $dong[$i + 1].ms - $dong[$i].ms))
    $tep = Wait-Op ([Windows.Storage.StorageFile]::GetFileFromPathAsync("$goc\khung\$($dong[$i].ten)")) ([Windows.Storage.StorageFile])
    $doan = Wait-Op ([Windows.Media.Editing.MediaClip]::CreateFromImageFileAsync($tep, [TimeSpan]::FromMilliseconds($ms))) ([Windows.Media.Editing.MediaClip])
    $null = [System.Collections.Generic.ICollection[Windows.Media.Editing.MediaClip]].GetMethod('Add').Invoke($ds, [object[]]@($doan))
}
"so doan: $([System.Collections.Generic.ICollection[Windows.Media.Editing.MediaClip]].GetProperty('Count').GetValue($ds)); dai: $($ghep.Duration)"
New-Item -ItemType Directory -Force $ThuMucRa | Out-Null
$thu = Wait-Op ([Windows.Storage.StorageFolder]::GetFolderFromPathAsync($ThuMucRa)) ([Windows.Storage.StorageFolder])
$ra = Wait-Op ($thu.CreateFileAsync($Ten, [Windows.Storage.CreationCollisionOption]::ReplaceExisting)) ([Windows.Storage.StorageFile])
$hs = [Windows.Media.MediaProperties.MediaEncodingProfile]::CreateMp4([Windows.Media.MediaProperties.VideoEncodingQuality]::HD1080p)
$hs.Video.Width = 1440
$hs.Video.Height = 1032
$hs.Video.Bitrate = $Bitrate
# video chu thich khong co tieng: bo ranh am thanh (AAC im lang chiem ~190 kbps)
if ($KhongTieng) { $hs.Audio = $null }
if ($Fps) { $hs.Video.FrameRate.Numerator = $Fps; $hs.Video.FrameRate.Denominator = 1 }
$viec = $ghep.RenderToFileAsync($ra, [Windows.Media.Editing.MediaTrimmingPreference]::Precise, $hs)
$t = $mProg.MakeGenericMethod([Windows.Media.Transcoding.TranscodeFailureReason], [double]).Invoke($null, @($viec))
$null = $t.Wait(-1)
"ket qua ghep: $($t.Result)"
Get-Item (Join-Path $ThuMucRa $Ten) | ForEach-Object { "{0} | {1:N0} byte" -f $_.FullName, $_.Length }
