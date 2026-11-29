@echo off
REM Jalankan bridge SignalDroid -> MetaTrader 5
REM Ganti token di bawah dengan nilai rahasia Anda sendiri.

set TOKEN=rahasia123
set PORT=8787

python bridge_server.py --token %TOKEN% --port %PORT%
pause
