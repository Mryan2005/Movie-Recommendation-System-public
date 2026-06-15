@echo off
chcp 65001 >nul
setlocal enabledelayedexpansion

:: ============================================================
::  电影推荐系统 — Python + Node.js 依赖一键安装 (Windows)
:: ============================================================

echo.
echo ╔══════════════════════════════════════════════════════╗
echo ║     电影推荐系统 — 全部依赖一键安装                    ║
echo ╚══════════════════════════════════════════════════════╝
echo.

set "HAS_ERROR=0"

:: ============================================================
:: Part 1: Python 依赖
:: ============================================================
echo ─────────────────────────────────────────────
echo  [Part 1/2] Python 依赖安装
echo ─────────────────────────────────────────────
echo.

where python >nul 2>&1
if %errorlevel% neq 0 (
    echo [警告] 未检测到 Python，跳过 Python 依赖安装。
    echo        如需使用推荐模型训练或 AgentSimulation，请先安装 Python 3.10+。
    echo.
    set "HAS_ERROR=1"
    goto :npm_install
)

for /f "tokens=2 delims= " %%v in ('python --version 2^>^&1') do set PY_VER=%%v
echo [信息] Python 版本: %PY_VER%

echo [1/3] 升级 pip...
python -m pip install --upgrade pip --quiet

echo [2/3] 安装核心依赖 (AgentSimulation + 模型训练 + 备用推理)...
python -m pip install -r "%~dp0requirements-all.txt"
if %errorlevel% neq 0 (
    echo [警告] 部分 Python 依赖安装失败。
    set "HAS_ERROR=1"
)

echo [3/3] 验证 PyTorch...
python -c "import torch; print(f'       PyTorch {torch.__version__}, CUDA: {torch.cuda.is_available()}')" 2>nul
if %errorlevel% neq 0 (
    echo [提示] 如需 GPU 训练，请前往 https://pytorch.org 安装 CUDA 版 PyTorch
)

echo.
echo [完成] Python 依赖安装结束。
echo.

:: ============================================================
:: Part 2: Node.js 依赖
:: ============================================================
:npm_install
echo ─────────────────────────────────────────────
echo  [Part 2/2] Node.js 依赖安装
echo ─────────────────────────────────────────────
echo.

where node >nul 2>&1
if %errorlevel% neq 0 (
    echo [警告] 未检测到 Node.js，跳过 npm 依赖安装。
    echo        如需运行前端或 Prisma，请先安装 Node.js 22.16+。
    echo        下载地址: https://nodejs.org/
    goto :done
)

for /f "tokens=1 delims=v" %%v in ('node --version 2^>^&1') do echo [信息] Node.js 版本: %%v

:: -------- NodejsFrontend --------
echo.
echo [1/2] 安装前端依赖 (NodejsFrontend)...
echo        vue + vue-router + vite
cd /d "%~dp0NodejsFrontend"
if exist package.json (
    call npm install
    if %errorlevel% neq 0 (
        echo [警告] 前端依赖安装失败。
        set "HAS_ERROR=1"
    )
) else (
    echo [跳过] 未找到 package.json
)

:: -------- Prisma --------
echo.
echo [2/2] 安装 Prisma 依赖 (prisma)...
echo        prisma + @prisma/client + mysql2 + typescript
cd /d "%~dp0prisma"
if exist package.json (
    call npm install
    if %errorlevel% neq 0 (
        echo [警告] Prisma 依赖安装失败。
        set "HAS_ERROR=1"
    )
) else (
    echo [跳过] 未找到 package.json
)

:: 回到根目录
cd /d "%~dp0"

:: ============================================================
:: 完成
:: ============================================================
:done
echo.
echo ╔══════════════════════════════════════════════════════╗
echo ║  安装完成！                                        ║
echo ╚══════════════════════════════════════════════════════╝
echo.
echo   已安装的模块:
echo.
echo   [Python]
echo   - AgentSimulation:      PySide6 + requests
echo   - DeepCTR-PyTorch:      torch + deepctr-torch + sklearn + pandas + pymysql
echo   - PythonBackend:        beautifulsoup4 + selenium
echo   - RecommendationModule: torch + deepctr-torch (共用)
echo.
echo   [Node.js]
echo   - NodejsFrontend:       vue + vue-router + vite
echo   - prisma:               prisma + @prisma/client + mysql2
echo.
if %HAS_ERROR%==1 (
    echo [警告] 部分依赖安装出现问题，请检查上方日志。
)

pause
