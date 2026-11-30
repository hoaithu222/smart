param([string]$Mp4, [string]$Ra, [int]$So = 6, [string]$Giay = '', [int]$Cot = 3, [int]$Rong = 720)
$ErrorActionPreference = 'Stop'
Add-Type -AssemblyName System.Runtime.WindowsRuntime, System.Drawing
$null = [Windows.Storage.StorageFile, Windows.Storage, ContentType = WindowsRuntime]
$null = [Windows.Media.Editing.MediaComposition, Windows.Media.Editing, ContentType = WindowsRuntime]
$null = [Windows.Media.Editing.MediaClip, Windows.Media.Editing, ContentType = WindowsRuntime]
$null = [Windows.Graphics.Imaging.ImageStream, Windows.Graphics, ContentType = WindowsRuntime]
$mOp = [System.WindowsRuntimeSystemExtensions].GetMethods() | Where-Object { $_.Name -eq 'AsTask' -and $_.GetParameters().Count -eq 1 -and $_.GetParameters()[0].ParameterType.Name -eq 'IAsyncOperation`1' } | Select-Object -First 1
function Cho($op, [Type]$k) { $t = $mOp.MakeGenericMethod($k).Invoke($null, @($op)); $null = $t.Wait(-1); $t.Result }
$tep = Cho ([Windows.Storage.StorageFile]::GetFileFromPathAsync($Mp4)) ([Windows.Storage.StorageFile])
$clip = Cho ([Windows.Media.Editing.MediaClip]::CreateFromFileAsync($tep)) ([Windows.Media.Editing.MediaClip])
$c = New-Object Windows.Media.Editing.MediaComposition
$ds = $c.Clips
$null = [System.Collections.Generic.ICollection[Windows.Media.Editing.MediaClip]].GetMethod('Add').Invoke($ds, [object[]]@($clip))
$dai = $clip.OriginalDuration.TotalSeconds
$moc = if ($Giay) { $Giay -split ',' | ForEach-Object { [double]$_ } } else { 0..($So - 1) | ForEach-Object { ($_ + 0.5) * $dai / $So } }
$cao = [int]($Rong * 1032 / 1440)
$hang = [int][Math]::Ceiling($moc.Count / $Cot)
$to = New-Object System.Drawing.Bitmap(($Rong * $Cot), ($cao * $hang))
$g = [System.Drawing.Graphics]::FromImage($to)
$g.Clear([System.Drawing.Color]::Red)
$i = 0
foreach ($s in $moc) {
    $luong = Cho ($c.GetThumbnailAsync([TimeSpan]::FromSeconds($s), $Rong, $cao, [Windows.Media.Editing.VideoFramePrecision]::NearestFrame)) ([Windows.Graphics.Imaging.ImageStream])
    $net = [System.IO.WindowsRuntimeStreamExtensions]::AsStreamForRead($luong)
    $anh = [System.Drawing.Image]::FromStream($net)
    $x = ($i % $Cot) * $Rong; $y = [int][Math]::Floor($i / $Cot) * $cao
    $g.DrawImage($anh, $x, $y, ($Rong - 4), ($cao - 4))
    $anh.Dispose(); $i++
}
$g.Dispose(); $to.Save($Ra, [System.Drawing.Imaging.ImageFormat]::Jpeg); $to.Dispose()
"thoi luong {0:N0} giay; {1:N1} MB; to hinh: {2}" -f $dai, ((Get-Item $Mp4).Length / 1MB), $Ra
