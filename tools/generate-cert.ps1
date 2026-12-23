# Cree une autorite de certification (CA) locale et un certificat https signe par elle.
# Une fois ca.crt installe sur le telephone, Chrome considere https://<ip-du-pc>:8443 comme sur
# (pas d'avertissement) et autorise la camera.
#
# La CA est conservee entre deux executions : si l'adresse IP du PC change, relancez ce script,
# seul le certificat du serveur est regenere et il n'y a rien a reinstaller sur le telephone.
$ErrorActionPreference = "Continue"

$root = Split-Path -Parent $PSScriptRoot
$certDir = Join-Path $root "certs"
New-Item -ItemType Directory -Force $certDir | Out-Null

$pass = "changeit"
$caStore = Join-Path $certDir "ca.p12"
$caCrt = Join-Path $certDir "ca.crt"
$keystore = Join-Path $certDir "dev-keystore.p12"
$csr = Join-Path $certDir "dev.csr"
$devCrt = Join-Path $certDir "dev.crt"

# keytool n'est pas toujours dans le PATH : on le cherche dans le JDK utilise par "java"
$keytool = (Get-Command keytool -ErrorAction SilentlyContinue).Source
if (-not $keytool) {
    $javaHome = if ($env:JAVA_HOME) { $env:JAVA_HOME } else {
        ((cmd /c "java -XshowSettings:properties -version 2>&1") | Select-String "java.home = (.+)").Matches[0].Groups[1].Value.Trim()
    }
    $keytool = Join-Path $javaHome "bin\keytool.exe"
}

function Invoke-Keytool {
    & $keytool @args 2>&1 | Out-Null
    if ($LASTEXITCODE -ne 0) { throw "keytool a echoue : $args" }
}

# Adresses IPv4 locales de la machine, pour que le certificat soit valable depuis le telephone
$ips = Get-NetIPAddress -AddressFamily IPv4 |
    Where-Object { $_.IPAddress -notlike "169.254.*" } |
    Select-Object -ExpandProperty IPAddress
$san = "dns:localhost," + (($ips | ForEach-Object { "ip:$_" }) -join ",")

# 1. Autorite de certification (une seule fois)
if (-not (Test-Path $caStore)) {
    Invoke-Keytool -genkeypair -alias ca -keyalg RSA -keysize 2048 -validity 3650 `
        -storetype PKCS12 -keystore $caStore -storepass $pass `
        -dname "CN=Stephen King Books - CA locale" -ext "bc:c" -ext "KU=keyCertSign,cRLSign"
    Write-Host "Nouvelle autorite de certification creee (a installer sur le telephone)."
}
Invoke-Keytool -exportcert -alias ca -keystore $caStore -storepass $pass -rfc -file $caCrt

# 2. Certificat du serveur, signe par la CA
foreach ($f in $keystore, $csr, $devCrt) { if (Test-Path $f) { Remove-Item $f } }
Invoke-Keytool -genkeypair -alias dev -keyalg RSA -keysize 2048 -validity 397 `
    -storetype PKCS12 -keystore $keystore -storepass $pass -dname "CN=stephen-king-books"
Invoke-Keytool -certreq -alias dev -keystore $keystore -storepass $pass -file $csr
Invoke-Keytool -gencert -alias ca -keystore $caStore -storepass $pass -infile $csr -outfile $devCrt -rfc `
    -validity 397 -ext "SAN=$san" -ext "KU=digitalSignature,keyEncipherment" -ext "EKU=serverAuth"
Invoke-Keytool -importcert -alias ca -keystore $keystore -storepass $pass -file $caCrt -noprompt
Invoke-Keytool -importcert -alias dev -keystore $keystore -storepass $pass -file $devCrt
Remove-Item $csr, $devCrt

Write-Host ""
Write-Host "Certificat https cree : $keystore"
Write-Host "Autorite a installer sur le telephone : $caCrt"
Write-Host "  (telechargeable depuis le telephone sur https://<ip>:8443/ca.crt une fois l'appli lancee)"
Write-Host "Adresses a ouvrir depuis le telephone (meme Wi-Fi) :"
$ips | Where-Object { $_ -ne "127.0.0.1" } | ForEach-Object { Write-Host "  https://${_}:8443/scan" }
