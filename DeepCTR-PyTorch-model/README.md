# DeepCTR-PyTorch 影视推荐模型

基于 [DeepCTR-PyTorch](https://github.com/shenweichen/DeepCTR-PyTorch) 的 DeepFM 推荐模型，使用 MySQL 数据库中的用户行为数据训练，导出 ONNX 格式供 Java 后端加载推理。

## 数据来源

训练数据从 MySQL 数据库（`movie_demo`）的以下 6 类表中提取：

| 数据表 | 用途 | 提取内容 |
|--------|------|---------|
| `MovieComment` | 用户影视评论 | 评分(1-5)、评论内容 |
| `UserRateMovie` | 用户影视评分 | 评分(1-10)、评价理由 |
| `UserFavoriteMovie` | 用户收藏影视 | 正样本标签 |
| `UserFavoriteActor` | 用户偏好演员 | 演员偏好特征 |
| `UserFavoriteAnimeCharacter` | 用户偏好角色 | 角色偏好特征 |
| `MovieCommentLike` | 评论点赞 | 互动行为特征 |
| `CommentEmotionTag` | 评论情感标签 | 用户偏好标签特征（三级标签体系） |

## 特征工程

### Sparse 特征（Embedding）
- user_id, movie_id, genre, main_type, language, director, country_region
- **user_top_emotion_tag** — 用户最高频的偏好标签（如"角色厨""剧情党""感动"）
- **user_sentiment** — 用户主导情感倾向（positive/neutral/negative）

### Dense 特征（归一化）
- 用户侧：user_avg_rating, user_comment_count, user_fav_actor_count, user_fav_role_count, user_fav_movie_count, **user_emotion_tag_count**
- 电影侧：movie_avg_rating, movie_comment_count, movie_fav_count, runtime

### 三级偏好标签（CommentEmotionTag）
训练脚本自动从 `CommentEmotionTag` 表提取用户级特征：
- `user_emotion_tag_count`（Dense）：用户累计偏好标签数
- `user_top_emotion_tag`（Sparse）：该用户评论中最常被 DeepSeek 判定的标签
- `user_sentiment`（Sparse）：用户评论情感倾向（positive/neutral/negative）

### 标签
- 正样本 (label=1)：评分 >= 4 / 收藏 / 点赞
- 负样本 (label=0)：评分 <= 2 / 随机采样未交互电影
- 正负比例 1:3

## 环境要求

```bash
pip install torch deepctr-torch pandas scikit-learn pymysql onnx onnxruntime
```

## 使用方法

### 1. 训练模型并导出 ONNX

```bash
# 先在运行环境中设置 DB_USER 和 DB_PASSWORD，或沿用 Spring 的账号和密码。
# 可通过 DB_HOST、DB_PORT 和 DB_NAME 指定数据库。
python export_and_train.py --epochs 20

# 指定数据库连接
python export_and_train.py \
    --db-host localhost \
    --db-port 3306 \
    --db-name movie_demo \
    --epochs 20 \
    --output deepfm.onnx
```

### 2. 测试模型

```bash
# 测试 PyTorch 模型
python test_model.py --model deepfm_model.pth --samples 20000 --topk 20

# 测试 ONNX 模型
python test_model.py --model deepfm.onnx --onnx --samples 20000
```

评估指标：AUC、Accuracy、Precision、Recall、F1、Precision@K、Recall@K、HitRate@K

### 3. 输出文件

- `deepfm_model.pth` — PyTorch 模型权重
- （ONNX 导出暂不支持：DeepCTR-Torch 的 OrderedDict/动态 Embedding 结构对 ONNX 不友好，Java 端建议用 DJL 加载 .pth 或部署 Python 推理服务）

### 4. Java 后端加载

将 `deepfm.onnx` 放入 `JavaBackend/PortalModule/src/main/resources/models/` 目录，Java 端使用 ONNX Runtime 加载推理：

```java
OrtEnvironment env = OrtEnvironment.getEnvironment();
OrtSession session = env.createSession("models/deepfm.onnx");
OrtSession.Result result = session.run(inputs);
```

## 模型架构

```
DeepFM = FM (低阶特征交叉) + DNN (高阶特征交互) -> Sigmoid -> CTR Prediction

参数:
  - Embedding 总维度: ~50
  - DNN 隐藏层: [256, 128, 64]
  - Dropout: 0.2, BatchNorm
  - 优化器: Adam (lr=1e-3, weight_decay=1e-5)
  - 损失函数: Binary Cross Entropy
  - Batch Size: 512
  - EarlyStopping: patience=3
```

## 推荐流程

```
MySQL 数据库
  |
  v
export_and_train.py (数据导出 + 特征工程 + 训练)
  |
  v
deepfm.onnx
  |
  v
Java ONNX Runtime (在线推理)
  |
  v
GET /api/recommendations -> 前端首页展示
```
