# Cau hinh va chay lai tung bai thuc hanh tren JCIDE (bo JCKit cai o C:\JavaCardKit).
# Goi qua thuc-hanh\jcide.cmd. File co y viet khong dau.
#
#   jcide.cmd danhsach          liet ke cac phan
#   jcide.cmd tao [thu_muc]     tao du an JCIDE cho moi phan (mac dinh C:\workspace); da co thi bo qua
#   jcide.cmd mo <ten>          mo du an trong JCIDE
#   jcide.cmd kiem <ten>        gui bo lenh cua phan do vao the ao (JCIDE phai dang Run)
param([string]$Lenh = 'danhsach', [string]$Ten = '')
$ErrorActionPreference = 'Stop'
$goc = (Resolve-Path "$PSScriptRoot\..\..").Path
$ws = 'C:\workspace'
$kit = 'C:\JavaCardKit'
$jcide = "$kit\SDK\Tools\JCIDE\JCIDE.exe"
$dauDoc = 'JAVACOS Virtual Contact Reader'
$khoa = 'FFEEDDCCBBAA99887766554433221100'

# ten du an | kich ban | phan thu may (tach boi /moi) | goi va applet ("Lop" hoac "Lop|tham so"; goi khong co applet = chi nap)
$phan = @(
    @{ ten = 'CNT';    kb = 'cnt';         so = 0; goi = @(, @('cnt', 'cnt')) },
    @{ ten = 'TH1';    kb = 'th1';         so = 0; goi = @(, @('bai1_APDU', 'Applet1', 'Applet2', 'Applet3', 'Applet4', 'Calculator')) },
    @{ ten = 'TH2a';   kb = 'th2';         so = 0; goi = @(, @('bai2_Object', 'Applet1', 'Applet2')) },
    @{ ten = 'TH2b';   kb = 'th2';         so = 1; goi = @(, @('bai2_Object', 'Applet2|363636363636', 'Applet3')) },
    @{ ten = 'TH3';    kb = 'th3';         so = 0; goi = @(, @('bai3_Transaction', 'Applet1', 'Applet2', 'Applet3')) },
    @{ ten = 'TH4a';   kb = 'th4';         so = 0; goi = @(, @('bai4_InstallMethod', 'Applet1')) },
    @{ ten = 'TH4b';   kb = 'th4';         so = 1; goi = @(, @('bai4_InstallMethod', 'Applet2')) },
    @{ ten = 'TH4c';   kb = 'th4';         so = 2; goi = @(, @('bai4_InstallMethod', 'Applet2|')) },
    @{ ten = 'TH4d';   kb = 'th4';         so = 3; goi = @(, @('bai4_InstallMethod', 'Applet3')) },
    @{ ten = 'TH4e';   kb = 'th4';         so = 4; goi = @(, @('bai4_InstallMethod', 'Applet3|')) },
    @{ ten = 'TH5a';   kb = 'th5';         so = 0; goi = @(@('masterPack', 'masterApp'), @('slavePack', 'slaveApp', 'slaveAppDiem', 'slaveApp1', 'slaveAppNonStatic', 'slaveAppMang')) },
    @{ ten = 'TH5b';   kb = 'th5';         so = 1; goi = @(@('masterPack'), @('slavePack', 'slaveApp')) },
    @{ ten = 'TH5at1'; kb = 'th5-an-toan'; so = 0; goi = @(@('chiaSeAnToan', 'ChuApplet'), @('khachAnToan', 'KhachApplet'), @('khachLa', 'KeXamNhap')) },
    @{ ten = 'TH5at2'; kb = 'th5-an-toan'; so = 1; goi = @(@('chiaSeAnToan', 'ChuApplet'), @('khachAnToan', "KhachApplet|$khoa")) },
    @{ ten = 'TH5at3'; kb = 'th5-an-toan'; so = 2; goi = @(@('chiaSeAnToan', "ChuApplet|$khoa"), @('khachAnToan', "KhachApplet|$khoa")) },
    @{ ten = 'TH5at4'; kb = 'th5-an-toan'; so = 3; goi = @(@('chiaSeAnToan'), @('khachAnToan', 'KhachApplet')) },
    @{ ten = 'TH6';    kb = 'th6';         so = 0; goi = @(, @('bai6_Crypto', 'HashApplet', 'AesApplet', 'RsaApplet')) },
    @{ ten = 'TH7';    kb = 'th7';         so = 0; goi = @(, @('bai7_APDU_Extended', 'Applet1')) }
)

