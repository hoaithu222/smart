# Ghi khung hinh CHI tu cac cua so JCIDE / cau noi the (scp) va cua so lenh co tieu de "PowerShell - thuc hanh".
# Chu thich doc tu chu.txt; ghi THOAT vao do de dung.
$goc = $PSScriptRoot
$khung = Join-Path $goc 'khung'
New-Item -ItemType Directory -Force $khung | Out-Null
Add-Type -AssemblyName System.Drawing
Add-Type -ReferencedAssemblies System.Drawing -TypeDefinition @"
using System;
using System.Collections.Generic;
using System.Drawing;
using System.Runtime.InteropServices;
using System.Text;
public static class Ghi {
    [StructLayout(LayoutKind.Sequential)] public struct RC { public int L, T, R, B; }
    [StructLayout(LayoutKind.Sequential)] public struct PT { public int X, Y; }
    delegate bool EnumProc(IntPtr h, IntPtr l);
    [DllImport("user32.dll")] static extern bool EnumWindows(EnumProc p, IntPtr l);
    [DllImport("user32.dll")] static extern bool IsWindowVisible(IntPtr h);
    [DllImport("user32.dll")] static extern bool IsIconic(IntPtr h);
    [DllImport("user32.dll")] static extern bool GetWindowRect(IntPtr h, out RC r);
    [DllImport("user32.dll")] static extern uint GetWindowThreadProcessId(IntPtr h, out uint p);
    [DllImport("user32.dll", CharSet = CharSet.Unicode)] static extern int GetWindowText(IntPtr h, StringBuilder s, int n);
    [DllImport("user32.dll")] static extern bool PrintWindow(IntPtr h, IntPtr dc, uint f);
    [DllImport("user32.dll")] public static extern bool SetProcessDPIAware();
    [DllImport("user32.dll")] public static extern int GetSystemMetrics(int i);
    [DllImport("user32.dll")] static extern bool GetCursorPos(out PT p);
    [DllImport("dwmapi.dll")] static extern int DwmGetWindowAttribute(IntPtr h, int a, out int v, int s);

