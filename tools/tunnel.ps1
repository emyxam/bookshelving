# Expose l'application (http://localhost:8080) en https avec un vrai certificat, via un tunnel Cloudflare
# gratuit (sans compte). Indispensable pour la camera en direct sur telephone.
# L'adresse https://xxx.trycloudflare.com s'affiche dans la sortie ; elle change a chaque lancement.
# ATTENTION : tant que le tunnel tourne, l'application est joignable depuis Internet par cette adresse.
# Ctrl+C pour arreter.
$ErrorActionPreference = "Stop"
$bin = Join-Path $PSScriptRoot "bin\cloudflared.exe"
if (-not (Test-Path $bin)) {
    New-Item -ItemType Directory -Force (Split-Path $bin) | Out-Null
    Write-Host "Telechargement de cloudflared..."
    [Net.ServicePointManager]::SecurityProtocol = [Net.SecurityProtocolType]::Tls12
    Invoke-WebRequest -UseBasicParsing `
        "https://github.com/cloudflare/cloudflared/releases/latest/download/cloudflared-windows-amd64.exe" -OutFile $bin
    if ((Get-AuthenticodeSignature $bin).Status -ne "Valid") { Remove-Item $bin; throw "Signature de cloudflared invalide" }
}
Write-Host "Cherchez la ligne https://....trycloudflare.com ci-dessous et ouvrez-la sur le telephone (+ /scan)."
& $bin tunnel --no-autoupdate --url http://localhost:8080
