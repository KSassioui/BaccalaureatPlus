# ===================================================
# Baccalaureat+ - Script de lancement
# ===================================================

# Configuration Maven
$MAVEN_HOME = "C:\apache-maven-3.9.6"
$env:Path = "$MAVEN_HOME\bin;$env:Path"

# Aller dans le dossier du projet
$scriptDir = Split-Path -Parent $MyInvocation.MyCommand.Path
Set-Location $scriptDir

Write-Host ""
Write-Host "========================================" -ForegroundColor Cyan
Write-Host "   Baccalaureat+ - Lancement" -ForegroundColor Cyan
Write-Host "========================================" -ForegroundColor Cyan
Write-Host ""

# Verifier que Maven est accessible
if (-not (Get-Command mvn -ErrorAction SilentlyContinue)) {
    Write-Host "ERREUR: Maven n'est pas trouve!" -ForegroundColor Red
    Write-Host "Verifiez que Maven est installe dans: $MAVEN_HOME" -ForegroundColor Yellow
    exit 1
}

Write-Host "Maven trouve: $(mvn -v | Select-Object -First 1)" -ForegroundColor Green
Write-Host ""

# Lancer l'application
Write-Host "Demarrage de l'application..." -ForegroundColor Yellow
Write-Host ""

mvn clean javafx:run
