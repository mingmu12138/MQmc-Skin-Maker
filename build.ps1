# 一键编译并打包 exe（Windows，需要 JDK 17）
# 用法：powershell -ExecutionPolicy Bypass -File build.ps1
$ErrorActionPreference = 'Stop'
$root = Split-Path -Parent $MyInvocation.MyCommand.Path
Set-Location $root

$jdk = $env:JAVA_HOME
if (-not $jdk) { $jdk = 'C:\Users\1\jdk17' }
$javac = Join-Path $jdk 'bin\javac.exe'
$jar = Join-Path $jdk 'bin\jar.exe'
$jpackage = Join-Path $jdk 'bin\jpackage.exe'
foreach ($e in @($javac, $jar, $jpackage)) {
    if (-not (Test-Path $e)) { throw "找不到 $e，请设置 JAVA_HOME 指向 JDK 17" }
}

Remove-Item -Recurse -Force build, dist -ErrorAction SilentlyContinue
New-Item -ItemType Directory -Force -Path build\classes, build\app | Out-Null

$srcs = (Get-ChildItem -Recurse -Filter *.java src).FullName
[IO.File]::WriteAllLines((Join-Path $root 'build\sources.txt'), $srcs, (New-Object System.Text.UTF8Encoding($false)))
& $javac -encoding UTF-8 -d build\classes "@build\sources.txt"
Copy-Item "src\com\flint\skintool\icon*.png" -Destination build\classes
& $jar cfe "build\app\mcskin.jar" com.flint.skintool.Main -C build\classes .

& $jpackage --type app-image --name "MQmcSkinMaker" --app-version 1.2.4 `
    --vendor "布鲁托是小馋猫" --copyright "布鲁托是小馋猫" `
    --icon "$root\icon.ico" --input build\app --main-jar mcskin.jar `
    --main-class com.flint.skintool.Main --java-options "-Xmx512m" `
    --add-modules java.base,java.desktop,java.logging,java.prefs,java.datatransfer,jdk.unsupported,java.xml `
    --dest "$root\dist"

# jpackage 在 UTF-8 代码页下用中文 --name 会漏掉 app 目录里的 cfg，先出 ASCII 名再改回中文
$ascii = Join-Path $root 'dist\MQmcSkinMaker'
$cn = Join-Path $root 'dist\MQmc皮肤制作器'
if (-not (Test-Path (Join-Path $ascii 'app\MQmcSkinMaker.cfg'))) {
    throw "jpackage 没有生成 app\MQmcSkinMaker.cfg，包是坏的"
}
Rename-Item (Join-Path $ascii 'MQmcSkinMaker.exe') 'MQmc皮肤制作器.exe'
Rename-Item (Join-Path $ascii 'app\MQmcSkinMaker.cfg') 'MQmc皮肤制作器.cfg'
Rename-Item $ascii 'MQmc皮肤制作器'

Write-Host "完成：dist\MQmc皮肤制作器\MQmc皮肤制作器.exe"

