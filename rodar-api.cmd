@echo off
rem =====================================================================
rem Liga a API do PDV (http://localhost:8080) usando o PostgreSQL.
rem
rem A senha do banco NAO esta neste arquivo: ela e lida da variavel de ambiente
rem LOJA_DB_SENHA do Windows. Se o terminal foi aberto antes de a variavel existir,
rem ele nao a enxerga; por isso a linha "for" busca o valor direto no registro do usuario.
rem
rem Para DESLIGAR: Ctrl+C (e responda S). Nunca feche a janela "na marra".
rem =====================================================================

if "%LOJA_DB_SENHA%"=="" (
    for /f "tokens=2,*" %%a in ('reg query HKCU\Environment /v LOJA_DB_SENHA 2^>nul ^| find "LOJA_DB_SENHA"') do set "LOJA_DB_SENHA=%%b"
)

if "%LOJA_DB_SENHA%"=="" (
    echo [ERRO] A variavel LOJA_DB_SENHA nao existe. Crie com:
    echo   [Environment]::SetEnvironmentVariable^("LOJA_DB_SENHA", "sua-senha", "User"^)
    exit /b 1
)

rem %~dp0 = a pasta onde este arquivo esta (loja-api\)
cd /d "%~dp0"
call "%~dp0mvnw.cmd" spring-boot:run
