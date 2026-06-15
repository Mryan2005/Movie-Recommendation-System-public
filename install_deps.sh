#!/usr/bin/env bash
# ============================================================
#  电影推荐系统 — Python + Node.js 依赖一键安装 (Linux/Mac)
# ============================================================

set -e

REPO_ROOT="$(cd "$(dirname "$0")" && pwd)"
HAS_WARNING=0

echo ""
echo "╔══════════════════════════════════════════════════════╗"
echo "║     电影推荐系统 — 全部依赖一键安装                    ║"
echo "╚══════════════════════════════════════════════════════╝"
echo ""

# ============================================================
# Part 1: Python 依赖
# ============================================================
echo "─────────────────────────────────────────────"
echo " [Part 1/2] Python 依赖安装"
echo "─────────────────────────────────────────────"
echo ""

if command -v python3 &>/dev/null; then
    PYTHON=python3
elif command -v python &>/dev/null; then
    PYTHON=python
else
    echo "[警告] 未检测到 Python，跳过 Python 依赖安装。"
    echo "       如需使用推荐模型训练或 AgentSimulation，请先安装 Python 3.10+。"
    echo ""
    HAS_WARNING=1
fi

if [ -n "$PYTHON" ]; then
    PY_VER=$($PYTHON --version 2>&1)
    echo "[信息] Python 版本: $PY_VER"

    echo "[1/3] 升级 pip..."
    $PYTHON -m pip install --upgrade pip --quiet

    echo "[2/3] 安装核心依赖 (AgentSimulation + 模型训练 + 备用推理)..."
    $PYTHON -m pip install -r "$REPO_ROOT/requirements-all.txt" || {
        echo "[警告] 部分 Python 依赖安装失败。"
        HAS_WARNING=1
    }

    echo "[3/3] 验证 PyTorch..."
    $PYTHON -c "import torch; print(f'       PyTorch {torch.__version__}, CUDA: {torch.cuda.is_available()}')" 2>/dev/null || {
        echo "[提示] 如需 GPU 训练，请前往 https://pytorch.org 安装 CUDA 版 PyTorch"
    }

    echo ""
    echo "[完成] Python 依赖安装结束。"
    echo ""
fi

# ============================================================
# Part 2: Node.js 依赖
# ============================================================
echo "─────────────────────────────────────────────"
echo " [Part 2/2] Node.js 依赖安装"
echo "─────────────────────────────────────────────"
echo ""

if ! command -v node &>/dev/null; then
    echo "[警告] 未检测到 Node.js，跳过 npm 依赖安装。"
    echo "       如需运行前端或 Prisma，请先安装 Node.js 22.16+。"
    echo "       下载地址: https://nodejs.org/"
    HAS_WARNING=1
else
    NODE_VER=$(node --version 2>&1)
    echo "[信息] Node.js 版本: $NODE_VER"

    # -------- NodejsFrontend --------
    echo ""
    echo "[1/2] 安装前端依赖 (NodejsFrontend)..."
    echo "      vue + vue-router + vite"
    if [ -f "$REPO_ROOT/NodejsFrontend/package.json" ]; then
        cd "$REPO_ROOT/NodejsFrontend"
        npm install || {
            echo "[警告] 前端依赖安装失败。"
            HAS_WARNING=1
        }
    else
        echo "[跳过] 未找到 package.json"
    fi

    # -------- Prisma --------
    echo ""
    echo "[2/2] 安装 Prisma 依赖 (prisma)..."
    echo "      prisma + @prisma/client + mysql2 + typescript"
    if [ -f "$REPO_ROOT/prisma/package.json" ]; then
        cd "$REPO_ROOT/prisma"
        npm install || {
            echo "[警告] Prisma 依赖安装失败。"
            HAS_WARNING=1
        }
    else
        echo "[跳过] 未找到 package.json"
    fi

    cd "$REPO_ROOT"
fi

# ============================================================
# 完成
# ============================================================
echo ""
echo "╔══════════════════════════════════════════════════════╗"
echo "║  安装完成！                                        ║"
echo "╚══════════════════════════════════════════════════════╝"
echo ""
echo "  已安装的模块:"
echo ""
echo "  [Python]"
echo "  - AgentSimulation:      PySide6 + requests"
echo "  - DeepCTR-PyTorch:      torch + deepctr-torch + sklearn + pandas + pymysql"
echo "  - PythonBackend:        beautifulsoup4 + selenium"
echo "  - RecommendationModule: torch + deepctr-torch (共用)"
echo ""
echo "  [Node.js]"
echo "  - NodejsFrontend:       vue + vue-router + vite"
echo "  - prisma:               prisma + @prisma/client + mysql2"
echo ""

if [ "$HAS_WARNING" = "1" ]; then
    echo "[警告] 部分依赖安装出现问题，请检查上方日志。"
fi
