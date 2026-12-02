# Chay mot lenh trong cua so console co tieu de "PowerShell - thuc hanh" (de bo ghi hinh bat duoc), co hieu ung go lenh.
# Dung: powershell -File lenh.ps1 <viec> [tham so]
param([string]$Viec, [string]$P1 = '', [string]$P2 = '')
$Host.UI.RawUI.WindowTitle = 'PowerShell - thuc hanh'
[Console]::OutputEncoding = [Text.Encoding]::UTF8
# Phong chu cua RIENG cua so nay (khong luu vao cai dat) de chu doc duoc sau khi video thu nho tu 2160 px xuong 1440 px
Add-Type -TypeDefinition @"
using System; using System.Runtime.InteropServices;
public static class CF {
  [StructLayout(LayoutKind.Sequential, CharSet=CharSet.Unicode)] public struct CFI { public uint cbSize; public uint nFont; public short X; public short Y; public int FontFamily; public int FontWeight; [MarshalAs(UnmanagedType.ByValTStr, SizeConst=32)] public string FaceName; }
  [DllImport("kernel32.dll", SetLastError=true)] static extern IntPtr GetStdHandle(int n);
  [DllImport("kernel32.dll", SetLastError=true)] static extern bool SetCurrentConsoleFontEx(IntPtr h, bool max, ref CFI i);
  public static bool Dat(short y, string face) { var i = new CFI(); i.cbSize = (uint)Marshal.SizeOf(typeof(CFI)); i.FaceName = face; i.X = 0; i.Y = y; i.FontFamily = 54; i.FontWeight = 400; return SetCurrentConsoleFontEx(GetStdHandle(-11), false, ref i); }
}
"@
$null = [CF]::Dat(28, 'Consolas')
$goc = (Resolve-Path "$PSScriptRoot\..\..\..").Path   # D:\sbc\smart
Set-Location $goc
Clear-Host
function Go($lenh) {
    Write-Host "PS $((Get-Location).Path)> " -NoNewline
    foreach ($c in $lenh.ToCharArray()) { Write-Host $c -NoNewline -ForegroundColor Yellow; Start-Sleep -Milliseconds 25 }
    Write-Host ''
    Start-Sleep -Milliseconds 600
}
function Doi($giay) { Start-Sleep -Seconds $giay }
$mk = '********'
switch ($Viec) {
    'moi-truong' {
        Go '.\kiem-tra-moi-truong.ps1'
        & .\kiem-tra-moi-truong.ps1
        Doi 14
    }
    'cau-hinh' {
        # in cau hinh phan mem, che mat khau sa
        Go 'Get-Content code\host\app.local.properties   # mat khau sa che ********'
        Get-Content -Encoding UTF8 code\host\app.local.properties | Where-Object { $_.Trim() } | ForEach-Object { $_ -replace '(password\s*=).*', "`$1$mk" }
        Doi 12
    }
    'dich-vu' {
        Go 'Get-Service SCardSvr, SQLBrowser, "MSSQL$SQLEXPRESS" | Format-Table Status, Name, DisplayName, StartType'
        Get-Service SCardSvr, SQLBrowser, 'MSSQL$SQLEXPRESS' | Format-Table Status, Name, DisplayName, StartType -AutoSize | Out-Host
        Go 'Get-PnpDevice -Class SmartCardReader | Where-Object FriendlyName -like "*JAVACOS*"'
        Get-PnpDevice -Class SmartCardReader | Where-Object FriendlyName -like '*JAVACOS*' | Format-Table Status, FriendlyName -AutoSize | Out-Host
        Doi 8
    }
    'tao-du-an' {
        Go '.\bao-cao\cong-cu\jcide-thesinhvien.ps1 -Mo'
        & .\bao-cao\cong-cu\jcide-thesinhvien.ps1 -Mo
        Doi 4
    }
    'kiem-the' {
        Go '.\bao-cao\cong-cu\kiem-the-ao.cmd'
        & .\bao-cao\cong-cu\kiem-the-ao.cmd
        Doi 12
    }
    'mo-phan-mem' {
        Go '.\code\host\chay-phan-mem.cmd'
        & .\code\host\chay-phan-mem.cmd
    }
    'apdu-lan1' {
        Set-Location "$goc\thuc-hanh"
        Go '.\chay.cmd --pcsc=JAVACOS ..\bao-cao\kich-ban\lan1-jcide.apdu'
        # cong cu doi bam Enter sau khi in danh sach applet can cai: thay bang mot dong trong
        "`n" | & .\chay.cmd '--pcsc=JAVACOS' '..\bao-cao\kich-ban\lan1-jcide.apdu' | Tee-Object -FilePath $P1
        Doi 14
    }
    'sql' {
        # P1 = cau SELECT hien thi, P2 = ten file ghi ket qua (tuy chon). Mat khau sa lay tu app.local.properties, khong in ra.
        $f = "$goc\code\host\app.local.properties"
        $pw = (Get-Content -Encoding UTF8 $f | Where-Object { $_ -match '^\s*db\.password\s*=' } | Select-Object -First 1) -replace '^\s*db\.password\s*=\s*', ''
        Go "sqlcmd -S localhost\SQLEXPRESS -U sa -P ******** -d the_sinh_vien -W -Q `"$P1`""
        $env:SQLCMDPASSWORD = $pw
        & sqlcmd -S 'localhost\SQLEXPRESS' -U sa -d the_sinh_vien -W -s ' | ' -Q $P1 -C | Out-Host
        Remove-Item Env:SQLCMDPASSWORD
        Doi 12
    }
    'chay' {
        # P1 = lenh can go va chay (vi du: .\bao-cao\cong-cu\kiem-the-ao.cmd ...), P2 = so giay giu man hinh sau khi xong (mac dinh 10)
        Go $P1
        Invoke-Expression $P1
        Doi $(if ($P2) { [int]$P2 } else { 10 })
    }
    default { Write-Host "Viec khong hop le: $Viec" }
}