    // Tra ve so cua so da ve
    public static int Ve(Graphics g, int rong, int cao, HashSet<uint> tienTrinh, string tieuDeLenh) {
        List<IntPtr> ds = new List<IntPtr>();
        EnumWindows(delegate(IntPtr h, IntPtr l) {
            if (!IsWindowVisible(h) || IsIconic(h)) return true;
            int an = 0; DwmGetWindowAttribute(h, 14, out an, 4); if (an != 0) return true;
            uint p; GetWindowThreadProcessId(h, out p);
            StringBuilder s = new StringBuilder(256); GetWindowText(h, s, 256);
            if (tienTrinh.Contains(p) || s.ToString().Contains(tieuDeLenh)) ds.Add(h);
            return true;
        }, IntPtr.Zero);
        ds.Reverse();
        int n = 0;
        foreach (IntPtr h in ds) {
            RC r; GetWindowRect(h, out r);
            int w = r.R - r.L, c = r.B - r.T;
            if (w < 40 || c < 40 || w > rong * 2 || c > cao * 2) continue;
            using (Bitmap b = new Bitmap(w, c)) {
                using (Graphics gb = Graphics.FromImage(b)) {
                    IntPtr dc = gb.GetHdc(); bool ok = PrintWindow(h, dc, 2); gb.ReleaseHdc(dc);
                    if (!ok) continue;
                }
                g.DrawImageUnscaled(b, r.L, r.T); n++;
            }
        }
        if (n > 0) {
            PT p; GetCursorPos(out p);
            using (Pen but = new Pen(Color.FromArgb(220, 255, 80, 0), 4)) g.DrawEllipse(but, p.X - 18, p.Y - 18, 36, 36);
        }
        return n;
    }
}
"@
$null = [Ghi]::SetProcessDPIAware()
$rong = [Ghi]::GetSystemMetrics(0); $cao = [Ghi]::GetSystemMetrics(1)
$raW = 1440; $raH = [int](($cao * $raW / $rong) / 2) * 2
$ds = New-Object System.Collections.ArrayList
$truoc = ''
$batDau = Get-Date
$font = New-Object System.Drawing.Font('Segoe UI', 17, [System.Drawing.FontStyle]::Bold, [System.Drawing.GraphicsUnit]::Pixel)
$font2 = New-Object System.Drawing.Font('Segoe UI', 22, [System.Drawing.FontStyle]::Bold, [System.Drawing.GraphicsUnit]::Pixel)
$fmt = New-Object System.Drawing.StringFormat
$fmt.Alignment = 'Center'; $fmt.LineAlignment = 'Center'
$codec = [System.Drawing.Imaging.ImageCodecInfo]::GetImageEncoders() | Where-Object { $_.MimeType -eq 'image/jpeg' }
$tham = New-Object System.Drawing.Imaging.EncoderParameters(1)
$tham.Param[0] = New-Object System.Drawing.Imaging.EncoderParameter([System.Drawing.Imaging.Encoder]::Quality, [long]88)
$md5 = [Security.Cryptography.MD5]::Create()
$i = 0
$lanTim = (Get-Date).AddMinutes(-1)
$app = New-Object 'System.Collections.Generic.HashSet[uint32]'
while (((Get-Date) - $batDau).TotalMinutes -lt 60) {
    $chu = ''
    try { $chu = [IO.File]::ReadAllText("$goc\chu.txt", [Text.Encoding]::UTF8).Trim() } catch { }
    if ($chu -eq 'THOAT') { break }
    # dau * dau dong = giu khung lau hon khi ghep (de nguoi xem kip doc ket qua)
    $giuLau = $chu.StartsWith('*')
    if ($giuLau) { $chu = $chu.Substring(1).Trim() }
    $ids = New-Object 'System.Collections.Generic.HashSet[uint32]'
    Get-Process JCIDE, scp -ErrorAction SilentlyContinue | ForEach-Object { [void]$ids.Add([uint32]$_.Id) }
    try { foreach ($x in [IO.File]::ReadAllLines("$goc\them.txt")) { if ($x.Trim()) { [void]$ids.Add([uint32]$x.Trim()) } } } catch { }
    # phan mem Java cua bao cao (sinhvien.ui.App): tim moi ~2 giay vi truy van CIM cham
    if (((Get-Date) - $lanTim).TotalSeconds -gt 2) {
        $lanTim = Get-Date
        $app = New-Object 'System.Collections.Generic.HashSet[uint32]'
        Get-CimInstance Win32_Process -Filter "Name='java.exe' OR Name='javaw.exe'" -ErrorAction SilentlyContinue |
            Where-Object { $_.CommandLine -match 'sinhvien\.ui\.App' } | ForEach-Object { [void]$app.Add([uint32]$_.ProcessId) }
    }
    foreach ($x in $app) { [void]$ids.Add($x) }
    $goc1 = New-Object System.Drawing.Bitmap($rong, $cao)
    $g = [System.Drawing.Graphics]::FromImage($goc1)
    $g.Clear([System.Drawing.Color]::FromArgb(32, 40, 56))
    $null = [Ghi]::Ve($g, $rong, $cao, $ids, 'PowerShell - thuc hanh')
    $g.Dispose()
    $ra = New-Object System.Drawing.Bitmap($raW, ($raH + 70))
    $g = [System.Drawing.Graphics]::FromImage($ra)
    $g.InterpolationMode = 'HighQualityBicubic'
    $g.TextRenderingHint = 'AntiAliasGridFit'
    $g.DrawImage($goc1, 0, 0, $raW, $raH)
    $g.FillRectangle((New-Object System.Drawing.SolidBrush([System.Drawing.Color]::FromArgb(20, 30, 60))), 0, $raH, $raW, 70)
    $g.DrawString($chu, $font2, [System.Drawing.Brushes]::White, (New-Object System.Drawing.RectangleF(8, $raH, ($raW - 16), 70)), $fmt)
    $g.Dispose(); $goc1.Dispose()
    $ms = New-Object IO.MemoryStream
    $ra.Save($ms, $codec, $tham); $ra.Dispose()
    $bytes = $ms.ToArray(); $ms.Dispose()
    $bam = [BitConverter]::ToString($md5.ComputeHash($bytes))
    if ($bam -ne $truoc) {
        $i++
        $ten = 'k{0:D4}.jpg' -f $i
        [IO.File]::WriteAllBytes("$khung\$ten", $bytes)
        $loai = if ($giuLau) { 'k' } else { '' }
        [void]$ds.Add(('{0};{1};{2};' -f $ten, [long]((Get-Date) - $batDau).TotalMilliseconds, $loai))
        [IO.File]::WriteAllLines("$goc\thoi-gian.txt", [string[]]$ds.ToArray())
        $truoc = $bam
    }
    Start-Sleep -Milliseconds 400
}
[void]$ds.Add(('HET;{0}' -f [long]((Get-Date) - $batDau).TotalMilliseconds))
[IO.File]::WriteAllLines("$goc\thoi-gian.txt", [string[]]$ds.ToArray())
