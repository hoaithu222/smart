# Thu nho / dua len truoc cac cua so theo tieu de (cho phan quay video). Chi dung cho cua so do chinh minh mo.
#   .\cua-so.ps1 thu "PowerShell - thuc hanh"     thu nho moi cua so co tieu de chua chuoi do
#   .\cua-so.ps1 len "StudentCard.java"            khoi phuc va dua len truoc cua so dau tien khop
#   .\cua-so.ps1 ds                               liet ke cac cua so dang hien
param([string]$Viec = 'ds', [string]$Tieu = '')
Add-Type -TypeDefinition @"
using System; using System.Text; using System.Collections.Generic; using System.Runtime.InteropServices;
public static class Cs {
  delegate bool P(IntPtr h, IntPtr l);
  [DllImport("user32.dll")] static extern bool EnumWindows(P p, IntPtr l);
  [DllImport("user32.dll")] static extern bool IsWindowVisible(IntPtr h);
  [DllImport("user32.dll")] static extern bool IsIconic(IntPtr h);
  [DllImport("user32.dll", CharSet=CharSet.Unicode)] static extern int GetWindowText(IntPtr h, StringBuilder s, int n);
  [DllImport("user32.dll")] static extern bool ShowWindow(IntPtr h, int c);
  [DllImport("user32.dll")] static extern bool SetForegroundWindow(IntPtr h);
  public static List<IntPtr> Tim(string tieu) {
    var o = new List<IntPtr>();
    EnumWindows(delegate(IntPtr h, IntPtr l) { if (IsWindowVisible(h)) { var s = new StringBuilder(256); GetWindowText(h, s, 256); if (s.Length > 0 && (tieu == "" || s.ToString().Contains(tieu))) o.Add(h); } return true; }, IntPtr.Zero);
    return o;
  }
  public static string Ten(IntPtr h) { var s = new StringBuilder(256); GetWindowText(h, s, 256); return s.ToString() + (IsIconic(h) ? " [thu nho]" : ""); }
  public static void Thu(IntPtr h) { ShowWindow(h, 6); }
  public static void Len(IntPtr h) { if (IsIconic(h)) ShowWindow(h, 9); SetForegroundWindow(h); }
}
"@
switch ($Viec) {
    'ds' { [Cs]::Tim('') | ForEach-Object { [Cs]::Ten($_) } }
    'thu' { foreach ($h in [Cs]::Tim($Tieu)) { "thu nho: $([Cs]::Ten($h))"; [Cs]::Thu($h) } }
    'len' { $h = [Cs]::Tim($Tieu) | Select-Object -First 1; if ($h) { "len: $([Cs]::Ten($h))"; [Cs]::Len($h) } else { "khong thay cua so: $Tieu" } }
}
