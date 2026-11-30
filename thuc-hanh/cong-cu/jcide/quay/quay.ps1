# -Tu: quay tu phan thu may (khi phan truoc da quay); -Hau: hau to thu muc ket qua
param([string]$Lab, [int]$Tu = 1, [string]$Hau = '')
# Dieu phoi mot video: ghi hinh, mo tung phan, doi thao tac tren JCIDE, chay kiem, doi chu thich theo trang thai.
$ErrorActionPreference = 'Stop'
$mau = $PSScriptRoot
$thucHanh = (Resolve-Path "$PSScriptRoot\..\..\..").Path
$d = "$thucHanh\build\video\$Lab$Hau"
$utf = New-Object Text.UTF8Encoding($false)
$labs = @{
    'CNT'   = @{ ten = 'Kết nối máy tính với thẻ'; phan = @(, @('CNT', 'applet cnt trả chuỗi HELLO', 4, '')) }
    'TH2'   = @{ ten = 'Bài 2: đối tượng bền và tạm'; phan = @(@('TH2a', 'bộ nhớ bền/tạm, đếm PIN sai', 14, ''), @('TH2b', 'đổi PIN bằng tham số cài đặt, bộ đệm tạm', 8, 'cauhinh')) }
    'TH3'   = @{ ten = 'Bài 3: giao dịch'; phan = @(, @('TH3', 'thao tác nguyên tử, commit và abort', 12, '')) }
    'TH4'   = @{ ten = 'Bài 4: phương thức install'; phan = @(@('TH4a', 'hàm tạo cấp phát rồi register()', 1, 'cauhinh'), @('TH4b', 'Instance AID và dữ liệu cài đặt', 1, 'cauhinh'), @('TH4c', 'chỉ Instance AID, không dữ liệu', 1, 'cauhinh'), @('TH4d', 'bài tập điểm thi: nhập, in, sửa, xóa', 21, 'cauhinh'), @('TH4e', 'bài tập khi không có dữ liệu cài đặt', 1, 'cauhinh')) }
    'TH5'   = @{ ten = 'Bài 5: chia sẻ đối tượng'; phan = @(@('TH5a', 'applet chủ, 5 applet khách, tường lửa', 5, 'lau'), @('TH5b', 'chưa cài applet chủ', 1, 'lau')) }
    'TH5mr' = @{ ten = 'Bài 5 mở rộng: chia sẻ có xác thực'; phan = @(@('TH5at1', 'đúng AID và thử thách - phản hồi', 8, 'lau'), @('TH5at2', 'khách dùng khóa khác', 1, 'lau,cauhinh'), @('TH5at3', 'hai bên nạp cùng khóa riêng', 1, 'lau,cauhinh'), @('TH5at4', 'chưa cài applet chủ', 1, 'lau')) }
    'TH6'   = @{ ten = 'Bài 6: mật mã'; phan = @(, @('TH6', 'băm, AES, RSA', 13, 'matma')) }
    'TH7'   = @{ ten = 'Bài 7: APDU mở rộng'; phan = @(, @('TH7', 'dữ liệu 100 và 600 byte, giao thức T=1', 5, '')) }
}
$cfg = $labs[$Lab]
if (-not $cfg) { throw "Khong co lab $Lab" }

Add-Type -TypeDefinition @"
using System; using System.Text; using System.Collections.Generic; using System.Runtime.InteropServices;
public static class Dp {
  delegate bool P(IntPtr h, IntPtr l);
  [DllImport("user32.dll")] static extern bool EnumWindows(P p, IntPtr l);
  [DllImport("user32.dll")] static extern bool IsWindowVisible(IntPtr h);
  [DllImport("user32.dll")] static extern uint GetWindowThreadProcessId(IntPtr h, out uint p);
  [DllImport("user32.dll", CharSet=CharSet.Unicode)] static extern int GetWindowText(IntPtr h, StringBuilder s, int n);
  public static bool CoCuaSo(HashSet<uint> ids, string tieuDe) { bool co = false; EnumWindows(delegate(IntPtr h, IntPtr l) { uint p; GetWindowThreadProcessId(h, out p); if (ids.Contains(p) && IsWindowVisible(h)) { var s = new StringBuilder(256); GetWindowText(h, s, 256); if (s.ToString() == tieuDe) co = true; } return true; }, IntPtr.Zero); return co; }
  [StructLayout(LayoutKind.Sequential, CharSet=CharSet.Unicode)] public struct RS { public string ten; public IntPtr u; public uint cur; public uint ev; public uint cb; [MarshalAs(UnmanagedType.ByValArray, SizeConst=36)] public byte[] atr; }
  [DllImport("winscard.dll")] static extern int SCardEstablishContext(uint s, IntPtr a, IntPtr b, out IntPtr c);
  [DllImport("winscard.dll", CharSet=CharSet.Unicode)] static extern int SCardGetStatusChange(IntPtr c, uint t, [In, Out] RS[] r, uint n);
  [DllImport("winscard.dll")] static extern int SCardReleaseContext(IntPtr c);
  public static bool CoThe(string dauDoc) { IntPtr c; if (SCardEstablishContext(2, IntPtr.Zero, IntPtr.Zero, out c) != 0) return false; try { var r = new RS[1]; r[0].ten = dauDoc; r[0].atr = new byte[36]; if (SCardGetStatusChange(c, 0, r, 1) != 0) return false; return (r[0].ev & 0x20) != 0; } finally { SCardReleaseContext(c); } }
}
"@

