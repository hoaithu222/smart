# Dung khung hinh video demo (khong mo cua so phan mem, khong chup man hinh).
#   .\chay.ps1 sim                      chay thu tren the gia lap + SQLite tam
#   .\chay.ps1 pcsc [-HauTo _2]         the ao JCIDE + SQL Server (database the_sinh_vien_video<HauTo>)
#   -Chi 14                             chi dung video 1 va 4 (0=cau hinh 1=lan1 2=lan2 3=lan3 4=cap hang loat)
# Ra: bao-cao\build\video\demo-<che do>\<ten>\{khung, thoi-gian.txt}
param([string]$CheDo = 'sim', [string]$Chi = '01234', [string]$HauTo = '')
$ErrorActionPreference = 'Stop'
$phim = $PSScriptRoot
$goc = (Resolve-Path "$phim\..\..\..\..").Path
$jdk = 'javac'; $java = 'java'
$build = Join-Path $env:TEMP 'phim-build'
if (Test-Path $build) { Remove-Item -Recurse -Force $build }
New-Item -ItemType Directory -Force "$build\src\host", "$build\src\ui", "$build\out" | Out-Null
Copy-Item "$goc\code\host\src\sinhvien\host\*.java" "$build\src\host"
Copy-Item "$goc\code\host\src\sinhvien\ui\*.java" "$build\src\ui"
Copy-Item "$phim\thay\Dialogs.java", "$phim\Phim.java", "$phim\KichBan.java" "$build\src\ui" -Force

# Va BAN SAO tam: hop thoai / chon file di qua Dialogs thay the (ma nguon that khong doi)
$utf = New-Object Text.UTF8Encoding($false)
function Va($tep, $cu, $moi) {
    $p = "$build\src\ui\$tep"
    $s = [IO.File]::ReadAllText($p, [Text.Encoding]::UTF8).Replace("`r`n", "`n")
    if (-not $s.Contains($cu)) { throw "Khong thay doan can va trong ${tep}: $cu" }
    [IO.File]::WriteAllText($p, $s.Replace($cu, $moi), $utf)
}
Va 'BatchIssuePage.java' 'JOptionPane.showOptionDialog(' 'Dialogs.optionDialog('
Va 'BatchIssuePage.java' "        if (Task.sync) {`n            return;`n        }`n" ''
Va 'StudentForm.java' 'JOptionPane.showOptionDialog(' 'Dialogs.optionDialog('
Va 'StudentsPage.java' 'javax.swing.JOptionPane.showMessageDialog(' 'Dialogs.messageDialog('
Va 'ExportUi.java' 'fc.showSaveDialog(owner)' 'Dialogs.saveDialog(fc, owner)'
Va 'Task.java' 'System.err.println("[Task] " + busyText + ": " + message(e));' 'System.out.println("LOI-TAC-VU " + busyText + ": " + message(e)); Dialogs.error(owner, message(e));'

$nguon = @("$goc\code\applet\src\sinhvien\StudentCard.java") + (Get-ChildItem "$build\src\host\*.java", "$build\src\ui\*.java" | ForEach-Object FullName)
& $jdk -nowarn -encoding UTF-8 -cp "$goc\code\host\lib\*" -d "$build\out" $nguon
if ($LASTEXITCODE -ne 0) { throw 'Bien dich loi' }
Copy-Item -Recurse "$goc\code\host\src\sinhvien\host\db" "$build\out\sinhvien\host\db"

$ra = "$goc\bao-cao\build\video\demo-$CheDo"
Push-Location $goc
try {
    $them = @()
    if ($env:PHIM_APDU_LOG) { $them += "-DapduLog=$($env:PHIM_APDU_LOG)" }   # dung lai doan APDU tu nhat ky
    & $java '-Dfile.encoding=UTF-8' '-Dstdout.encoding=UTF-8' "-Dchi=$Chi" $them -cp "$build\out;$goc\code\host\lib\*" sinhvien.ui.KichBan $CheDo $ra "$goc\code\host\app.local.properties" $HauTo
    "ma thoat: $LASTEXITCODE"
} finally { Pop-Location }
