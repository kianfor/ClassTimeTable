# 离线课表 App 手动构建脚本:aapt2 -> javac -> d8 -> 打包 -> zipalign -> apksigner
# 注意: aapt2 等原生工具不支持非 ASCII 路径,故通过 TEMP 下的 junction 以英文路径访问项目
$ErrorActionPreference = 'Stop'
$realRoot = Split-Path -Parent $MyInvocation.MyCommand.Path
$work = Join-Path $env:TEMP 'ct-build'
New-Item -ItemType Directory -Force -Path $work | Out-Null
$root = Join-Path $work 'proj'
if (-not (Test-Path $root)) {
    New-Item -ItemType Junction -Path $root -Target $realRoot | Out-Null
}
$sdk   = Join-Path $root 'sdk'
$bt    = Join-Path $sdk 'build-tools\34.0.0'
$jar   = Join-Path $sdk 'platforms\android-34\android.jar'
$app   = Join-Path $root 'app'
$build = Join-Path $root 'build'
$dist  = Join-Path $root 'dist'
$py    = 'C:\Users\lenovo\.dsh\dsh-runtimes\dsh-primary-runtime\dependencies\python\python.exe'

New-Item -ItemType Directory -Force -Path $build, "$build\gen", "$build\classes", "$build\dex", $dist | Out-Null

Write-Host '== 1/6 aapt2 compile resources =='
& "$bt\aapt2.exe" compile --dir "$app\res" -o "$build\res.zip"
if ($LASTEXITCODE -ne 0) { throw 'aapt2 compile failed' }

Write-Host '== 2/6 aapt2 link + R.java =='
& "$bt\aapt2.exe" link -o "$build\base.apk" -I $jar `
    --manifest "$app\AndroidManifest.xml" --java "$build\gen" `
    --min-sdk-version 26 --target-sdk-version 34 `
    --version-code 3 --version-name 1.1.1 --auto-add-overlay "$build\res.zip"
if ($LASTEXITCODE -ne 0) { throw 'aapt2 link failed' }

Write-Host '== 3/6 javac =='
$sources = @((Get-ChildItem "$app\src" -Recurse -Filter *.java).FullName) +
           @((Get-ChildItem "$build\gen" -Recurse -Filter *.java).FullName)
javac --release 17 -encoding UTF-8 -classpath $jar -d "$build\classes" @sources
if ($LASTEXITCODE -ne 0) { throw 'javac failed' }

Write-Host '== 4/6 d8 dex =='
$classes = (Get-ChildItem "$build\classes" -Recurse -Filter *.class).FullName
$r8 = Join-Path $sdk 'r8.jar'
if (Test-Path $r8) {
    # 新版独立 R8(build-tools 34 自带的 d8 对 JDK25 产物有兼容 bug)
    java -cp $r8 com.android.tools.r8.D8 --release --lib $jar --min-api 26 --output "$build\dex" @classes
} else {
    & "$bt\d8.bat" --release --lib $jar --min-api 26 --output "$build\dex" @classes
}
if ($LASTEXITCODE -ne 0) { throw 'd8 failed' }

Write-Host '== 5/6 pack + zipalign =='
& $py "$root\pack_apk.py" "$build\base.apk" "$build\dex\classes.dex" "$build\unsigned.apk"
if ($LASTEXITCODE -ne 0) { throw 'pack failed' }
& "$bt\zipalign.exe" -f 4 "$build\unsigned.apk" "$build\aligned.apk"
if ($LASTEXITCODE -ne 0) { throw 'zipalign failed' }

Write-Host '== 6/6 sign =='
$ks = "$build\debug.keystore"
if (-not (Test-Path $ks)) {
    & "$env:JAVA_HOME\bin\keytool.exe" -genkeypair -keystore $ks -storepass android -keypass android -alias debug `
        -dname 'CN=Offline Timetable, OU=Dev, O=Local, C=CN' -keyalg RSA -keysize 2048 -validity 10000
    if ($LASTEXITCODE -ne 0) { throw 'keytool failed' }
}
& "$bt\apksigner.bat" sign --ks $ks --ks-pass pass:android --key-pass pass:android `
    --out "$dist\ClassTimetable.apk" "$build\aligned.apk"
if ($LASTEXITCODE -ne 0) { throw 'apksigner sign failed' }
& "$bt\apksigner.bat" verify --print-certs "$dist\ClassTimetable.apk"
if ($LASTEXITCODE -ne 0) { throw 'apksigner verify failed' }

Write-Host "BUILD_OK: $dist\ClassTimetable.apk"
Get-Item "$dist\ClassTimetable.apk" | Select-Object Name, Length
