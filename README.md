# 🎬 Movie Recommendation System

基于 DeepFM 深度学习模型的全文娱推荐平台，支持电影、电视剧、动画的个性化推荐。

## 目录

- [系统架构](#系统架构)
- [技术栈](#技术栈)
- [环境要求](#环境要求)
- [快速开始](#快速开始)
- [模块说明](#模块说明)
- [API 接口](#api-接口)
- [推荐系统](#推荐系统)
- [管理员后台](#管理员后台)
- [Agent 模拟系统](#agent-模拟系统)
- [项目结构](#项目结构)
- [常见问题](#常见问题)
- [开源许可证](#开源许可证)

## 系统架构

```
┌─────────────────────┐     ┌──────────────────────────────┐
│   Vue 3 前端 (5173)  │────▶│  PortalModule (8081)          │
│   用户浏览/评论/收藏   │     │  用户API · 认证 · 内容管理      │
└─────────────────────┘     └──────────┬───────────────────┘
                                       │ 推荐请求
                                       ▼
┌─────────────────────┐     ┌──────────────────────────────┐
│   管理后台 (8080)     │     │  RecommendationModule (8082)   │
│   Thymeleaf + Layui  │     │  DeepFM 推理引擎 · DJL PyTorch │
└─────────────────────┘     └──────────┬───────────────────┘
                                       │ 模型训练(离线)
                                       ▼
┌─────────────────────┐     ┌──────────────────────────────┐
│  AgentSimulation    │     │  DeepCTR-PyTorch-model        │
│  虚拟用户模拟器       │────▶│  DeepFM 训练 + TorchScript导出  │
│  PySide6 桌面应用    │     │  feature_spec.json            │
└─────────────────────┘     └──────────────────────────────┘
         │                            │
         └──────────┬─────────────────┘
                    ▼
         ┌─────────────────┐
         │   MySQL 数据库    │
         │   Prisma 管理     │
         └─────────────────┘
```

## 技术栈

| 层次 | 技术 | 说明 |
|------|------|------|
| 前端 | Vue 3 (Composition API) + Vite 8 + Vue Router 4 | 单页应用，17 个路由页面 |
| 用户后端 | Spring Boot 3 + MyBatis + JWT | 8081 端口，REST API |
| 管理后端 | Spring Boot 3 + Thymeleaf + Layui | 8080 端口，SSR 页面 + REST API |
| 推荐引擎 | Spring Boot 3 + DJL PyTorch | 8082 端口，TorchScript 模型推理 |
| 推荐模型 | Python 3 + DeepCTR-PyTorch (DeepFM) | 离线训练，导出 TorchScript |
| 数据库 | MySQL 8 + Prisma ORM | Prisma 仅管理 Schema，运行时用 MyBatis |
| AI 辅助 | DeepSeek V4 Flash API | 评论情感分类 + 电影标签生成 |
| 模拟器 | Python 3 + PySide6 | 桌面 GUI，虚拟用户生成训练数据 |

## 环境要求

### 后端 (Java)

- **JDK 21+**
- **Maven 3.8+**
- **MySQL 8.0+**（需提前创建数据库 `movie_demo`）

### 前端 (Node.js)

- **Node.js 22.16+**
- **npm 10+**

### 推荐模型 (Python)

- **Python 3.10+**（推荐 3.11）
- **PyTorch 2.4+**（如需 GPU 训练，安装 CUDA 版本）
- 其余依赖见 [`requirements-all.txt`](requirements-all.txt)

### Agent 模拟器 (Python)

- **Python 3.10+**
- **PySide6 6.6+**

## 快速开始

### 1. 克隆项目

```bash
git clone https://github.com/Mryan2005/Movie-Recommendation-System-public.git
cd Movie-Recommendation-System-public
```

### 2. 安装 Python 依赖

**Windows:**
```bash
install_python_deps.bat
```

**Linux/Mac:**
```bash
pip install -r requirements-all.txt
```

### 3. 初始化数据库

公开版本不包含数据库凭据、API 密钥、模拟器数据库或本地虚拟环境。请在启动服务的终端或 IDE 中设置以下环境变量，避免将真实值提交到 Git。

| 变量 | 用途 |
| --- | --- |
| `SPRING_DATASOURCE_USERNAME`、`SPRING_DATASOURCE_PASSWORD` | 三个 Java 模块使用的 MySQL 账号和密码 |
| `SPRING_DATASOURCE_URL` | 可选的 JDBC 地址，默认连接本机 3306 端口的 `movie_demo` |
| `ADMIN_JWT_SECRET` | 管理后台的签名密钥 |
| `AUTH_JWT_SECRET`、`AGENT_JWT_SECRET` | 用户与模拟器的签名密钥，留空时服务会生成临时密钥，重启后旧令牌失效 |
| `RECOMMENDATION_MODEL_DIR` | 可选，指向包含匹配的模型和特征规格的私有导出目录，留空时使用内置模型 |
| `DEEPSEEK_API_KEY` | 使用 DeepSeek 功能时设置 |
| `DB_HOST`、`DB_PORT`、`DB_NAME`、`DB_USER`、`DB_PASSWORD` | Python 训练、测试和标签脚本使用的 MySQL 连接参数，账号与密码可沿用上面的 Spring 变量 |

为每个 JWT 变量分别生成一个随机密钥，可在本地分别运行 `openssl rand -hex 32`。随附模型的用户编号已匿名化，部署时请用自己的数据重新训练并一同更新模型和特征文件。

迁移脚本对部分表名使用了不同的大小写。本次验证使用初始化时设置了 `lower_case_table_names=1` 的 MySQL 8.4 实例。Linux 上的默认设置可能导致外键引用找不到表。

使用 Prisma 时，将 `prisma/.env.example` 复制为 `prisma/.env`，填写本地数据库与独立影子数据库的连接串，然后运行以下命令。
```bash
cd prisma
npm install
npx prisma migrate deploy
```

### 4. 启动后端服务

按顺序启动以下三个模块（推荐在 IDE 中分别打开运行）：

```bash
# 模块 1: 管理后台 (8080)
cd JavaBackend/adminModule
mvn spring-boot:run

# 模块 2: 推荐引擎 (8082)
cd JavaBackend/RecommendationModule
mvn spring-boot:run

# 模块 3: 用户 API (8081)
cd JavaBackend/PortalModule
mvn spring-boot:run
```

> 推荐服务默认读取内置的 `deepfm_traced.pt` 和 `feature_spec.json`。部署重训模型时，可通过 `RECOMMENDATION_MODEL_DIR` 指定外部目录。

### 5. 启动前端

```bash
cd NodejsFrontend
npm install
npm run dev
```

前端开发服务器运行在 `http://localhost:5173`。

### 6. 训练推荐模型（可选，离线操作）

先在运行环境中配置数据库变量。以下命令将训练与部署文件分别写入不同目录。

```bash
cd DeepCTR-PyTorch-model
python -m pip install -r requirements.txt
python export_and_train.py --epochs 20 --output-dir runs/v1
python test_model.py --model runs/v1/deepfm_model.pth --topk 20
python export_torchscript.py --model runs/v1/deepfm_model.pth --output-dir runs/v1/serving
```

将推荐服务的 `RECOMMENDATION_MODEL_DIR` 设置为 `runs/v1/serving` 的绝对路径并重启。规格文件包含训练词表，真实数据训练的产物应保留在私有目录。详见[训练、评估与部署](DeepCTR-PyTorch-model/README.md)。

## 模块说明

### PortalModule (8081)

用户面 REST API，提供以下功能：
| 功能 | 路径 |
|------|------|
| 用户注册/登录 | `/api/auth/*` |
| 电影浏览/搜索/详情 | `/api/movies/*` |
| 演员浏览/详情 | `/api/actors/*` |
| 角色浏览/详情/评论 | `/api/anime-characters/*` |
| 个人资料/偏好管理 | `/api/users/me/*` |
| 片单管理 | `/api/users/me/movie-list*` |
| 个性化推荐 | `/api/movies/recommendations` |
| 内容纠错反馈 | `/api/feedback` |

### RecommendationModule (8082)

推荐引擎，独立部署：
| 接口 | 说明 |
|------|------|
| `GET /api/recommendations?userId=1&topK=20&type=电影` | 个性化推荐 |
| `GET /api/health` | 模型健康检查 |

### adminModule (8080)

管理员后台，Thymeleaf SSR 渲染：
- 访问 `http://localhost:8080/admin/login`
- 默认角色：Super Admin / Content Admin / User Admin / Community Admin
- 功能：电影/演员/角色 CRUD、用户管理、评论审核、数据导入、仪表盘

### NodejsFrontend (5173)

Vue 3 单页应用，主要页面：
| 路由 | 页面 | 说明 |
|------|------|------|
| `/` | 首页 | 搜索 + 最新电影 + 三栏推荐 |
| `/search` | 搜索 | 电影/演员/角色/用户全局搜索 |
| `/login` | 登录 | 用户名/邮箱 + 密码 |
| `/register` | 注册 | 三步注册：账号 → 题材 → 偏好 |
| `/profile` | 个人中心 | 资料编辑 + 全部偏好管理 |
| `/movie/:id` | 电影详情 | 元数据 + 演员 + 评论 + 收藏 |
| `/users/:id` | 用户主页 | 公开资料 + 收藏 + 片单 |
| `/movie-list` | 我的片单 | 片单 CRUD |
| `/settings` | 设置 | 隐私 + 推荐开关 + 修改密码 |
| `/my-reviews` | 我的评论 | 评论历史管理 |

### DeepCTR-PyTorch-model

离线模型训练流水线：
```
export_and_train.py    → 从 MySQL 提取特征 → 训练 DeepFM → 导出 .pth + feature_spec.json
export_torchscript.py  → .pth 转 TorchScript → deepfm_traced.pt
test_model.py          → 评估 MAE、RMSE、Precision、HitRate、Recall 和 NDCG
```

### AgentSimulation

虚拟用户模拟器，用于生成训练数据：
- PySide6 桌面 GUI 程序
- 4 种内置人设（普通用户 / 电影爱好者 / 动画迷 / 休闲观众）
- 支持自定义人设
- 调用 DeepSeek API 生成 20-80 字中文影评
- 自动注册、登录、评论、收藏
- 每 5 秒一个模拟周期

## API 接口

所有 API 使用统一响应格式：
```json
{
  "success": true,
  "code": 200,
  "message": "ok",
  "data": { }
}
```

详细接口文档见：[docs/api.md](docs/api.md)

认证方式：JWT Bearer Token
```
Authorization: Bearer <token>
```

## 推荐系统

### 算法

使用 **DeepFM**（Deep Factorization Machine）回归模型：

| 参数 | 值 |
|------|-----|
| 模型架构 | DeepFM (FM + DNN) |
| Embedding 维度 | 4 |
| DNN 隐层 | [64, 32] |
| Dropout | 0.2 |
| 损失函数 | MSE |
| 优化器 | Adam |

### 特征（24 个）

**稀疏特征 (12)**：user_id, movie_id, genre, main_type, language, director, country_region, movie_tags, user_top_emotion_tag, user_sentiment, user_favorite_genres, user_disliked_genres

**稠密特征 (12)**：user_avg_rating, user_comment_count, user_fav_actor_count, user_fav_role_count, user_fav_movie_count, movie_avg_rating, movie_comment_count, movie_fav_count, runtime, user_emotion_tag_count, genre_match_score, genre_dislike_match_score

### 冷启动降级

| 场景 | 策略 |
|------|------|
| 用户未登录 | 随机推荐（按类型过滤） |
| 用户关闭推荐 | 按请求类型随机推荐 |
| 系统没有可用评分或评论 | 按请求类型随机推荐 |
| 正常模式 | DeepFM 模型推理 |
| 新用户（数据少） | 依赖 genre_match_score 信号 |

### 模型更新流程

```
用户产生评分/评论数据
       │
       ▼
  AgentSimulation 补充数据
       │
       ▼
  export_and_train.py 重新训练
       │
       ▼
  export_torchscript.py 导出 .pt
       │
       ▼
  指定 RECOMMENDATION_MODEL_DIR
       │
       ▼
  重启 RecommendationModule 生效
```

## 管理员后台

访问 `http://localhost:8080/admin` 进入管理后台。

### 角色权限

| 操作 | Super Admin | Content Admin | User Admin | Community Admin |
|------|:-----------:|:-------------:|:----------:|:---------------:|
| 电影/演员/角色 CRUD | ✅ | ✅ | ❌ | ❌ |
| CSV 批量导入 | ✅ | ✅ | ❌ | ❌ |
| 用户管理 | ✅ | ❌ | ✅ | ❌ |
| 评论/评分审核 | ✅ | ❌ | ❌ | ✅ |
| 管理员账户管理 | ✅ | ❌ | ❌ | ❌ |
| 仪表盘统计 | ✅ | ✅ | ✅ | ✅ |
| 纠错反馈处理 | ✅ | ✅ | ❌ | ❌ |

## Agent 模拟系统

用于自动生成训练数据，加速冷启动。

```bash
cd AgentSimulation
pip install PySide6 requests
python main.py
```

**操作流程**：
1. 添加 Agent（从 4 种人设选择或自定义）
2. 点击"开始模拟"
3. Agent 自动注册 → 登录 → 获取电影 → 生成影评 → 提交 → 收藏
4. 日志实时显示在左侧面板

**人设模板**：

| 模板 | 年龄段 | 职业偏好 | 题材偏好 |
|------|--------|---------|---------|
| 普通用户 | 18-60 | 各行业 | 全类型 |
| 电影爱好者 | 20-35 | 技术/创意 | 科幻/悬疑/动作 |
| 动画迷 | 16-30 | 学生/创作者 | 动画/奇幻 |
| 休闲观众 | 25-55 | 稳定职业 | 剧情/纪录片/喜剧 |

## 项目结构

```
Movie-Recommendation-System/
├── README.md                          # 本文件
├── requirements-all.txt               # 全部 Python 依赖
│
├── JavaBackend/
│   ├── PortalModule/                  # 用户面 API (8081)
│   │   └── src/main/java/.../
│   │       ├── controller/            # REST 控制器
│   │       ├── service/               # 业务逻辑
│   │       ├── mapper/                # MyBatis 数据访问
│   │       ├── model/                 # 数据模型
│   │       └── security/              # JWT 认证
│   ├── adminModule/                   # 管理后台 (8080)
│   ├── RecommendationModule/          # 推荐引擎 (8082)
│   │   └── src/main/resources/python/ # 模型文件 + Python 备用推理
│   └── SpiderModule/                  # (已废弃)
│
├── NodejsFrontend/                    # Vue 3 前端
│   └── src/
│       ├── components/                # 通用弹窗、纠错表单和个人中心组件
│       ├── composables/               # 跨页面的交互和状态逻辑
│       ├── router/                    # 路由配置
│       ├── services/                  # API 调用
│       ├── stores/                    # 状态管理
│       ├── utils/                     # 工具函数
│       └── views/                     # 17 个页面组件
│
├── DeepCTR-PyTorch-model/             # 模型训练
│   ├── export_and_train.py            # 数据导出 + 训练
│   ├── export_torchscript.py          # TorchScript 导出
│   ├── test_model.py                  # 模型评估
│   ├── train.py                       # 通用训练脚本
│   ├── recommender/                   # 样本划分、特征、训练、评估与模型导出
│   └── tests/                         # 合成数据与模型回归测试
│
├── AgentSimulation/                   # 虚拟用户模拟器
│   ├── main.py                        # GUI 入口和主窗口
│   ├── dialogs.py                     # 自定义用户与人设管理
│   ├── simulation.py                  # 影片抽样和模拟任务调度
│   ├── agent_manager.py               # Agent 生命周期
│   ├── api_client.py                  # HTTP 客户端
│   ├── deepseek_client.py             # DeepSeek 影评生成
│   ├── db.py                          # SQLite 本地存储
│   └── models.py                      # 数据类定义
│
├── prisma/prisma/                     # 数据库 Schema
│   ├── schema.prisma                  # 完整数据模型
│   └── migrations/                    # 迁移文件
│
└── docs/                              # 文档
    ├── api.md                         # API 接口文档
    ├── 系统文档.md                     # 系统设计文档
    └── 系统测试.md                     # 测试文档
```

## 回归测试

[系统测试文档](docs/系统测试.md#本地回归测试) 提供前端、Java 和模拟器测试命令，以及使用独立测试库运行集成测试的说明。

## 常见问题

### Q: 启动 PortalModule 报数据库连接错误？
确认 MySQL 服务已启动，并检查启动环境中的 `SPRING_DATASOURCE_*` 变量是否正确。

### Q: RecommendationModule 启动报 "deepfm_traced.pt not found"？
检查 `RECOMMENDATION_MODEL_DIR` 中是否同时存在导出的 `deepfm_traced.pt` 和 `feature_spec.json`，且来自同一次导出。若使用内置模型，请取消外部目录配置并检查构建资源。

### Q: 推荐结果总是相同的？
推荐模块在预测分最高的 3K 部候选中随机抽取 K 部。不同请求可能抽到相同影片，候选较少时尤其常见。

### Q: 如何切换推荐模型的类型过滤？
调用推荐 API 时传入 `type` 参数：`电影` / `电视剧` / `动画`。首页三栏推荐分别使用这三种类型。

### Q: 如何关闭个性化推荐？
登录后在「设置」页面关闭"推荐数据使用"开关，或在 `User` 表中将 `use_for_recommendation` 设置为 0。

### Q: 忘记管理员密码怎么办？
管理员密码使用 SHA-256 哈希存储，需要通过数据库直接重置：
```sql
-- 生成 SHA-256 哈希（以 'admin123' 为例）
-- 然后更新 admin 表
UPDATE admin SET password = '<sha256_hash>' WHERE username = 'admin';
```

### Q: AgentSimulation 模拟器需要 DeepSeek API Key 吗？
模拟器在自己的进程中读取 `DEEPSEEK_API_KEY`。未设置时会使用本地模板生成评论。若要在 PortalModule 中启用 DeepSeek，也需在该服务的启动环境中设置此变量。

## 开源许可证

本项目的原创代码采用 [GNU 通用公共许可证第 3 版](LICENSE)（`GPL-3.0-only`）。

你可以使用和修改这些代码，也可以将其用于商业项目。分发修改版时，须保留版权和许可声明，注明修改内容及日期，并将修改后的作品整体按 GPLv3 授权。分发二进制版本时，须按许可证第 6 条规定的方式向接收者提供对应源码。

第三方代码、字体、图片和数据集仍受各自的许可或使用条款约束。使用或再分发这些内容前，请核实相应授权。

---

**维护者**: Mryan2005  
**技术栈**: Java 21 / Spring Boot 3 / Vue 3 / Python 3.11 / PyTorch / MySQL
