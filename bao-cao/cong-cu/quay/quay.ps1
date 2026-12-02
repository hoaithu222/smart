# Dieu khien quay video bao cao. Cac lenh:
#   .\quay.ps1 bat-dau <ten>          bat dau ghi (thu muc ..\..\build\video\<ten>)
#   .\quay.ps1 chu "<noi dung>"       doi chu thich (bat dau bang * = giu khung lau hon)
#   .\quay.ps1 ket-thuc <ten>         dung ghi, ghep MP4 vao ..\..\video\<ten>.mp4
#   .\quay.ps1 tong "<ten>" a b c ... ghep nhieu video thanh mot, kem the tieu de moi doan
# Chi ghi cac cua so: JCIDE, cau noi the (scp), phan mem Java cua bao cao, cua so lenh "PowerShell - thuc hanh".
param([string]$Lenh, [string]$Ten = '', [Parameter(ValueFromRemainingArguments = $true)][string[]]$Con)
$ErrorActionPreference = 'Stop'
$mau = $PSScriptRoot
$goc = (Resolve-Path "$PSScriptRoot\..\..").Path
$utf = New-Object Text.UTF8Encoding($false)
function Ghi-Chu($s) { for ($i = 0; $i -lt 5; $i++) { try { [IO.File]::WriteAllText("$d\chu.txt", $s, $utf); return } catch { Start-Sleep -Milliseconds 100 } } }
$d = "$goc\build\video\$Ten"
switch ($Lenh) {
    'bat-dau' {
        New-Item -ItemType Directory -Force $d | Out-Null
        Remove-Item -Recurse -Force "$d\khung", "$d\thoi-gian.txt", "$d\them.txt" -ErrorAction SilentlyContinue
        Copy-Item "$mau\ghi.ps1", "$mau\ghep.ps1" $d -Force
        Ghi-Chu $(if ($Con) { $Con -join ' ' } else { $Ten })
        $p = Start-Process powershell -ArgumentList '-NoProfile', '-File', "`"$d\ghi.ps1`"" -WindowStyle Hidden -PassThru -RedirectStandardError "$d\ghi-loi.txt"
        [IO.File]::WriteAllText("$d\ghi.pid", "$($p.Id)")
        "dang ghi vao $d (pid $($p.Id))"
    }
    'chu' {
        # dung thu muc ghi moi nhat
        $d = (Get-ChildItem "$goc\build\video" -Directory | Sort-Object LastWriteTime -Descending | Where-Object { Test-Path "$($_.FullName)\ghi.pid" } | Select-Object -First 1).FullName
        Ghi-Chu (($Ten, $Con) -join ' ').Trim()
    }
    'ket-thuc' {
        Ghi-Chu 'THOAT'
        $pid1 = [int](Get-Content "$d\ghi.pid")
        $null = (Get-Process -Id $pid1 -ErrorAction SilentlyContinue | ForEach-Object { $_.WaitForExit(15000) })
        Remove-Item "$d\ghi.pid" -ErrorAction SilentlyContinue
        $khung = @(Get-ChildItem "$d\khung" -Filter *.jpg).Count
        "so khung: $khung"
        & "$d\ghep.ps1" -ThuMucRa "$goc\video" -Ten "$Ten.mp4"
    }
    'lenh' {
        # .\quay.ps1 lenh <viec> [p1] [p2]   mo cua so console toan man hinh, doi no tu dong (xem lenh.ps1)
        $a = @('powershell.exe', '-NoProfile', '-File', "`"$mau\lenh.ps1`"", $Ten) + @($Con | ForEach-Object { "`"$_`"" })
        $x = Start-Process conhost.exe -ArgumentList $a -WindowStyle Maximized -PassThru
        if (-not $x.WaitForExit(240000)) { "cua so lenh $Ten chua dong sau 240 giay" } else { "xong: $Ten" }
    }
    'tong' {
        & "$mau\ghep-tong.ps1" -Ten $Ten -Nguon $Con
    }
    default { throw "Lenh khong hop le: $Lenh" }
}
