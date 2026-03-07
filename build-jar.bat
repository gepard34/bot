@echo off
chcp 65001 >nul
set SRC=src
set OUT=out
set JAR=gamebot.jar

if not exist "%OUT%" mkdir "%OUT%"
javac -encoding UTF-8 -d "%OUT%" "%SRC%\Main.java" "%SRC%\GameBot.java" "%SRC%\BotFrame.java"
if errorlevel 1 ( echo Ошибка компиляции. & exit /b 1 )

jar cfm "%JAR%" manifest.txt -C "%OUT%" .
echo Готово: %JAR%
echo Запуск: java -jar %JAR%
