# Tao (hoac cap nhat ma nguon) du an JCIDE "TheSinhVien" cho applet de tai sinhvien.StudentCard.
# Cung khuon voi thuc-hanh\cong-cu\jcide\jcide.ps1. Bo JCKit 7.3.0.0 cai o C:\JavaCardKit.
# File co y viet khong dau.
#
#   .\jcide-thesinhvien.ps1                 tao C:\workspace\TheSinhVien (da co thi bao va thoat)
#   .\jcide-thesinhvien.ps1 -Mo             tao neu chua co, roi mo bang JCIDE
#   .\jcide-thesinhvien.ps1 -CapNhat        chep lai StudentCard.java vao du an (khong dung toi cau hinh khac)
#   .\jcide-thesinhvien.ps1 -ThuMuc D:\x    dat du an o noi khac (mac dinh C:\workspace)
#   .\jcide-thesinhvien.ps1 -CoPuk          them PUK quan tri vao tham so cai dat (xem bao-cao\lan-1.md muc 3.1)
param(
    [string]$ThuMuc = 'C:\workspace',
    [switch]$Mo,
    [switch]$CapNhat,
    [switch]$CoPuk
)
$ErrorActionPreference = 'Stop'
$goc = (Resolve-Path "$PSScriptRoot\..\..").Path
$kit = 'C:\JavaCardKit'
$jcide = "$kit\SDK\Tools\JCIDE\JCIDE.exe"
$n = 'TheSinhVien'
$goi = 'sinhvien'
$aidGoi = '4B 4D 41 53 56 01'          # "KMASV" + 01
$aidApplet = '4B 4D 41 53 56 01 01'
# Tham so cai dat = PIN quan tri "87654321" (de trong thi applet tu choi cai: F-01)
$param = '38 37 36 35 34 33 32 31'
if ($CoPuk) { $param += ' 00 38 37 36 35 34 33 32 31 30 39 38 37' }   # . 00 . "876543210987"

$nguon = "$goc\code\applet\src\sinhvien\StudentCard.java"
if (-not (Test-Path $nguon)) { throw "Khong thay ma applet: $nguon" }
if (-not (Test-Path $jcide)) { throw "Khong thay JCIDE: $jcide (xem bao-cao\cai-dat-cau-hinh.md)" }

function Write-Tep($duong, $noiDung) { [IO.File]::WriteAllText($duong, $noiDung, (New-Object Text.UTF8Encoding($false))) }

$thu = "$ThuMuc\$n"
$pr = "$thu\$n"
if (Test-Path $thu) {
    if ($CapNhat) {
        Copy-Item -Force $nguon "$pr\src\$goi\StudentCard.java"
        "da chep lai StudentCard.java vao $pr\src\$goi"
    } else {
        "da co: $thu (dung -CapNhat de chep lai ma nguon)"
    }
} else {
    New-Item -ItemType Directory -Force "$pr\src\$goi", "$pr\bin", "$thu\.jcideslndata\$n\BuildAndDebugConfigItem" | Out-Null
    Copy-Item $nguon "$pr\src\$goi\StudentCard.java"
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
    # _Encoding UTF-8: chu thich tieng Viet co dau khong con canh bao "unmappable character" (R-01)
    Write-Tep "$pr\$n.jcproj" @"
<JavaCardProject name="$n" version="2">
<USER location="src/">
<PKG name="$goi" aid="$aidGoi" major="1" minor="0">
<APPLET aid="$aidApplet" instanceaid="$aidApplet" parameter="$param" authority="" privileges="" index="2001" name="StudentCard"/>
</PKG>
</USER>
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
<_Encoding>UTF-8</_Encoding>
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
                <PKG project_name="$n" pkg_name="$goi" aid="$aidGoi" major="1" minor="0">
                    <APPLET aid="$aidApplet" authority="" instanceaid="$aidApplet" parameter="$param" privileges="" index="2002" name="StudentCard" />
                </PKG>
            </InstallConfig>
            <ScriptConfig before_build="" after_build="" />
        </ConfigItem>
    </Config>
</JavaCardConfiguration>
"@
    "da tao: $thu"
}

if ($Mo) {
    if (Get-Process jcvm_Default -ErrorAction SilentlyContinue) { throw 'Dang co the ao chay. Vao cua so JCIDE do, bam Shift+F5 va dong lai roi mo lai.' }
    Start-Process $jcide -ArgumentList "`"$thu\$n.jcsln`"" -WorkingDirectory (Split-Path $jcide)
    "Da mo $n. Trong JCIDE: F7 (build) -> doi 'Task done' -> Ctrl+F8 (Run)."
}
