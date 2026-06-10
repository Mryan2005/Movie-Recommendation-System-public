"""
影视推荐系统 — 模型测试脚本
=============================
功能：
1. 加载训练好的 PyTorch 模型（.pth）或 ONNX 模型（.onnx）
2. 从 MySQL 导出测试数据集
3. 评估指标：AUC、Accuracy、Precision、Recall、F1
4. 输出 Top-K 推荐准确率（Precision@K、Recall@K）

使用方法：
  python test_model.py --model deepfm_model.pth          # 测试 PyTorch 模型
  python test_model.py --model deepfm.onnx --onnx        # 测试 ONNX 模型
"""

import argparse
import os
import pickle
import numpy as np
import pandas as pd
import torch
from sklearn.metrics import accuracy_score, precision_score, recall_score, f1_score
from deepctr_torch.models import DeepFM
from deepctr_torch.inputs import SparseFeat, DenseFeat
import pymysql

DB_CONFIG = {
    'host': os.getenv('DB_HOST', 'localhost'),
    'port': int(os.getenv('DB_PORT', '3306')),
    'user': os.getenv('DB_USER', os.getenv('SPRING_DATASOURCE_USERNAME', '')),
    'password': os.getenv('DB_PASSWORD', os.getenv('SPRING_DATASOURCE_PASSWORD', '')),
    'database': os.getenv('DB_NAME', 'movie_demo'),
    'charset': 'utf8mb4',
}


def get_connection():
    return pymysql.connect(**DB_CONFIG)


# ============================================================
# 数据导出（与训练脚本保持一致）
# ============================================================

def export_test_data(conn, limit=20000) -> pd.DataFrame:
    """导出测试样本：喜欢(2) + 一般(1) + 讨厌(0)"""
    like_sql = """
    SELECT user_id, movie_id, 2 AS label FROM (
        SELECT mc.user_id, mc.movie_id FROM movie_comment mc
        WHERE mc.rating >= 4 AND mc.is_blocked = FALSE
          AND (mc.user_id, mc.movie_id) IN (
            SELECT user_id, movie_id FROM UserFavoriteMovie
          )
        UNION
        SELECT ufm.user_id, ufm.movie_id FROM UserFavoriteMovie ufm
        WHERE (ufm.user_id, ufm.movie_id) NOT IN (
          SELECT user_id, movie_id FROM movie_comment
        )
        UNION
        SELECT mc.user_id, mc.movie_id FROM movie_comment mc
        WHERE mc.rating >= 4 AND mc.is_blocked = FALSE
          AND (mc.user_id, mc.movie_id) NOT IN (
            SELECT user_id, movie_id FROM UserFavoriteMovie
          )
    ) t LIMIT 10000
    """
    neutral_sql = """
    SELECT user_id, movie_id, 1 AS label FROM (
        SELECT u.id AS user_id, m.id AS movie_id FROM User u
        CROSS JOIN (SELECT id FROM Movie ORDER BY RAND() LIMIT 200) m
        WHERE (u.id, m.id) NOT IN (SELECT user_id, movie_id FROM movie_comment)
          AND (u.id, m.id) NOT IN (SELECT user_id, movie_id FROM UserFavoriteMovie)
        UNION
        SELECT mc.user_id, mc.movie_id FROM movie_comment mc
        WHERE mc.is_blocked = FALSE
          AND (mc.user_id, mc.movie_id) NOT IN (
            SELECT user_id, movie_id FROM UserFavoriteMovie
          )
    ) t LIMIT 10000
    """
    dislike_sql = """
    SELECT user_id, movie_id, 0 AS label
    FROM UserRateMovie
    WHERE rating <= 3 AND isBlocked = FALSE
    LIMIT 10000
    """
    like = pd.read_sql(like_sql, conn)
    neutral = pd.read_sql(neutral_sql, conn)
    dislike = pd.read_sql(dislike_sql, conn)
    # 排除重叠
    like_pairs = set(zip(like['user_id'], like['movie_id']))
    neutral = neutral[~neutral.apply(lambda r: (r['user_id'], r['movie_id']) in like_pairs, axis=1)]
    neutral_pairs = set(zip(neutral['user_id'], neutral['movie_id']))
    dislike = dislike[~dislike.apply(lambda r: (r['user_id'], r['movie_id']) in (like_pairs | neutral_pairs), axis=1)]
    samples = pd.concat([like, neutral, dislike], ignore_index=True)
    samples = samples.sample(n=min(limit, len(samples)), random_state=42)

    # 用户特征
    user_feat = pd.read_sql("""
        SELECT u.id AS user_id,
               COALESCE(AVG(mc.rating), 3.0) AS user_avg_rating,
               COUNT(DISTINCT mc.id) AS user_comment_count,
               COUNT(DISTINCT ufa.actor_id) AS user_fav_actor_count,
               COUNT(DISTINCT ufr.anime_character_id) AS user_fav_role_count,
               COUNT(DISTINCT ufm.movie_id) AS user_fav_movie_count
        FROM User u
        LEFT JOIN movie_comment mc ON mc.user_id = u.id AND mc.is_blocked = FALSE
        LEFT JOIN UserFavoriteActor ufa ON ufa.user_id = u.id
        LEFT JOIN UserFavoriteAnimeCharacter ufr ON ufr.user_id = u.id
        LEFT JOIN UserFavoriteMovie ufm ON ufm.user_id = u.id
        GROUP BY u.id
    """, conn)

    # 电影特征
    movie_feat = pd.read_sql("""
        SELECT m.id AS movie_id, m.genre, m.main_type, m.language, m.director,
               m.country_region, m.runtime,
               COALESCE(AVG(mc.rating), 3.0) AS movie_avg_rating,
               COUNT(DISTINCT mc.id) AS movie_comment_count,
               COUNT(DISTINCT ufm.user_id) AS movie_fav_count
        FROM Movie m
        LEFT JOIN movie_comment mc ON mc.movie_id = m.id AND mc.is_blocked = FALSE
        LEFT JOIN UserFavoriteMovie ufm ON ufm.movie_id = m.id
        GROUP BY m.id
    """, conn)

    # 用户情感偏好标签特征（三级标签体系）
    emotion_feat = pd.read_sql("""
        SELECT mc.user_id,
               COUNT(DISTINCT cet.id) AS user_emotion_tag_count,
               COALESCE(
                   (SELECT cet2.emotion_category
                    FROM movie_comment mc2
                    JOIN CommentEmotionTag cet2 ON cet2.comment_id = mc2.id
                    WHERE mc2.user_id = mc.user_id AND cet2.comment_type = 'movie'
                    GROUP BY cet2.emotion_category ORDER BY COUNT(*) DESC LIMIT 1),
                   'unknown'
               ) AS user_top_emotion_tag,
               COALESCE(
                   (SELECT cet3.sentiment
                    FROM movie_comment mc3
                    JOIN CommentEmotionTag cet3 ON cet3.comment_id = mc3.id
                    WHERE mc3.user_id = mc.user_id AND cet3.sentiment IS NOT NULL
                    GROUP BY cet3.sentiment ORDER BY COUNT(*) DESC LIMIT 1),
                   'neutral'
               ) AS user_sentiment
        FROM movie_comment mc
        JOIN CommentEmotionTag cet ON cet.comment_id = mc.id
        GROUP BY mc.user_id
    """, conn)

    df = samples.merge(user_feat, on='user_id', how='left')
    df = df.merge(movie_feat, on='movie_id', how='left')
    df = df.merge(emotion_feat, on='user_id', how='left')
    df.fillna({'user_avg_rating': 3.0, 'movie_avg_rating': 3.0,
               'user_comment_count': 0, 'movie_comment_count': 0,
               'user_fav_actor_count': 0, 'user_fav_role_count': 0,
               'user_fav_movie_count': 0, 'movie_fav_count': 0,
               'runtime': 90, 'genre': '', 'main_type': '',
               'language': '', 'director': '', 'country_region': '',
               'user_emotion_tag_count': 0,
               'user_top_emotion_tag': 'unknown',
               'user_sentiment': 'neutral'}, inplace=True)
    df['label'] = df['label'].astype(np.int64)
    return df


