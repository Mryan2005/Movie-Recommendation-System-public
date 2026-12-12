# DeepFM 电影评分模型

MySQL 和 CSV 两种入口共用特征处理、DeepFM 构造、训练、评估和导出代码。Java 推荐服务通过 DJL 加载 TorchScript，Python 备用推理也读取同一份特征规格。请在完整仓库内运行脚本，模型工厂位于 [RecommendationModule 的 Python 资源目录](../JavaBackend/RecommendationModule/src/main/resources/python/recommendationModule)。

## 快速开始

需要 Python 3.10 以上版本。建议在虚拟环境中运行以下命令。CPU 可以完成整个流程。使用 GPU 时应先根据设备选择对应的 PyTorch 安装包。

```bash
cd DeepCTR-PyTorch-model
python -m pip install -r requirements.txt
python -m pip install pytest
python -m pytest -q
```

### 从 MySQL 训练

按 [项目说明](../README.md) 完成 MySQL 8 迁移，在运行环境中设置 `DB_USER`、`DB_PASSWORD`，或沿用 `SPRING_DATASOURCE_USERNAME`、`SPRING_DATASOURCE_PASSWORD`。默认连接 `localhost:3306/movie_demo`，可用 `DB_HOST`、`DB_PORT`、`DB_NAME` 覆盖。训练和评估均使用只读事务。

```bash
python export_and_train.py --output-dir runs/v1 --epochs 20 --seed 42 --patience 4
python test_model.py --model runs/v1/deepfm_model.pth --topk 20
python export_torchscript.py --model runs/v1/deepfm_model.pth --output-dir runs/v1/serving
python test_model.py --model runs/v1/serving/deepfm_traced.pt --topk 20
```

默认使用 DeepFM 回归、4 维嵌入、64 和 32 单元的隐藏层、0.2 dropout、Adam、学习率 0.001、批次大小 64。损失为平方误差和 L2 正则。回归输出未截断，可能超出原始评分区间。

| 参数 | 默认值 | 作用 |
|---|---|---|
| `--validation-fraction` | 0.2 | 先按用户与影片组合划分真实评分，设为 0 时全部用于训练 |
| `--unrated-per-user` | 10 | 每人最多抽取的未交互影片数，设为 0 则只用真实评分 |
| `--seed` | 42 | 控制分割、抽样、初始化和批次打乱 |
| `--epochs` | 20 | 最大训练轮数 |
| `--patience` | 0 | 验证 RMSE 连续未改善多少轮后停止，0 表示不提前停止 |
| `--batch-size`、`--learning-rate` | 64、0.001 | 批次大小和 Adam 学习率 |
| `--cpu` | 关闭 | 强制在 CPU 上运行 |
| `--output-dir` | 当前目录 | 建议每次训练指定新目录 |

有验证集时保留验证 RMSE 最低的权重。只有一条真实记录时保留它用于训练。没有验证集时保留末轮权重，不能报告独立的验证指标。没有任何可用评分时，训练会停止，不会用中性样本训练出替代模型。

### 从 CSV 训练

训练文件和验证文件应有相同的特征和标签列。请预先分开两份数据，避免同一用户对同一电影的评分跨集合重复。CSV 入口保留原下划线参数，也支持连字符。默认不缩放数值，传入 `--scale-dense` 启用训练集范围缩放。

```bash
python train.py --train_csv data/train.csv --valid_csv data/valid.csv \
  --sparse_features user_id,movie_id --dense_features runtime --label rating \
  --scale-dense --epochs 10 --output_dir runs/csv
python test_model.py --model runs/csv/model.pth --valid-csv data/valid.csv
python export_torchscript.py --model runs/csv/model.pth
```

CSV 默认使用 8 维嵌入、256 和 128 单元的隐藏层及批次大小 256。自定义列必须由调用方在推理时提供。电影线上服务使用下文的 24 列，部署其他规格前须确认输入字段一致。

## 样本和验证

