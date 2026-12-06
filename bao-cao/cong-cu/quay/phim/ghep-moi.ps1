# Ghep cac phan da dung (chay.ps1 pcsc) thanh video MP4 danh so trong bao-cao\video\moi.
#   .\ghep-moi.ps1 [-Phan lan1,lan2]
# Moi phan rieng giu duoi 9.5 MB (de dua len Drive duoc qua trinh duyet); ban day du dung 300 kbps.
param([string[]]$Phan = @())
$ErrorActionPreference = 'Stop'
$quay = (Resolve-Path "$PSScriptRoot\..").Path
$bc = (Resolve-Path "$quay\..\..").Path
$goc = "$bc\build\video"
$ra = "$bc\video\moi"
$ds = @(
    @('00-mo-phan-mem', "$goc\mo-phan-mem"),
    @('01-cai-dat-cau-hinh', "$goc\demo-pcsc\cau-hinh"),
    @('02-lan1-pin-luu-thong-tin', "$goc\demo-pcsc\lan1"),
    @('03-lan2-ma-hoa-xac-thuc', "$goc\demo-pcsc\lan2"),
    @('04-lan3-phan-mem-csdl', "$goc\demo-pcsc\lan3"),
    @('05-cap-the-hang-loat', "$goc\demo-pcsc\cap-the-hang-loat"),
    @('06-day-du', "$goc\demo-pcsc\day-du")
)
foreach ($d in $ds) {
    $ten = $d[0]; $thu = $d[1]
    if ($Phan.Count -and -not ($Phan | Where-Object { $ten -like "*$_*" })) { continue }
    $dong = Get-Content "$thu\thoi-gian.txt"
    $giay = [long](($dong[$dong.Count - 1] -split ';')[1]) / 1000
    if ($ten -like '*day-du') { $br = 300000 }
    else { $br = [int][Math]::Min(550000, 9.2 * 1MB * 8 / [Math]::Max(1, $giay)) }
    Copy-Item "$quay\ghep.ps1" "$thu\ghep.ps1" -Force
    "== $ten ($([int]$giay) giay, $([int]($br/1000)) kbps)"
    # anh tinh: 6 khung/giay la du, moi khung duoc nhieu du lieu hon nen chu net hon
    & "$thu\ghep.ps1" -ThuMucRa $ra -Ten "$ten.mp4" -TranLau 30000 -Bitrate $br -KhongTieng -Fps 6
}
