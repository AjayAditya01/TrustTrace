$ErrorActionPreference = "Stop"

$root = Split-Path -Parent $MyInvocation.MyCommand.Path
Write-Host "Starting TrustTrace stack from $root" -ForegroundColor Green

# 1. Start Python FastAPI ML Engine on 127.0.0.1:8000
Start-Process powershell -ArgumentList "-NoExit", "-Command", "cd '$root\ml-engine'; .\.venv\Scripts\python.exe -m uvicorn main:app --host 127.0.0.1 --port 8000"

# 2. Start Java Spring Boot Backend on localhost:8085
Start-Process powershell -ArgumentList "-NoExit", "-Command", "cd '$root\backend'; .\mvnw.cmd spring-boot:run"

# 3. Start React Vite Frontend on localhost:5173
Start-Process powershell -ArgumentList "-NoExit", "-Command", "cd '$root\frontend'; npm.cmd run dev -- --port 5173"

Write-Host "Services launching:"
Write-Host "  - Python ML Engine: http://127.0.0.1:8000/health"
Write-Host "  - Java Backend:     http://localhost:8085/api/system/health"
Write-Host "  - React Frontend:   http://localhost:5173"
