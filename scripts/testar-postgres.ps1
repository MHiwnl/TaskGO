# Roda os testes que precisam do Postgres de verdade (corridas de dinheiro, migrações), num banco de teste separado.
# O banco taskgo_corrida é apagado e recriado a cada execução; o taskgo_db (dados do site) não é tocado.
# Uso, na raiz do projeto, com o TaskGO no ar (.\scripts\iniciar.ps1):  .\scripts\testar-postgres.ps1
# Sem ErrorActionPreference=Stop: no PowerShell 5.1 o aviso que o Java escreve no stderr viraria erro fatal; o $LASTEXITCODE decide.
Set-Location (Split-Path $PSScriptRoot -Parent)

function Ler-Env([string]$nome) {
    $linha = Get-Content .env | Where-Object { $_ -match "^$nome=" } | Select-Object -First 1
    if (-not $linha) { throw "Falta $nome no .env" }
    return ($linha -replace "^$nome=", '').Trim().Trim('"')
}
$usuario = Ler-Env 'DB_USERNAME'
$senha = Ler-Env 'DB_PASSWORD'

docker compose exec -T db psql -U $usuario -d taskgo_db -qc 'drop database if exists taskgo_corrida' -c 'create database taskgo_corrida'
if ($LASTEXITCODE -ne 0) { throw 'Não foi possível recriar o banco de teste. O TaskGO está no ar?' }

$backend = (Resolve-Path backend).Path
docker run --rm --network taskgo_default `
    -e TASKGO_PG_URL=jdbc:postgresql://db:5432/taskgo_corrida -e TASKGO_PG_USER=$usuario -e TASKGO_PG_PASSWORD=$senha `
    -v "${backend}:/w" -v taskgo-m2:/root/.m2 -w /w maven:3.9.9-eclipse-temurin-17 `
    mvn -B test -Dtest='*PostgresTest'
$codigo = $LASTEXITCODE

docker compose exec -T db psql -U $usuario -d taskgo_db -qc 'drop database if exists taskgo_corrida' | Out-Null
if ($codigo -ne 0) { Write-Host 'Testes no Postgres FALHARAM.' -ForegroundColor Red; exit $codigo }
Write-Host 'Testes no Postgres passaram.' -ForegroundColor Green
