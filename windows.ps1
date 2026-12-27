#Requires -Version 7.3
. "$PSScriptRoot/prepare.ps1"
New-Item -Type Directory -Force .build/package,.build/win,dist | Out-Null
javac -encoding UTF-8 -cp '.build/json.jar;.build/jsoup.jar' -d .build/win core/Source.java core/Quality.java core/Queue.java core/Web.java core/Sites.java desktop/Desk.java
jar --create --file .build/package/shipian.jar --main-class app.shipian.Desk -C .build/win .
Copy-Item .build/jsoup.jar .build/package -Force
Copy-Item .build/json.jar .build/package/json.jar -Force
java '-Dfile.encoding=UTF-8' -cp '.build/package/*' app.shipian.Desk --icon
$dest="dist"
if(Test-Path dist/拾片){$dest=".build/pc-"+[guid]::NewGuid().ToString('N').Substring(0,6)}
jpackage --name 拾片 --type app-image --input .build/package --dest $dest --main-jar shipian.jar --main-class app.shipian.Desk --add-modules java.base,java.desktop,jdk.crypto.ec,jdk.charsets --icon .build/shipian.ico --app-version 1.2 --java-options "-Dfile.encoding=UTF-8" --java-options "-Djava.net.useSystemProxies=true"
if($dest -ne 'dist'){Copy-Item "$dest/拾片" -Destination dist -Recurse -Force}
if(Test-Path 使用说明.txt){Copy-Item 使用说明.txt dist/拾片/ -Force}
Copy-Item licenses/jsoup-LICENSE.txt,LICENSE,THIRD_PARTY.md dist/拾片/ -Force
Compress-Archive -LiteralPath dist/拾片 -DestinationPath dist/拾片-Windows.zip -Force
