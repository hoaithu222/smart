param([string]$ThuMucRa, [string]$Ten)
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

$dong = Get-Content "$goc\thoi-gian.txt" | ForEach-Object { $p = $_ -split ';'; [pscustomobject]@{ ten = $p[0]; ms = [long]$p[1]; loai = $p[2]; buoc = $p[3] } }
$ghep = New-Object Windows.Media.Editing.MediaComposition
$ds = $ghep.Clips
# thoi luong tung khung, roi rut ngan tung doan cho (theo so buoc)
$thoi = New-Object 'long[]' ($dong.Count - 1)
for ($i = 0; $i -lt $dong.Count - 1; $i++) {
    $tran = if ($dong[$i].loai -eq 'k') { 9000 } else { 3200 }
    $thoi[$i] = [Math]::Min($tran, [Math]::Max(300, $dong[$i + 1].ms - $dong[$i].ms))
}
$gioiHan = @{ '1' = 9000; '2' = 14000; '3' = 11000; '4' = 15000; '6' = 4000 }
$i = 0
while ($i -lt $thoi.Count) {
    $j = $i; while ($j + 1 -lt $thoi.Count -and $dong[$j + 1].buoc -eq $dong[$i].buoc) { $j++ }
    $k = "$($dong[$i].buoc)"
    if ($gioiHan.ContainsKey($k) -and $dong[$i].loai -ne 'k') {
        $tong = 0; for ($x = $i; $x -le $j; $x++) { $tong += $thoi[$x] }
        if ($tong -gt $gioiHan[$k]) {
            # giu cac khung dau cho den gan gioi han, bo phan giua, giu khung cuoi
            $cong = 0; for ($x = $i; $x -lt $j; $x++) { if ($cong -ge $gioiHan[$k] - 2000) { $thoi[$x] = 0 } else { $cong += $thoi[$x] } }
            $thoi[$j] = 2000
        }
    }
    $i = $j + 1
}
for ($i = 0; $i -lt $dong.Count - 1; $i++) {
    if ($thoi[$i] -le 0) { continue }
    $ms = $thoi[$i]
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
$hs.Video.Bitrate = 550000
$viec = $ghep.RenderToFileAsync($ra, [Windows.Media.Editing.MediaTrimmingPreference]::Precise, $hs)
$t = $mProg.MakeGenericMethod([Windows.Media.Transcoding.TranscodeFailureReason], [double]).Invoke($null, @($viec))
$null = $t.Wait(-1)
"ket qua ghep: $($t.Result)"
Get-Item (Join-Path $ThuMucRa $Ten) | ForEach-Object { "{0} | {1:N0} byte" -f $_.FullName, $_.Length }
