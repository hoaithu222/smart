# Ghep nhieu video MP4 thanh mot, chen the tieu de truoc moi doan (Windows.Media.Editing).
# Dung: .\ghep-tong.ps1 -Ten bao-cao-day-du -Nguon cau-hinh,lan1,lan2,lan3 [-Bitrate 300000] [-Rong 1280] [-Cao 918]
#   Nguon: ten tep (khong duoi .mp4) trong ..\..\video ; ket qua: ..\..\video\<Ten>.mp4
param(
    [string]$Ten = 'bao-cao-day-du',
    [string[]]$Nguon = @('cau-hinh', 'lan1', 'lan2', 'lan3'),
    [int]$Bitrate = 300000,
    [int]$Rong = 1280,
    [int]$Cao = 918,
    [double]$GiayThe = 4
)
$ErrorActionPreference = 'Stop'
$goc = (Resolve-Path "$PSScriptRoot\..\..").Path
$vd = "$goc\video"
$tieuDe = @{
    'cau-hinh' = @('Phần 0: Cài đặt và cấu hình', 'JCIDE 7.3 · SQL Server · phần mềm máy tính · kiểm tra môi trường')
    'lan1'     = @('Lần 1: Giao diện, PIN, lưu thông tin lên thẻ', 'Phát hành, kiểm PIN, đổi PIN, khóa 3 lần sai, mở khóa bằng PUK')
    'lan2'     = @('Lần 2: Mã hóa AES, xác thực RSA', 'Khóa công khai, challenge–response, biên nhận có chữ ký, thẻ giả bị chặn')
    'lan3'     = @('Lần 3: Phần mềm + CSDL, đủ chức năng', 'Ví, điểm danh, đối soát CSDL, khóa thẻ, thống kê, giao diện tối')
}
Add-Type -AssemblyName System.Runtime.WindowsRuntime, System.Drawing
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

$tmp = Join-Path $env:TEMP 'the-tieu-de'
New-Item -ItemType Directory -Force $tmp | Out-Null
function New-The($ten, $d1, $d2) {
    $bm = New-Object System.Drawing.Bitmap 1440, 1032
    $g = [System.Drawing.Graphics]::FromImage($bm)
    $g.Clear([System.Drawing.Color]::FromArgb(20, 30, 60))
    $g.TextRenderingHint = 'AntiAliasGridFit'
    $f1 = New-Object System.Drawing.Font('Segoe UI', 54, [System.Drawing.FontStyle]::Bold, [System.Drawing.GraphicsUnit]::Pixel)
    $f2 = New-Object System.Drawing.Font('Segoe UI', 30, [System.Drawing.FontStyle]::Regular, [System.Drawing.GraphicsUnit]::Pixel)
    $f3 = New-Object System.Drawing.Font('Segoe UI', 26, [System.Drawing.FontStyle]::Regular, [System.Drawing.GraphicsUnit]::Pixel)
    $fmt = New-Object System.Drawing.StringFormat; $fmt.Alignment = 'Center'; $fmt.LineAlignment = 'Center'
    $g.DrawString($d1, $f1, [System.Drawing.Brushes]::White, (New-Object System.Drawing.RectangleF(60, 340, 1320, 160)), $fmt)
    $g.DrawString($d2, $f2, (New-Object System.Drawing.SolidBrush([System.Drawing.Color]::FromArgb(190, 205, 235))), (New-Object System.Drawing.RectangleF(60, 520, 1320, 120)), $fmt)
    $g.DrawString('Thẻ sinh viên sử dụng Smart Card  ·  Nhóm 1  ·  L02', $f3, (New-Object System.Drawing.SolidBrush([System.Drawing.Color]::FromArgb(140, 160, 200))), (New-Object System.Drawing.RectangleF(60, 900, 1320, 60)), $fmt)
    $g.Dispose()
    $p = "$tmp\$ten.png"; $bm.Save($p, [System.Drawing.Imaging.ImageFormat]::Png); $bm.Dispose(); return $p
}
$ghep = New-Object Windows.Media.Editing.MediaComposition
$ds = $ghep.Clips
$add = [System.Collections.Generic.ICollection[Windows.Media.Editing.MediaClip]].GetMethod('Add')
foreach ($n in $Nguon) {
    $t = $tieuDe[$n]; if (-not $t) { $t = @($n, '') }
    $png = New-The $n $t[0] $t[1]
    $tep = Wait-Op ([Windows.Storage.StorageFile]::GetFileFromPathAsync($png)) ([Windows.Storage.StorageFile])
    $null = $add.Invoke($ds, [object[]]@((Wait-Op ([Windows.Media.Editing.MediaClip]::CreateFromImageFileAsync($tep, [TimeSpan]::FromSeconds($GiayThe))) ([Windows.Media.Editing.MediaClip]))))
    $mp4 = Wait-Op ([Windows.Storage.StorageFile]::GetFileFromPathAsync("$vd\$n.mp4")) ([Windows.Storage.StorageFile])
    $null = $add.Invoke($ds, [object[]]@((Wait-Op ([Windows.Media.Editing.MediaClip]::CreateFromFileAsync($mp4)) ([Windows.Media.Editing.MediaClip]))))
}
"so doan: $([System.Collections.Generic.ICollection[Windows.Media.Editing.MediaClip]].GetProperty('Count').GetValue($ds)); dai: $($ghep.Duration)"
$thu = Wait-Op ([Windows.Storage.StorageFolder]::GetFolderFromPathAsync($vd)) ([Windows.Storage.StorageFolder])
$ra = Wait-Op ($thu.CreateFileAsync("$Ten.mp4", [Windows.Storage.CreationCollisionOption]::ReplaceExisting)) ([Windows.Storage.StorageFile])
$hs = [Windows.Media.MediaProperties.MediaEncodingProfile]::CreateMp4([Windows.Media.MediaProperties.VideoEncodingQuality]::HD720p)
$hs.Video.Width = $Rong
$hs.Video.Height = $Cao
$hs.Video.Bitrate = $Bitrate
$viec = $ghep.RenderToFileAsync($ra, [Windows.Media.Editing.MediaTrimmingPreference]::Fast, $hs)
$tk = $mProg.MakeGenericMethod([Windows.Media.Transcoding.TranscodeFailureReason], [double]).Invoke($null, @($viec))
$null = $tk.Wait(-1)
"ket qua ghep: $($tk.Result)"
Get-Item "$vd\$Ten.mp4" | ForEach-Object { "{0} | {1:N1} MB" -f $_.FullName, ($_.Length / 1MB) }
Remove-Item -Recurse -Force $tmp -ErrorAction SilentlyContinue
