# Descarga 1 minuto de SoccerTrack v2 (CC BY 4.0) a backend\pruebas\clip.mp4
# Uso:  .\descargar_clip.ps1 -Token hf_xxx [-Inicio 00:10:00] [-Segundos 60]
# Requisitos: ffmpeg y curl.exe en el PATH, y haber aceptado los terminos del dataset en
# https://huggingface.co/datasets/atomscott/soccertrack-v2
param(
    [Parameter(Mandatory = $true)][string]$Token,
    [string]$Inicio = "00:10:00",
    [int]$Segundos = 60
)
$ErrorActionPreference = "Stop"
$url = "https://huggingface.co/datasets/atomscott/soccertrack-v2/resolve/main/videos/117092/117092_panorama_1st_half.mp4"
$dir = Join-Path $PSScriptRoot "pruebas"
New-Item -ItemType Directory -Force $dir | Out-Null

$cdn = curl.exe -s -o NUL -w "%{redirect_url}" -H "Authorization: Bearer $Token" $url
if (-not $cdn) { throw "Sin redireccion: revisa el token y que hayas aceptado los terminos del dataset." }

ffmpeg -y -ss $Inicio -i "$cdn" -t $Segundos -c copy (Join-Path $dir "clip.mp4")
Write-Host "Listo: $dir\clip.mp4"
