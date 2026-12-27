@echo off
setlocal
cd /d "%~dp0"
where py >nul 2>nul
if errorlevel 1 (
  echo Python 3 is required. Install it from https://www.python.org/downloads/windows/
  echo Enable "Add Python to PATH" during installation.
  pause
  exit /b 1
)
py -3 -m venv .venv
if errorlevel 1 goto error
call .venv\Scripts\activate.bat
python -m pip install --upgrade pip
if errorlevel 1 goto error
pip install -r requirements.txt
if errorlevel 1 goto error
python music_ai_desktop.py
goto end
:error
echo Installation failed. Check the error above.
pause
exit /b 1
:end
endlocal
