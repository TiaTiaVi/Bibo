@echo off
REM ============================================================
REM  Double-click this file to generate Bibo's real voice-over.
REM  It uses Windows' built-in voices to create .wav files in
REM  app\src\main\res\raw, then you rebuild the app to hear them.
REM ============================================================
powershell -NoProfile -ExecutionPolicy Bypass -File "%~dp0generate_bibo_voice.ps1"
