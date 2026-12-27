#Requires -Version 7.3
$ErrorActionPreference='Stop'
$PSNativeCommandUseErrorActionPreference=$true
Set-Location -LiteralPath $PSScriptRoot
New-Item -ItemType Directory -Force .build | Out-Null

$localJdk=Get-ChildItem -Directory .build -Filter 'jdk-17*' | Select-Object -First 1
if($localJdk){$env:JAVA_HOME=$localJdk.FullName}
if($env:JAVA_HOME){$env:PATH="$env:JAVA_HOME\bin;$env:PATH"}
Get-Command javac,jar,java -ErrorAction Stop | Out-Null

function Get-ShipianDependency([string]$Name, [string]$Path, [string]$SHA256) {
    $dest=Join-Path $PSScriptRoot ".build/$Name.jar"
    if(!(Test-Path -LiteralPath $dest)){
        $temp="$dest.$([guid]::NewGuid()).part"
        try{
            Invoke-WebRequest -Uri "https://repo.maven.apache.org/maven2/$Path" -OutFile $temp -TimeoutSec 90 -MaximumRetryCount 2
            if((Get-FileHash -LiteralPath $temp).Hash -ne $SHA256){throw "SHA-256 mismatch for $Name"}
            Move-Item -LiteralPath $temp -Destination $dest
        }finally{
            if(Test-Path -LiteralPath $temp){Remove-Item -LiteralPath $temp -Force}
        }
    }
    if((Get-FileHash -LiteralPath $dest).Hash -ne $SHA256){throw "Check the cached dependency $dest (unexpected SHA-256)"}
}

Get-ShipianDependency jsoup 'org/jsoup/jsoup/1.18.3/jsoup-1.18.3.jar' '5BE1CCD3228AE5FD6EED1BD6D827BAC2BC65B91C20E9957D16EA65F739F15302'
Get-ShipianDependency json 'org/json/json/20250517/json-20250517.jar' '3EA61B2A06E31EDF1C91134FE9106B0EBB16628BE169F3DB75BC7A2B06B45796'