1. 过滤已注销、关闭个性化的用户。合并 `UserRateMovie` 和 `movie_comment` 中可见的评分，同一用户和影片取均值并保留一位小数。
2. 按稳定顺序和种子划分真实样本。中性样本只进入训练集，固定为 3.0，排除已评分、已评论和已收藏的影片。被屏蔽的记录也会占用已交互位置。
3. 仅用训练分区的可见评论统计评分和情绪。计算每个训练样本时还会扣掉当前用户对该片的全部评论及情绪，避免把目标评分带回特征。画像和收藏取自读取时的快照。随机留出验证不能模拟未来时间段的分布。
4. 只在训练集上拟合词表和归一化参数。评估按训练记录重建验证集，核对数据指纹后再按 `--samples` 上限取样。数据变化时默认拒绝比较。显式使用 `--external` 可评估不同快照，此时不能保证数据与训练集独立。

`test_model.py` 输出 MAE、RMSE。存在原始 `user_id` 时，还会以评分至少 4 分为相关，按用户计算 Precision@K、HitRate@K、Recall@K 和二值 NDCG@K。Precision 的分母固定为 K。没有相关影片的用户在后两项中计零。指标只针对验证候选，线上还有随机采样步骤。选择权重已使用过验证集，正式效果报告建议另用从未参与训练和选模的测试集。

## 特征约定

- 12 个类别特征包括用户和电影编号、题材、主类型、语言、导演、地区、影片标签、用户高频情绪标签、情感倾向以及喜欢和不喜欢的题材。
- 12 个数值特征包括用户和影片各自的平均评分与评论数、用户收藏的演员数、角色数、电影数、影片被收藏数、时长、用户情绪标签数及正负题材重合数。
- 题材按 `/`、`,`、`、`、`，` 分隔并去重，喜欢的交集计正值，厌恶的交集计负值。词表索引 0 留给空白、未知和未见类别。
- 规格版本 2 记录 `feature_order`、`defaults`、词表、模型结构和每个数值列的 `min` 与 `scale`。缩放公式为 `(x - min) / scale`，其中 `scale = max - min`，常数列取 1。验证和线上数据不强制裁剪到训练范围。

## 导出和部署

| 文件 | 用途 |
|---|---|
| `deepfm_model.pth` 或 `model.pth` | 训练保存的权重，供本地评估和导出 |
| `training_history.json` | 每轮损失和可用的验证指标 |
| `feature_spec.json` | 编码参数、训练配置和模型校验摘要 |
| `deepfm_traced.pt` | 导出后经单条与批量对照验证的 TorchScript 模型 |

把 Java 服务的 `RECOMMENDATION_MODEL_DIR` 指向导出目录的**绝对路径**，重启 RecommendationModule，访问 `GET /api/health`。该目录必须同时包含导出的 JSON 与 PT 文件。服务会核对 SHA-256，缺失或不匹配时拒绝加载。回滚时切换到上一个已验证目录并重启。

未设置时沿用仓库内置模型。旧 JSON 没有保存数值缩放范围，兼容模式保留旧行为。若还持有当时自己生成的可信 `feature_spec.pkl` 和匹配的权重，可在导出时显式指定 `--spec feature_spec.pkl` 恢复旧缩放参数。不要加载不可信的 pickle 或模型文件。

**请将真实训练产物保留在私有目录。** 词表可能含用户编号、偏好和片库信息。无需把本地模型或数据库提交到公开仓库。

## 模块分工

| 位置 | 职责 |
|---|---|
| `recommender/queries.py`、`data.py` | 读取数据、去重、采样、划分、统计特征 |
| `recommender/features.py` | 批量拟合词表、范围与向量化编码 |
| `recommender/pipeline.py`、`metrics.py` | 训练、选模、验证指纹和指标 |
| `recommender/artifacts.py`、`runtime.py` | 权重保存、模型构造与导出验证 |
| `recommender/cli.py` | 共享命令参数、只读连接与运行配置 |
| `tests/` | 内存数据、训练、导出和推理回归测试 |
