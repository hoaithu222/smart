# To hinh de soat nhanh: ghep cac khung trong mot thu muc khung\ thanh vai anh lon.
#   .\to-khung.ps1 -Khung <thu muc khung> -Ra <tien to anh ra> [-Cot 4] [-Hang 5] [-Rong 480]
param([string]$Khung, [string]$Ra, [int]$Cot = 4, [int]$Hang = 5, [int]$Rong = 480)
$ErrorActionPreference = 'Stop'
Add-Type -AssemblyName System.Drawing
$tep = @(Get-ChildItem $Khung -Filter *.jpg | Sort-Object Name)
$cao = [int]($Rong * 1032 / 1440)
$moi = $Cot * $Hang
$so = [int][Math]::Ceiling($tep.Count / $moi)
for ($t = 0; $t -lt $so; $t++) {
    $bm = New-Object System.Drawing.Bitmap(($Rong * $Cot), ($cao * $Hang))
    $g = [System.Drawing.Graphics]::FromImage($bm)
    $g.InterpolationMode = 'HighQualityBicubic'
    $g.Clear([System.Drawing.Color]::Magenta)
    for ($i = 0; $i -lt $moi -and ($t * $moi + $i) -lt $tep.Count; $i++) {
        $f = $tep[$t * $moi + $i]
        $a = [System.Drawing.Image]::FromFile($f.FullName)
        $x = ($i % $Cot) * $Rong; $y = [int][Math]::Floor($i / $Cot) * $cao
        $g.DrawImage($a, $x, $y, ($Rong - 4), ($cao - 4))
        $g.FillRectangle([System.Drawing.Brushes]::Black, $x, $y, 52, 18)
        $g.DrawString($f.BaseName.Substring(1), (New-Object System.Drawing.Font('Consolas', 10)), [System.Drawing.Brushes]::Yellow, $x + 2, $y + 1)
        $a.Dispose()
    }
    $g.Dispose()
    $ten = '{0}-{1}.jpg' -f $Ra, ($t + 1)
    $bm.Save($ten, [System.Drawing.Imaging.ImageFormat]::Jpeg); $bm.Dispose()
    $ten
}
