#Requires -Version 7.3
. "$PSScriptRoot/prepare.ps1"
$androidJar='.build/android-35/android.jar'
$tools='.build/android-15'
if(!(Test-Path $androidJar) -or !(Test-Path "$tools/lib/d8.jar")){
    $sdk=$env:ANDROID_HOME
    if(!$sdk){$sdk=$env:ANDROID_SDK_ROOT}
    if(!$sdk){throw "Set ANDROID_HOME to your Android SDK (API 35 and Build Tools 35.0.0)."}
    $androidJar=Join-Path $sdk 'platforms/android-35/android.jar'
    $tools=Join-Path $sdk 'build-tools/35.0.0'
}
if(!(Test-Path $androidJar) -or !(Test-Path "$tools/lib/d8.jar")){
    throw "Install platforms;android-35 and build-tools;35.0.0 in the Android SDK."
}
# Some Windows Android tools cannot read absolute paths with non-ASCII characters.
if($androidJar -match '[^\x00-\x7f]'){
    Copy-Item -LiteralPath $androidJar -Destination .build/platform.jar -Force
    $androidJar='.build/platform.jar'
}
$tools=(Resolve-Path -LiteralPath $tools).Path
$env:PATH="$tools;$env:PATH"
New-Item -ItemType Directory -Force .build/out,.build/dex,dist | Out-Null
aapt2 compile --dir android/res -o .build/resources.zip
New-Item -ItemType Directory -Force .build/licenses | Out-Null
Copy-Item licenses/jsoup-LICENSE.txt,LICENSE .build/licenses -Force
aapt2 link -A .build/licenses -o .build/base.apk --manifest android/AndroidManifest.xml -I $androidJar .build/resources.zip
javac -encoding UTF-8 --release 8 -classpath "$androidJar;.build/jsoup.jar" -d .build/out core/Source.java core/Quality.java core/Queue.java core/Web.java core/Sites.java android/Home.java
jar cf .build/app.jar -C .build/out .
java -cp "$tools/lib/d8.jar" com.android.tools.r8.D8 --min-api 29 --lib $androidJar --output .build/dex .build/app.jar .build/jsoup.jar
jar uf .build/base.apk -C .build/dex classes.dex
zipalign -f -p 4 .build/base.apk .build/aligned.apk
# The first build creates a local signing identity. Never commit either file.
if((Test-Path .build/release.p12) -ne (Test-Path .build/local.key)){
    throw "Incomplete signing pair. Restore release.p12 and local.key together."
}
try {
    if(!(Test-Path .build/release.p12)){
        $env:SHIPASS=[Guid]::NewGuid().ToString('N')
        keytool -genkeypair -alias shipian -keystore .build/release.p12 -storepass:env SHIPASS -keyalg RSA -keysize 3072 -validity 10000 -dname "CN=Shipian Local"
        $env:SHIPASS | Set-Content -Path .build/local.key -NoNewline
    }
    $env:SHIPASS=Get-Content .build/local.key -Raw
    java -jar "$tools/lib/apksigner.jar" sign --ks .build/release.p12 --ks-pass env:SHIPASS --v4-signing-enabled false --out dist/拾片.apk .build/aligned.apk
    java -jar "$tools/lib/apksigner.jar" verify --verbose dist/拾片.apk
} finally {
    $env:SHIPASS=$null
}