# ============================================================
# 特征预处理
# ============================================================

def preprocess(df: pd.DataFrame, spec_path='feature_spec.pkl'):
    """加载训练时保存的编码器，transform 而非 re-fit"""

    with open(spec_path, 'rb') as f:
        spec = pickle.load(f)

    label_encoders = spec['label_encoders']
    scaler = spec['scaler']
    sparse_cols = spec['sparse_cols']
    dense_cols = spec['dense_cols']

    # Sparse: 用训练时的 LabelEncoder transform，未见过的值映射为 0
    for col in sparse_cols:
        le = label_encoders[col]
        known = set(le.classes_)
        series = df[col].astype(str)
        df[col] = series.apply(lambda x: le.transform([x])[0] if x in known else 0)

    # Dense: 用训练时的 scaler transform
    df[dense_cols] = scaler.transform(df[dense_cols].fillna(0))

    # 用训练时的 vocab size 定义 SparseFeat（保持一致）
    EMBED_DIM = 4
    vocab_sizes = {col: len(le.classes_) + 1 for col, le in label_encoders.items()}
    sparse_features = [
        SparseFeat(col, vocab_sizes[col], EMBED_DIM) for col in sparse_cols
    ]
    dense_features = [DenseFeat(col, 1) for col in dense_cols]
    feature_columns = sparse_features + dense_features

    X = {}
    for feat in sparse_cols:
        X[feat] = df[feat].astype(np.int64).values
    for feat in dense_cols:
        X[feat] = df[feat].astype(np.float32).values
    y = df['label'].astype(np.int64).values

    return X, y, feature_columns, df


# ============================================================
# PyTorch 模型测试
# ============================================================

