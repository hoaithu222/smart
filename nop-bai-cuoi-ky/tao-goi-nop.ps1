# Dựng gói nộp cuối kỳ: Word + PDF + video + project sạch -> một tệp zip.
#   powershell -ExecutionPolicy Bypass -File tao-goi-nop.ps1         dựng bản nộp thật, thiếu mục nào thì dừng
#   powershell -ExecutionPolicy Bypass -File tao-goi-nop.ps1 -Thu    dựng thử khi còn thiếu mục
param([switch]$Thu)
$ErrorActionPreference = 'Stop'
[Console]::OutputEncoding = [Text.Encoding]::UTF8
$ten  = 'L02_Nhóm 1_Thẻ sinh viên sử dụng Smart Card'
$day  = $PSScriptRoot
$goc  = Split-Path $day -Parent
$docx = Join-Path $day "$ten.docx"
$pdf  = Join-Path $day "$ten.pdf"
$video = Join-Path $day 'video-demo.mp4'
Add-Type -AssemblyName System.IO.Compression, System.IO.Compression.FileSystem

# 1. Kiểm đủ mục
$thieu = @()
if (-not (Test-Path -LiteralPath $docx)) { throw "Không thấy $docx" }
$tam = Join-Path ([IO.Path]::GetTempPath()) ([Guid]::NewGuid().ToString() + '.docx')
Copy-Item -LiteralPath $docx -Destination $tam      # chép ra để đọc được cả khi Word đang mở tệp
$z = [IO.Compression.ZipFile]::OpenRead($tam)
$r = New-Object IO.StreamReader($z.GetEntry('word/document.xml').Open(), [Text.Encoding]::UTF8)
$chu = $r.ReadToEnd() -replace '<[^>]+>', ''
$r.Close(); $z.Dispose(); Remove-Item -LiteralPath $tam
$so = ([regex]::Matches($chu, '\[Nhóm (điền|xác nhận)\]')).Count
if ($so -gt 0) { $thieu += "Word còn $so chỗ tô vàng ở bảng Phân công công việc" }
if (-not (Test-Path -LiteralPath $pdf)) { $thieu += 'Chưa có bản PDF' }
elseif ((Get-Item -LiteralPath $docx).LastWriteTime -gt (Get-Item -LiteralPath $pdf).LastWriteTime.AddMinutes(1)) {
  $thieu += 'Word mới hơn PDF, cần xuất lại PDF'
}
if (-not (Test-Path -LiteralPath $video)) { $thieu += 'Chưa có video-demo.mp4 trong thư mục này' }
if ($thieu.Count) {
  Write-Host 'CÒN THIẾU:' -ForegroundColor Yellow
  $thieu | ForEach-Object { Write-Host "  - $_" -ForegroundColor Yellow }
  if (-not $Thu) { Write-Host 'Dừng lại. Bổ sung rồi chạy lại, hoặc thêm -Thu để dựng thử.'; exit 1 }
}

# 2. Chép vào một thư mục mới, không đụng gói đã dựng trước đó
$ra  = Join-Path $day ('goi-nop\' + (Get-Date -Format 'yyyyMMdd-HHmmss'))
$nop = Join-Path $ra $ten
$pj  = Join-Path $nop 'TheSinhVien_Project'
New-Item -ItemType Directory -Force -Path (Join-Path $pj 'applet\cap') | Out-Null
Copy-Item -LiteralPath $docx -Destination $nop
if (Test-Path -LiteralPath $pdf) { Copy-Item -LiteralPath $pdf -Destination $nop }
if (Test-Path -LiteralPath $video) { Copy-Item -LiteralPath $video -Destination (Join-Path $nop "$ten.mp4") }

# Chỉ lấy tệp mà git đang theo dõi, nên mật khẩu máy, khóa trường và CSDL không lọt vào
$bo = '(^|/)\.DS_Store$|\.bak|^code/README\.md$|^code/test/anh-giao-dien/'
$tep = & git -C $goc ls-files code
if ($LASTEXITCODE -ne 0) { throw 'Không đọc được danh sách tệp từ git' }
$tep | Where-Object { $_ -notmatch $bo } | ForEach-Object {
  $dich = Join-Path $pj ($_.Substring(5) -replace '/', '\')
  New-Item -ItemType Directory -Force -Path (Split-Path $dich -Parent) | Out-Null
  Copy-Item -LiteralPath (Join-Path $goc $_) -Destination $dich
}
Copy-Item -LiteralPath (Join-Path $day 'cap\sinhvien.cap') -Destination (Join-Path $pj 'applet\cap')
Copy-Item -LiteralPath (Join-Path $day 'HUONG-DAN-CHAY.md') -Destination $pj

# 3. Chốt an toàn trước khi nén
$cam = Get-ChildItem -LiteralPath $nop -Recurse -File -Force | Where-Object { $_.Name -match '^escrow\.key$|^app\.local\.properties|\.db$|\.csv$' }
if ($cam) { throw ('Có tệp không được nộp: ' + ($cam.FullName -join ', ')) }

$zip = Join-Path $ra "$ten.zip"
[IO.Compression.ZipFile]::CreateFromDirectory($nop, $zip, [IO.Compression.CompressionLevel]::Optimal, $true, [Text.Encoding]::UTF8)
$soTep = (Get-ChildItem -LiteralPath $nop -Recurse -File).Count
Write-Host ("Xong: {0} ({1:N1} MB, {2} tệp)" -f $zip, ((Get-Item -LiteralPath $zip).Length / 1MB), $soTep)
if ($thieu.Count) { Write-Host 'Đây là bản DỰNG THỬ, chưa nộp được.' -ForegroundColor Yellow }