function Get-Phan($t) {
    $p = $phan | Where-Object { $_.ten -eq $t }
    if (-not $p) { throw "Khong co phan '$t'. Xem: jcide.cmd danhsach" }
    return $p
}

# Tra ve cac dong kich ban cua mot phan
function Get-KichBan($p) {
    $khoi = New-Object System.Collections.ArrayList
    $cur = New-Object System.Collections.ArrayList
    foreach ($d in Get-Content "$goc\kich-ban\$($p.kb).apdu" -Encoding UTF8) {
        if ($d.Trim() -eq '/moi') { [void]$khoi.Add($cur); $cur = New-Object System.Collections.ArrayList } else { [void]$cur.Add($d) }
    }
    [void]$khoi.Add($cur)
    return , ([string[]]$khoi[$p.so].ToArray())
}

function ConvertTo-AidCach($h) { ((($h -split '(..)') | Where-Object { $_ }) -join ' ').ToUpper() }

function Read-GoiCfg {
    $r = @{ goi = @{}; lop = @{} }
    foreach ($d in Get-Content "$goc\goi.cfg") {
        $t = $d.Trim() -split '\s+'
        if ($t[0] -eq 'goi') { $r.goi[$t[1]] = $t[2] }
        if ($t[0] -eq 'applet') {
            $i = ''; $pa = ''
            foreach ($x in $t) {
                if ($x -like 'instance=*') { $i = $x.Substring(9) }
                if ($x -like 'param=*') { $pa = $x.Substring(6) }
            }
            $r.lop[$t[1]] = @{ aid = $t[2]; inst = $i; param = $pa }
        }
    }
    return $r
}

function Write-Tep($duong, $noiDung) { [IO.File]::WriteAllText($duong, $noiDung, (New-Object Text.UTF8Encoding($false))) }