New-Item -ItemType Directory -Force $d | Out-Null
Remove-Item -Recurse -Force "$d\khung", "$d\thoi-gian.txt", "$d\them.txt", "$d\ket-qua.txt" -ErrorAction SilentlyContinue
Copy-Item "$mau\ghi.ps1", "$mau\lenh.ps1", "$mau\ghep.ps1" $d -Force
function Chu($s) { for ($i = 0; $i -lt 5; $i++) { try { [IO.File]::WriteAllText("$d\chu.txt", $s, $utf); return } catch { Start-Sleep -Milliseconds 100 } } }
function Nhat($s) { Add-Content "$d\ket-qua.txt" "$(Get-Date -Format HH:mm:ss) $s" -Encoding UTF8 }
function Cho([scriptblock]$dk, [int]$giay, [string]$viec) {
    $t = [Diagnostics.Stopwatch]::StartNew()
    while (-not (& $dk)) { if ($t.Elapsed.TotalSeconds -gt $giay) { Nhat "HET GIO: $viec"; throw "Het gio: $viec" }; Start-Sleep -Milliseconds 500 }
}
function Get-IdJcide { $h = New-Object 'System.Collections.Generic.HashSet[uint32]'; Get-Process JCIDE -ErrorAction SilentlyContinue | ForEach-Object { [void]$h.Add([uint32]$_.Id) }; return , $h }
$coJcvm = { [bool](Get-Process jcvm_Default -ErrorAction SilentlyContinue) }
$khongJcvm = { -not (Get-Process jcvm_Default -ErrorAction SilentlyContinue) }
$coThe = { [Dp]::CoThe('JAVACOS Virtual Contact Reader 0') }
function Mo-Lenh($viec, $p, $log) {
    $a = @('powershell.exe', '-NoProfile', '-File', "`"$d\lenh.ps1`"", $viec, $p)
    if ($log) { $a += "`"$log`"" }
    $x = Start-Process conhost.exe -ArgumentList $a -WindowStyle Maximized -PassThru
    if (-not $x.WaitForExit(120000)) { Nhat "cua so lenh $viec chua dong" }
}

Chu "$($cfg.ten)  •  chạy trên thẻ ảo JCIDE"
$ghi = Start-Process powershell -ArgumentList '-NoProfile', '-File', "`"$d\ghi.ps1`"" -WindowStyle Hidden -PassThru -RedirectStandardError "$d\ghi-loi.txt"
$tong = @()
try {
    Start-Sleep -Seconds 3
    $so = 0
    foreach ($p in $cfg.phan) {
        $so++
        if ($so -lt $Tu) { continue }
        $ma = $p[0]; $mota = $p[1]; $kv = $p[2]; $co = $p[3]
        $dau = if ($cfg.phan.Count -gt 1) { "$($cfg.ten) (phần $so/$($cfg.phan.Count): $mota)" } else { "$($cfg.ten): $mota" }
        Cho { -not (Get-Process JCIDE -ErrorAction SilentlyContinue) } 150 "JCIDE cu chua dong ($ma)"
        Chu "$dau  •  Bước 1: .\jcide.cmd mo $ma"
        Nhat "mo $ma"
        Mo-Lenh 'mo' $ma ''
        Cho { [bool](Get-Process JCIDE -ErrorAction SilentlyContinue | Where-Object { $_.MainWindowTitle -like '*.java' }) } 60 "JCIDE khong mo ($ma)"
        Chu "$ma  •  Bước 2: Tool → IDE Options → đánh dấu Enable PCSC Interface → Apply → OK"
        Cho { [Dp]::CoCuaSo((Get-IdJcide), 'Options') } 120 "khong thay hop Options ($ma)"
        Cho { -not [Dp]::CoCuaSo((Get-IdJcide), 'Options') } 60 "hop Options chua dong ($ma)"
        Chu "$ma  •  Bước 3: F7 để build, đợi `"Task done`" ở khung Output"
        if ($co -match 'cauhinh') {
            Cho { [Dp]::CoCuaSo((Get-IdJcide), 'Run or Debug Configuration') } 90 "khong thay hop cau hinh ($ma)"
            Chu "$ma  •  Xem applet và tham số cài đặt: Debug → Run or Debug Configuration"
            Cho { -not [Dp]::CoCuaSo((Get-IdJcide), 'Run or Debug Configuration') } 240 "hop cau hinh chua dong ($ma)"
            Chu "$ma  •  Bước 4: Ctrl+F8 (Run) để cài applet lên thẻ ảo"
        }
        Cho $coJcvm 120 "the ao khong chay ($ma)"
        Chu "$ma  •  Bước 4: Ctrl+F8 (Run), đợi `"You can send apdu with PC/SC interface now`""
        Cho $coThe 120 "dau doc khong co the ($ma)"
        Start-Sleep -Seconds 5
        Chu "$ma  •  Bước 5: .\jcide.cmd kiem $ma  (mong đợi $kv đạt, 0 sai)"
        $log = "$d\$ma.log"
        Mo-Lenh 'kiem' $ma $log
        $dong = @(Get-Content $log -ErrorAction SilentlyContinue | Where-Object { $_ -match 'kịch bản:' })[-1]
        Nhat "$ma : $dong"
        $tong += "$ma $(($dong -replace '.*kịch bản:\s*', ''))"
        if ($co -match 'matma') {
            Chu "$ma  •  Đối chiếu mật mã: Shift+F5, Ctrl+F8 để có thẻ mới, rồi .\kiem-mat-ma.cmd --pcsc"
            Cho $khongJcvm 60 "chua dung the ($ma)"
            Cho $coJcvm 90 "khong chay lai ($ma)"
            Cho $coThe 120 "khong co the ($ma)"
            Start-Sleep -Seconds 5
            $log = "$d\$ma-matma.log"
            Mo-Lenh 'matma' $ma $log
            $dong = @(Get-Content $log -ErrorAction SilentlyContinue | Where-Object { $_ -match 'Mật mã' })[-1]
            Nhat "$ma : $dong"
            $tong += "$dong"
        }
        if ($co -match 'ketnoi') {
            Chu "Chương trình máy tính: .\chay-ket-noi.cmd pcsc  →  bấm Connect, rồi Show Text"
            $null = Start-Process cmd.exe -ArgumentList '/c', '.\chay-ket-noi.cmd pcsc' -WorkingDirectory $thucHanh -WindowStyle Hidden
            Cho { [bool](Get-Process java, javaw -ErrorAction SilentlyContinue | Where-Object { $_.MainWindowTitle -match 'Connect' }) } 90 'cua so ket noi khong mo'
            $j = Get-Process java, javaw -ErrorAction SilentlyContinue | Where-Object { $_.MainWindowTitle -match 'Connect' } | Select-Object -First 1
            [IO.File]::WriteAllText("$d\them.txt", "$($j.Id)")
            Nhat "cua so ket noi PID $($j.Id) '$($j.MainWindowTitle)'"
            Cho { -not (Get-Process -Id $j.Id -ErrorAction SilentlyContinue) } 150 'cua so ket noi chua dong'
        }
        Chu "$ma  •  Bước 6: Shift+F5 để dừng thẻ ảo"
        Cho $khongJcvm 90 "the ao chua dung ($ma)"
    }
    Cho { -not (Get-Process JCIDE -ErrorAction SilentlyContinue) } 90 'JCIDE chua dong (cuoi)'
    Chu "$($cfg.ten): $($tong -join '  |  ')"
    Start-Sleep -Seconds 6
    Nhat 'XONG'
}
catch { Nhat "LOI: $($_.Exception.Message)" }
finally {
    Chu 'THOAT'
    $null = $ghi.WaitForExit(10000)
}
