"""
导出 DeepFM 模型为 TorchScript（.pt），供 Java DJL 加载推理.
输入格式: flat float32 tensor [batch, total_features]
输出: predicted rating (float)

运行: python export_torchscript.py
"""

import json
import pickle
import numpy as np
import torch
from deepctr_torch.models import DeepFM
from deepctr_torch.inputs import SparseFeat, DenseFeat
import sys
import io

# 强制标准输出和错误输出使用 UTF-8 编码
sys.stdout = io.TextIOWrapper(sys.stdout.buffer, encoding='utf-8')
sys.stderr = io.TextIOWrapper(sys.stderr.buffer, encoding='utf-8')

def load_pickle_spec(path="feature_spec.pkl"):
    with open(path, "rb") as f:
        return pickle.load(f)


def build_feature_columns(sparse_cols, dense_cols, mappings, embed_dim=4):
    linear_columns, dnn_columns = [], []
    for col in sparse_cols:
        # 修改：直接从 mappings 取出准确的 vocab_size
        vocab_size = mappings[col]["vocab_size"]
        feat = SparseFeat(col, vocabulary_size=vocab_size, embedding_dim=embed_dim)
        linear_columns.append(feat)
        dnn_columns.append(feat)
    for col in dense_cols:
        feat = DenseFeat(col, 1)
        linear_columns.append(feat)
        dnn_columns.append(feat)
    return linear_columns, dnn_columns


def main():
    # 1. 加载 spec
    spec = load_pickle_spec("feature_spec.pkl")
    sparse_cols = spec["sparse_cols"]
    dense_cols = spec["dense_cols"]
    mappings = spec["mappings"]  # 修改：加载 mappings
    scaler = spec["scaler"]

    embed_dim = 4
    linear_feature_columns, dnn_feature_columns = build_feature_columns(
        sparse_cols, dense_cols, mappings, embed_dim  # 修改：传入 mappings
    )

    # 2. 重建模型
    model = DeepFM(
        linear_feature_columns=linear_feature_columns,
        dnn_feature_columns=dnn_feature_columns,
        dnn_hidden_units=[64, 32],
        dnn_dropout=0.2,
        l2_reg_linear=1e-5,
        l2_reg_embedding=1e-5,
        task="regression",
        device="cpu",
    )
    model.load_state_dict(torch.load("deepfm_model.pth", map_location="cpu"))
    model.eval()

    # 3. TorchScript trace
    # DeepFM.forward 接受 flat tensor: [batch, total_feature_dim]
    # sparse 列必须是有效 int（0~vocab_size-1），dense 列是 float32
    total_dim = len(sparse_cols) + len(dense_cols)
    example_input = torch.zeros(1, total_dim, dtype=torch.float32)
    for i, col in enumerate(sparse_cols):
        # 修改：从 mappings 中获取 vocab_size
        vocab_size = mappings[col]["vocab_size"]
        example_input[0, i] = float(min(1, vocab_size - 1))  # 安全索引
    # dense 列填 0~1 之间的值
    for i, col in enumerate(dense_cols):
        example_input[0, len(sparse_cols) + i] = 0.5

    traced = torch.jit.trace(model, example_input)
    traced.save("deepfm_traced.pt")
    print(f"TorchScript 模型已导出: deepfm_traced.pt")
    print(f"  输入维度: [batch, {total_dim}] float32")
    print(f"  特征顺序: {sparse_cols + dense_cols}")

    # 4. 验证：对比 trace 前后的输出
    with torch.no_grad():
        out_orig = model(example_input).numpy()
        out_trace = traced(example_input).numpy()
    print(f"  原始输出: {out_orig[0][0]:.4f}")
    print(f"  Trace输出: {out_trace[0][0]:.4f}")
    assert np.allclose(out_orig, out_trace, atol=1e-5), "Trace 验证失败!"
    print("  [OK] Trace 验证通过")


if __name__ == "__main__":
    main()
