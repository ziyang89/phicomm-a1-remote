param(
    [string]$Sdk = $env:ANDROID_HOME,
    [string]$Jdk = $env:JAVA_HOME
)
$ErrorActionPreference = 'Stop'
if (-not $Sdk) { $Sdk = "$env:LOCALAPPDATA\Android\Sdk" }
if (-not $Jdk) { throw 'Specify -Jdk (JDK 17 directory)' }
$bt = "$Sdk\build-tools"
$android = "$Sdk\platform\android.jar"
if (Test-Path "$Sdk\platforms\android-35\android.jar") {
    $android = "$Sdk\platforms\android-35\android.jar"
    $bt = "$Sdk\build-tools\35.0.0"
}
function Invoke-BuildTool([string]$exe) {
    & $exe @args
    if ($LASTEXITCODE -ne 0) {throw "$exe exited with $LASTEXITCODE"}
}
Push-Location $PSScriptRoot
try {
    $out = "$PSScriptRoot\build\package"
    $tmp = "$out\$([guid]::NewGuid().ToString('N'))"
    New-Item -ItemType Directory -Path "$tmp\classes" | Out-Null
    $src = "$PSScriptRoot\app\src\main"
    $manifest = [xml](Get-Content -LiteralPath "$src\AndroidManifest.xml" -Encoding UTF8 -Raw)
    $manifest.manifest.SetAttribute('package','home.air.a1')
    $manifest.Save("$tmp\AndroidManifest.xml")
    Invoke-BuildTool "$bt\aapt2.exe" compile --dir "$src\res" -o "$tmp\res.zip"
    New-Item -ItemType Directory -Path "$tmp\gen" | Out-Null
    Invoke-BuildTool "$bt\aapt2.exe" link -I $android --manifest "$tmp\AndroidManifest.xml" --java "$tmp\gen" --min-sdk-version 26 --target-sdk-version 35 --version-code 3 --version-name 1.1.1 -o "$tmp\raw.apk" "$tmp\res.zip"
    $sources = Get-ChildItem "$src\java" -Recurse -Filter '*.java' | Select-Object -ExpandProperty FullName
    $generated = Get-ChildItem "$tmp\gen" -Recurse -Filter '*.java' | Select-Object -ExpandProperty FullName
    $sources = @($sources) + @($generated)
    Invoke-BuildTool "$Jdk\bin\javac.exe" -encoding UTF-8 -source 8 -target 8 -bootclasspath "$android;$bt\core-lambda-stubs.jar" -d "$tmp\classes" @sources
    Invoke-BuildTool "$Jdk\bin\jar.exe" cf "$tmp\app.jar" -C "$tmp\classes" .
    Invoke-BuildTool "$Jdk\bin\java.exe" -cp "$bt\lib\d8.jar" com.android.tools.r8.D8 --release --min-api 26 --lib $android --output $tmp "$tmp\app.jar"
    Invoke-BuildTool "$Jdk\bin\jar.exe" uf "$tmp\raw.apk" -C $tmp classes.dex
    Invoke-BuildTool "$bt\zipalign.exe" -f 4 "$tmp\raw.apk" "$tmp\aligned.apk"
    $keys = "$env:LOCALAPPDATA\A1RemoteSigning"
    if (-not (Test-Path $keys)) {
        New-Item -ItemType Directory -Path $keys | Out-Null
        $random = New-Object byte[] 32
        [Security.Cryptography.RandomNumberGenerator]::Create().GetBytes($random)
        $env:A1_SIGN = [Convert]::ToBase64String($random)
        ConvertTo-SecureString -String $env:A1_SIGN -AsPlainText -Force | ConvertFrom-SecureString | Set-Content -LiteralPath "$keys\local.dpapi"
    } else {
        $secure = Get-Content -LiteralPath "$keys\local.dpapi" | ConvertTo-SecureString
        $env:A1_SIGN = [Net.NetworkCredential]::new('', $secure).Password
    }
    if (-not (Test-Path "$keys\a1.p12")) {
        Invoke-BuildTool "$Jdk\bin\keytool.exe" -genkeypair -keystore "$keys\a1.p12" -storetype PKCS12 -alias a1 '-storepass:env' A1_SIGN -keyalg RSA -keysize 3072 -validity 10000 -dname 'CN=A1 Remote'
    }
    $apk = "$out\A1-Remote.apk"
    Invoke-BuildTool "$Jdk\bin\java.exe" -jar "$bt\lib\apksigner.jar" sign --ks "$keys\a1.p12" --ks-pass env:A1_SIGN --v4-signing-enabled false --out $apk "$tmp\aligned.apk"
    Invoke-BuildTool "$Jdk\bin\java.exe" -jar "$bt\lib\apksigner.jar" verify --verbose $apk
    Invoke-BuildTool "$bt\zipalign.exe" -c 4 $apk
    Get-FileHash $apk -Algorithm SHA256 | Format-List
} finally {
    Remove-Item Env:A1_SIGN -ErrorAction SilentlyContinue
    Pop-Location
}
