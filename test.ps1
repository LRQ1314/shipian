#Requires -Version 7.3
. "$PSScriptRoot/prepare.ps1"
$classes='.build/tests'
New-Item -ItemType Directory -Force $classes | Out-Null
$cp='.build/json.jar;.build/jsoup.jar'
$files=(Get-ChildItem core,tests -Filter '*.java').FullName
javac -encoding UTF-8 --release 17 -cp $cp -d $classes @files desktop/Desk.java
foreach($test in 'Check','QualityTest','WebTest'){
    java '-Dfile.encoding=UTF-8' -ea -cp "$classes;$cp" "app.shipian.$test"
}
