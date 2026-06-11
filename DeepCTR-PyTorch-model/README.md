# DeepCTR-PyTorch 影视推荐模型（评分预测）

基于 [DeepCTR-PyTorch](https://github.com/shenweichen/DeepCTR-PyTorch) 的 DeepFM 回归模型，使用 MySQL 数据库中的用户行为数据训练，预测用户对电影的评分（1~5分），按预测评分排序实现个性化推荐。

## 数据来源

训练数据从 MySQL 数据库（`movie_demo`）的以下表中提取：

| 数据表 | 用途 | 提取内容 |
|--------|------|---------|
| `MovieComment` | 用户影视评论 | 评分(1-5)、评论内容 |
| `UserRateMovie` | 用户影视评分 | 评分(1-10)、评价理由 |
| `UserFavoriteMovie` | 用户收藏影视 | 收藏计数 |
| `UserFavoriteActor` | 用户偏好演员 | 偏好演员数 |
| `UserFavoriteAnimeCharacter` | 用户偏好角色 | 偏好角色数 |
| `CommentEmotionTag` | 评论情感标签 | 用户偏好标签特征（三级标签体系） |
| `Movie.movie_tags` | 电影自动标签 | DeepSeek 提取的 5 维标签（题材/主题/世界观/冲突/角色关系） |

## 特征工程

### Sparse 特征（Embedding, dim=4）
- `user_id`, `movie_id`, `genre`, `main_type`, `language`, `director`, `country_region`
- **`movie_tags`** — DeepSeek 自动标签体系，逗号分隔存储，LabelEncoder 编码
- **`user_top_emotion_tag`** — 用户最高频的偏好标签（如"角色厨""剧情党""感动"）
- **`user_sentiment`** — 用户主导情感倾向（positive/neutral/negative）

### Dense 特征（MinMaxScaler 归一化）
- 用户侧：`user_avg_rating`, `user_comment_count`, `user_fav_actor_count`, `user_fav_role_count`, `user_fav_movie_count`
- 电影侧：`movie_avg_rating`, `movie_comment_count`, `movie_fav_count`, `runtime`
- 情感：`user_emotion_tag_count`

### 标签（评分回归）
- 训练标签 = 用户真实评分 **1~5**（从 `UserRateMovie` + `MovieComment` 取实际 rating，去重取均值）
- 未评分冷启动样本 = label 固定 **3.0**（缺省评分），每用户随机采样未交互电影
- 模型：`task='regression'`, `loss='mse'`, 输出层**无 Sigmoid**

## 环境要求

```bash
pip install torch deepctr-torch pandas scikit-learn pymysql
```

## 使用方法

### 0. 生成电影标签（首次）

```bash
# 设置 DeepSeek API Key
# 在运行环境中设置 DEEPSEEK_API_KEY

cd ../PythonBackend
python generate_movie_tags.py              # 增量（跳过已有标签）
python generate_movie_tags.py --rerun all   # 全量清空重跑
python generate_movie_tags.py --rerun failed  # 只重跑失败的
```

### 1. 训练模型

```bash
# 先在运行环境中设置 DB_USER 和 DB_PASSWORD，或沿用 Spring 的账号和密码。
# 可通过 DB_HOST、DB_PORT 和 DB_NAME 指定数据库。
python export_and_train.py --epochs 20

# 指定数据库连接
python export_and_train.py \
    --db-host localhost \
    --db-port 3306 \
    --db-name movie_demo \
    --epochs 20
```

### 2. 测试模型

```bash
# 测试 PyTorch 模型
python test_model.py --model deepfm_model.pth --samples 20000 --topk 20
```

评估指标：**MAE, RMSE, Precision@K, HitRate@K**

样例输出展示 1~5 分各 10 条 + 未评分/冷启动 10 条。

### 3. 导出 TorchScript（供 Java DJL 加载）

```bash
python export_torchscript.py
```

输出：`deepfm_traced.pt` — TorchScript 模型，Java 端通过 DJL PyTorch 引擎直接加载推理。

### 4. 输出文件

| 文件 | 说明 |
|------|------|
| `deepfm_model.pth` | PyTorch 模型权重（`task='regression'`） |
| `deepfm_traced.pt` | TorchScript 模型（供 Java DJL 加载） |
| `feature_spec.pkl` | 特征编码器（LabelEncoder + MinMaxScaler），Python 测试复用 |
| `feature_spec.json` | 特征编码规格（JSON），Java RecommendationModule 复用 |

## 模型架构

```
DeepFM（回归模式，task='regression'）
  ├── Linear (一阶)
  ├── FM Layer (二阶交叉)
  ├── DNN [64, 32] (高阶交互)
  └── Linear Output (无 Sigmoid) → 预测评分 1~5

参数:
  - Embedding 维度: 4（统一）
  - DNN 隐藏层: [64, 32]
  - Dropout: 0.2
  - 优化器: Adam
  - 损失函数: MSE (Mean Squared Error)
  - 评估指标: MAE, RMSE
  - Batch Size: 64
  - Epochs: 20
```

## 推荐流程

```
MySQL 数据库
  │
  ├── 评分数据 (UserRateMovie + MovieComment, rating 1~5)
  ├── 电影标签 (Movie.movie_tags, DeepSeek 生成)
  └── 用户特征 + 情感标签
  │
  ▼
export_and_train.py → deepfm_model.pth + feature_spec.json
  │
  ▼
export_torchscript.py → deepfm_traced.pt (TorchScript)
  │
  ▼
RecommendationModule (Java + DJL PyTorch)
  │  FeatureBuilder (JSON spec → LabelEncoder)
  │  InferenceService (加载 .pt → 批量推理)
  │  RecommendationService (DB 特征提取 + Top-K 排序)
  │
  ▼
PortalModule → GET /api/movies/recommendations → 前端
```

## 标签体系（movie_tags）

由 `generate_movie_tags.py` 调用 DeepSeek API 自动生成，包含 5 个维度：

| 维度 | 标签（部分） |
|------|-------------|
| 题材 | 动作, 冒险, 奇幻, 科幻, 悬疑, 推理, 恐怖, 惊悚, 战争, 历史, 犯罪, 校园, 青春, 职场, 日常, 音乐, 体育, 浪漫, 喜剧, 治愈 |
| 主题 | 成长, 友情, 亲情, 爱情, 梦想, 奋斗, 责任, 牺牲, 救赎, 复仇, 生存, 命运, 自由, 信念, 正义, 人性, 孤独, 背叛, 宽恕, 阶级冲突 |
| 世界观 | 现代都市, 近未来, 未来科技, 赛博朋克, 蒸汽朋克, 异世界, 魔法世界, 修仙世界, 神话世界, 末日废土, 灾难世界, 星际文明, 古代王朝, 架空历史, 平行世界, 超自然社会, 地下世界, 虚拟世界 |
| 冲突 | 人与人, 人与社会, 人与命运, 人与自我, 人与自然, 人与怪物, 人与科技, 权力斗争, 国家战争, 家族斗争, 生存竞争, 理念冲突 |
| 角色关系 | 友情, 亲情, 爱情, 伙伴, 团队, 师徒, 宿敌, 兄弟姐妹, 青梅竹马, 家族, 主仆, 上下级 |