def test_pytorch(model_path, X, y, feature_columns):
    """加载 PyTorch 模型并评估（3 分类）"""
    model = DeepFM(
        linear_feature_columns=feature_columns,
        dnn_feature_columns=feature_columns,
        dnn_hidden_units=[64, 32],
        dnn_dropout=0.2,
        task='multiclass',
        device='cuda' if torch.cuda.is_available() else 'cpu',
    )
    model.compile('adam', 'sparse_categorical_crossentropy', metrics=['accuracy'])
    model.load_state_dict(torch.load(model_path, map_location='cpu'))
    model.eval()

    pred = model.predict(X, batch_size=1024)  # shape (N, 3) — softmax probabilities
    y_pred_class = pred.argmax(axis=1)         # predicted class 0/1/2
    y_pred_like = pred[:, 2]                   # P(喜欢) 用于 Top-K

    return y_pred_class, y_pred_like, pred


# ============================================================
# ONNX 模型测试
# ============================================================

def test_onnx(model_path, X, y):
    """加载 ONNX 模型并评估（3 分类）"""
    import onnxruntime as ort
    session = ort.InferenceSession(model_path)

    inputs = {}
    for k, v in X.items():
        inputs[k] = np.array(v, dtype=np.float32).reshape(-1, 1)

    outputs = session.run(None, inputs)
    pred = outputs[0]  # shape (N, 3)
    y_pred_class = pred.argmax(axis=1)
    y_pred_like = pred[:, 2]

    return y_pred_class, y_pred_like, pred


# ============================================================
# 评估指标
# ============================================================

def compute_metrics(y_true, y_pred_class):
    """计算 3 分类指标"""
    return {
        'Accuracy': accuracy_score(y_true, y_pred_class),
        'Precision(macro)': precision_score(y_true, y_pred_class, average='macro', zero_division=0),
        'Recall(macro)': recall_score(y_true, y_pred_class, average='macro', zero_division=0),
        'F1(macro)': f1_score(y_true, y_pred_class, average='macro', zero_division=0),
    }


def compute_topk_metrics(df: pd.DataFrame, y_pred_like, k=20):
    """
    Top-K 推荐：用 P(喜欢) 排序，统计 topK 中实际喜欢(label=2) 的命中率
    """
    df['pred'] = y_pred_like
    user_hits = 0
    user_total = 0
    total_hits = 0
    total_like = (df['label'] == 2).sum()

    for user_id, group in df.groupby('user_id'):
        topk = group.nlargest(k, 'pred')
        hits = (topk['label'] == 2).sum()
        total_hits += hits
        user_hits += 1 if hits > 0 else 0
        user_total += 1

    return {
        f'Precision@{k}': total_hits / (user_total * k) if user_total > 0 else 0,
        f'Recall@{k}': total_hits / total_like if total_like > 0 else 0,
        f'HitRate@{k}': user_hits / user_total if user_total > 0 else 0,
    }


# ============================================================
# 主函数
# ============================================================

def main():
    parser = argparse.ArgumentParser(description='DeepFM 模型测试脚本')
    parser.add_argument('--model', required=True, help='模型路径 (.pth 或 .onnx)')
    parser.add_argument('--onnx', action='store_true', help='使用 ONNX Runtime 推理')
    parser.add_argument('--samples', type=int, default=20000, help='测试样本数')
    parser.add_argument('--topk', type=int, default=20, help='Top-K 推荐评估')
    parser.add_argument('--spec', default='feature_spec.pkl', help='特征编码器文件路径')
    args = parser.parse_args()

    print("=" * 60)
    print("  影视推荐系统 — 模型测试")
    print(f"  模型: {args.model}")
    print(f"  模式: {'ONNX Runtime' if args.onnx else 'PyTorch'}")
    print("=" * 60)

    # 1. 导出测试数据
    print("\n[1/3] 导出测试数据...")
    conn = get_connection()
    try:
        df = export_test_data(conn, limit=args.samples)
        labels = ['讨厌(0)', '一般(1)', '喜欢(2)']
        vc = df['label'].value_counts().sort_index()
        dist = ', '.join(f'{labels[i]}={vc.get(i, 0)}' for i in range(3))
        print(f"  测试样本: {len(df)} 条 ({dist})")
    finally:
        conn.close()

    # 2. 特征预处理
    print("\n[2/3] 特征预处理...")
    X, y, feature_columns, df_processed = preprocess(df, args.spec)

    # 3. 推理
    print("\n[3/3] 模型推理...")
    if args.onnx:
        y_pred_class, y_pred_like, _ = test_onnx(args.model, X, y)
    else:
        y_pred_class, y_pred_like, _ = test_pytorch(args.model, X, y, feature_columns)

    # 4. 评估
    metrics = compute_metrics(y, y_pred_class)
    topk = compute_topk_metrics(df_processed, y_pred_like, k=args.topk)

    print("\n" + "=" * 60)
    print("  分类指标")
    print("=" * 60)
    for k, v in metrics.items():
        print(f"  {k:12s}: {v:.4f}")

    print("\n" + "=" * 60)
    print(f"  Top-{args.topk} 推荐指标")
    print("=" * 60)
    for k, v in topk.items():
        print(f"  {k:12s}: {v:.4f}")
    print()


if __name__ == '__main__':
    main()
