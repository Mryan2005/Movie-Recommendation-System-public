# DeepCTR-PyTorch 模型训练说明

本目录用于训练 RecommendationModule 依赖的 DeepCTR-PyTorch 模型。

## 环境要求

- Python 3.9+
- PyTorch（CPU/GPU 均可）
- deepctr-torch
- pandas、scikit-learn

安装示例：

```bash
pip install torch deepctr-torch pandas scikit-learn
```

## 推荐目录结构

```
DeepCTR-PyTorch-model/
  README.md
  train.py
  data/
    train.csv
    valid.csv (可选)
  output/
    model.pth
    feature_spec.json
```

## 数据格式

使用 CSV 文件，第一行表头，至少包含以下字段：

- `user_id`：用户 ID（类别特征）
- `movie_id`：电影 ID（类别特征）
- `rating`：标签（显式评分可直接使用；隐式反馈请转换为 0/1）

可选字段示例：`age`、`gender`、`genres`、`year`、`timestamp` 等。

## 训练步骤（示例流程）

1. 准备数据：将自定义数据整理为上述格式并保存到 `data/train.csv`。
2. 使用本目录自带的 `train.py` 训练模型（默认 DeepFM）：

```bash
python train.py \
  --train_csv data/train.csv \
  --valid_csv data/valid.csv \
  --output_dir output \
  --sparse_features user_id,movie_id \
  --dense_features "" \
  --label rating
```

3. 输出结果：
   - 模型权重：`output/model.pth`
   - 特征配置：`output/feature_spec.json`

## 使用自定义数据

- 将你的字段映射为必需字段，保证 `user_id` 与 `movie_id` 唯一且稳定
- 新增特征时，务必同步更新训练脚本中的特征列表
- 若标签列不是 `rating`，在训练脚本中指定真实列名或重命名
- 保持训练与推理阶段的特征处理一致（编码方式、缺失值处理等）
 - RecommendationModule 只支持使用 DeepCTR-PyTorch 训练得到的模型权重
