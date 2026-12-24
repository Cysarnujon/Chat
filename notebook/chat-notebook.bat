@echo off
rem Chat Notebook - lancador (dois cliques neste arquivo).
rem Roda o chat-notebook.ps1 que fica na mesma pasta, usando o
rem Windows PowerShell que ja vem no Windows 10/11.
rem A janela fica aberta: feche a janela (ou aperte Q nela) para parar.

chcp 65001 >nul
title Chat Notebook
cd /d "%~dp0"

if not exist "%~dp0chat-notebook.ps1" (
    echo Nao achei o arquivo chat-notebook.ps1 nesta pasta.
    echo Os dois arquivos precisam ficar juntos: chat-notebook.bat
    echo e chat-notebook.ps1.
    echo.
    pause
    exit /b 1
)

"%SystemRoot%\System32\WindowsPowerShell\v1.0\powershell.exe" -NoProfile -ExecutionPolicy Bypass -File "%~dp0chat-notebook.ps1" %*

echo.
echo O Chat Notebook parou.
echo Aperte uma tecla para fechar esta janela.
pause >nul