function New-DuAn($p, $cfg, $noi) {
    $n = $p.ten
    $thu = "$noi\$n"
    if (Test-Path $thu) { "bo qua (da co): $thu"; return }
    $pr = "$thu\$n"
    New-Item -ItemType Directory -Force "$pr\src", "$pr\bin", "$thu\.jcideslndata\$n\BuildAndDebugConfigItem" | Out-Null
    $duAn = ''
    $cai = ''
    $chiSo = 2000
    foreach ($g in $p.goi) {
        $tg = $g[0]
        Copy-Item -Recurse "$goc\src\$tg" "$pr\src\$tg"
        $aidGoi = ConvertTo-AidCach $cfg.goi[$tg]
        $duAn += "<PKG name=`"$tg`" aid=`"$aidGoi`" major=`"1`" minor=`"0`">`r`n"
        $cai += "                <PKG project_name=`"$n`" pkg_name=`"$tg`" aid=`"$aidGoi`" major=`"1`" minor=`"0`">`r`n"
        # applet duoc cai trong phan nay, kem tham so
        $caiDat = @{}
        for ($k = 1; $k -lt $g.Count; $k++) {
            $m = $g[$k] -split '\|', 2
            $c = $cfg.lop["$tg.$($m[0])"]
            if (-not $c) { throw "Khong co $tg.$($m[0]) trong goi.cfg" }
            $caiDat[$m[0]] = if ($m.Count -gt 1) { $m[1] } else { $c.param }
        }
        # JCIDE chi bien dich tep duoc khai bao: applet ghi APPLET, lop va interface khac ghi CLASS
        $lopKhac = ''
        foreach ($tep in Get-ChildItem "$goc\src\$tg" -Filter *.java | Sort-Object Name) {
            $ten = $tep.BaseName
            $c = $cfg.lop["$tg.$ten"]
            if (-not $c) { $lopKhac += "<CLASS name=`"$ten`"/>`r`n"; continue }
            $pa = if ($caiDat.ContainsKey($ten)) { $caiDat[$ten] } else { $c.param }
            $chiSo++
            $duAn += "<APPLET aid=`"$(ConvertTo-AidCach $c.aid)`" instanceaid=`"$(ConvertTo-AidCach $c.inst)`" parameter=`"$(ConvertTo-AidCach $pa)`" authority=`"`" privileges=`"`" index=`"$chiSo`" name=`"$ten`"/>`r`n"
        }
        $duAn += $lopKhac
        # chi cai nhung applet cua phan, theo thu tu khai bao
        for ($k = 1; $k -lt $g.Count; $k++) {
            $ten = ($g[$k] -split '\|', 2)[0]
            $c = $cfg.lop["$tg.$ten"]
            $chiSo++
            # thu tu thuoc tinh giong tep do JCIDE tu luu
            $cai += "                    <APPLET aid=`"$(ConvertTo-AidCach $c.aid)`" authority=`"`" instanceaid=`"$(ConvertTo-AidCach $c.inst)`" parameter=`"$(ConvertTo-AidCach $caiDat[$ten])`" privileges=`"`" index=`"$chiSo`" name=`"$ten`" />`r`n"
        }
        $duAn += "</PKG>`r`n"
        $cai += "                </PKG>`r`n"
    }
    $api = ($kit -replace '\\', '/') + '/SDK/Tools/ChipPack/JAVACOS/lib/java_card_kit/2_2_2'
    Write-Tep "$thu\$n.jcsln" @"
<JavaCardSolution name="$n">
    <JavaCardProjects>
        <JavaCardProject path="$n/$n.jcproj" />
    </JavaCardProjects>
    <Build>
        <BuildDependon />
    </Build>
    <Platform>
        <ChipPack Name="JAVACOS" />
    </Platform>
</JavaCardSolution>
"@
    Write-Tep "$pr\$n.jcproj" @"
<JavaCardProject name="$n" version="2">
<USER location="src/">
$duAn</USER>
<BuildPropertyConfig>
<JCKit_Option>
<OutType>EXP JCA CAP</OutType>
<_SupportInt>1</_SupportInt>
<_verbos>0</_verbos>
<_nowarn>0</_nowarn>
<_debug>1</_debug>
<_nobanner>0</_nobanner>
<_noverify>0</_noverify>
<_mask>0</_mask>
<_Adddition/>
<ExportPaths/>
</JCKit_Option>
<JavaCompilerOption>
<_Source>1.7</_Source>
<_Target>1.7</_Target>
<_Encoding>windows-1252</_Encoding>
<_GenAllDegugInfo>1</_GenAllDegugInfo>
<_GenNoWarnings>0</_GenNoWarnings>
<_OutputAboutCompilerDoing>0</_OutputAboutCompilerDoing>
<_OutputWhereDeprecatedApisAre>1</_OutputWhereDeprecatedApisAre>
<_Adddition/>
<directives/>
</JavaCompilerOption>
<Buildpaths>
<ClasspathEntry>
<CPE_CONTAINER name="java_card_kit-2_2_2" kind="K_DEFAULT_SYSTEM_JCRE"/>
</ClasspathEntry>
<ConvertorBinDirPath/>
</Buildpaths>
<ConverterInfo ConverterKid="FTSAFE" ConverterName="ft222"/>
</BuildPropertyConfig>
<solution_relate_to_project/>
</JavaCardProject>
"@
    Write-Tep "$pr\.classpath" @"
<classpath>
    <classpathentry kind="output" path=".jcide/jdt/bin/Debug" />
    <classpathentry kind="src" path="src" />
    <classpathentry kind="lib" path="$api/lib/api.jar" sourcepath="$api/api_attach_source.jar" />
</classpath>
"@
    Write-Tep "$pr\.project" @"
<?xml version="1.0" encoding="UTF-8"?>
<projectDescription>
<name>$n</name><comment></comment><projects></projects><buildSpec><buildCommand><name>org.eclipse.jdt.core.javabuilder</name><arguments></arguments></buildCommand></buildSpec><natures><nature>org.eclipse.jdt.core.javanature</nature></natures></projectDescription>
"@
    Write-Tep "$pr\build.properties" ''
    Write-Tep "$thu\.jcideslndata\$n\BuildAndDebugConfig.xml" @"
<JavaCardConfiguration name="$n">
    <Config activeconfig="Debug">
        <ConfigItem name="Debug" chipPack="JAVACOS">
            <InstallConfig>
$cai            </InstallConfig>
            <ScriptConfig before_build="" after_build="" />
        </ConfigItem>
    </Config>
</JavaCardConfiguration>
"@
    "da tao: $thu"
}

switch ($Lenh) {
    'danhsach' {
        '{0,-8} {1,-12} {2,-8} {3}' -f 'TEN', 'KICH BAN', 'KY VONG', 'APPLET CAI (| = tham so)'
        foreach ($p in $phan) {
            $dong = Get-KichBan $p
            $kyVong = @($dong | Where-Object { $_ -match '=>' -and $_ -notmatch '^\s*#' }).Count
            $ds = ($p.goi | ForEach-Object { $g = $_; if ($g.Count -eq 1) { "$($g[0]) (chi nap)" } else { "$($g[0]): $(($g[1..($g.Count - 1)]) -join ', ')" } }) -join ' ; '
            '{0,-8} {1,-12} {2,-8} {3}' -f $p.ten, $p.kb, $kyVong, ($ds -replace $khoa, '<khoa>')
        }
    }
    'tao' {
        $noi = if ($Ten) { $Ten } else { $ws }
        $cfg = Read-GoiCfg
        foreach ($p in $phan) { New-DuAn $p $cfg $noi }
    }
    'mo' {
        $p = Get-Phan $Ten
        $sln = "$ws\$($p.ten)\$($p.ten).jcsln"
        if (-not (Test-Path $sln)) { New-DuAn $p (Read-GoiCfg) $ws }
        if (-not (Test-Path $jcide)) { throw "Khong thay JCIDE: $jcide" }
        if (Get-Process jcvm_Default -ErrorAction SilentlyContinue) { throw 'Dang co the ao chay. Vao cua so JCIDE do, bam Shift+F5 va dong lai roi mo phan moi.' }
        Start-Process $jcide -ArgumentList "`"$sln`"" -WorkingDirectory (Split-Path $jcide)
        "Da mo $($p.ten). Trong JCIDE: F7 (build) -> doi 'Task done' -> Ctrl+F8 (Run) -> chay: jcide.cmd kiem $($p.ten)"
    }
    'kiem' {
        $p = Get-Phan $Ten
        $thu = "$goc\build\jcide"
        New-Item -ItemType Directory -Force $thu | Out-Null
        $tep = "$thu\$($p.ten).apdu"
        [IO.File]::WriteAllLines($tep, (Get-KichBan $p), (New-Object Text.UTF8Encoding($false)))
        Push-Location $goc
        try { & "$goc\chay.cmd" "--pcsc=$dauDoc" $tep } finally { Pop-Location }
        exit $LASTEXITCODE
    }
    default { throw "Lenh khong hop le: $Lenh (danhsach | tao | mo | kiem)" }
}
