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
import numpy as np
import pandas as pd
import torch
from sklearn.metrics import roc_auc_score, accuracy_score, precision_score, recall_score, f1_score
from sklearn.preprocessing import LabelEncoder, MinMaxScaler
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
    """导出测试用样本：正样本 + 负样本"""
    pos_sql = """
    SELECT user_id, movie_id, 1 AS label FROM (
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
    ) t
    LIMIT 10000
    """
    neg_sql = f"""
    SELECT user_id, movie_id, 0 AS label FROM (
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
        UNION
        SELECT user_id, movie_id FROM UserRateMovie
        WHERE rating <= 3 AND isBlocked = FALSE
    ) t
    LIMIT 30000
    """
    pos = pd.read_sql(pos_sql, conn)
    neg = pd.read_sql(neg_sql, conn)
    # 排除与正样本重叠的负样本
    pos_pairs = set(zip(pos['user_id'], pos['movie_id']))
    neg = neg[~neg.apply(lambda r: (r['user_id'], r['movie_id']) in pos_pairs, axis=1)]
    samples = pd.concat([pos, neg], ignore_index=True)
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

def preprocess(df: pd.DataFrame):
    sparse_cols = ['user_id', 'movie_id', 'genre', 'main_type', 'language', 'director', 'country_region',
                   'user_top_emotion_tag', 'user_sentiment']
    dense_cols = ['user_avg_rating', 'user_comment_count', 'user_fav_actor_count',
                  'user_fav_role_count', 'user_fav_movie_count',
                  'movie_avg_rating', 'movie_comment_count', 'movie_fav_count', 'runtime',
                  'user_emotion_tag_count']

    for col in sparse_cols:
        df[col] = LabelEncoder().fit_transform(df[col].astype(str))

    scaler = MinMaxScaler()
    df[dense_cols] = scaler.fit_transform(df[dense_cols])

    EMBED_DIM = 4
    sparse_features = [
        SparseFeat('user_id', df['user_id'].nunique() + 1, EMBED_DIM),
        SparseFeat('movie_id', df['movie_id'].nunique() + 1, EMBED_DIM),
        SparseFeat('genre', df['genre'].nunique() + 1, EMBED_DIM),
        SparseFeat('main_type', df['main_type'].nunique() + 1, EMBED_DIM),
        SparseFeat('language', df['language'].nunique() + 1, EMBED_DIM),
        SparseFeat('director', df['director'].nunique() + 1, EMBED_DIM),
        SparseFeat('country_region', df['country_region'].nunique() + 1, EMBED_DIM),
        SparseFeat('user_top_emotion_tag', df['user_top_emotion_tag'].nunique() + 1, EMBED_DIM),
        SparseFeat('user_sentiment', df['user_sentiment'].nunique() + 1, EMBED_DIM),
    ]
    dense_features = [DenseFeat(col, 1) for col in dense_cols]
    feature_columns = sparse_features + dense_features

    X = {}
    for feat in sparse_cols:
        X[feat] = df[feat].astype(np.int64).values
    for feat in dense_cols:
        X[feat] = df[feat].astype(np.float32).values
    y = df['label'].astype(np.float32).values

    return X, y, feature_columns, df


# ============================================================
# PyTorch 模型测试
# ============================================================

def test_pytorch(model_path, X, y, feature_columns):
    """加载 PyTorch 模型并评估"""
    model = DeepFM(
        linear_feature_columns=feature_columns,
        dnn_feature_columns=feature_columns,
        dnn_hidden_units=[64, 32],
        dnn_dropout=0.2,
        device='cuda' if torch.cuda.is_available() else 'cpu',
    )
    model.compile('adam', 'binary_crossentropy', metrics=['auc'])
    model.load_state_dict(torch.load(model_path, map_location='cpu'))
    model.eval()

    pred = model.predict(X, batch_size=1024)
    y_pred = pred.flatten()
    y_pred_binary = (y_pred >= 0.5).astype(int)

    return y_pred, y_pred_binary


# ============================================================
# ONNX 模型测试
# ============================================================

def test_onnx(model_path, X, y):
    """加载 ONNX 模型并评估"""
    import onnxruntime as ort
    session = ort.InferenceSession(model_path)

    # 构造 ONNX 输入（全部转为 float32 tensor）
    inputs = {}
    for k, v in X.items():
        inputs[k] = np.array(v, dtype=np.float32).reshape(-1, 1)

    outputs = session.run(None, inputs)
    y_pred = outputs[0].flatten()
    y_pred_binary = (y_pred >= 0.5).astype(int)

    return y_pred, y_pred_binary


# ============================================================
# 评估指标
# ============================================================

def compute_metrics(y_true, y_pred, y_pred_binary):
    """计算分类指标"""
    return {
        'AUC': roc_auc_score(y_true, y_pred),
        'Accuracy': accuracy_score(y_true, y_pred_binary),
        'Precision': precision_score(y_true, y_pred_binary, zero_division=0),
        'Recall': recall_score(y_true, y_pred_binary, zero_division=0),
        'F1': f1_score(y_true, y_pred_binary, zero_division=0),
    }


def compute_topk_metrics(df: pd.DataFrame, y_pred, k=20):
    """
    计算 Top-K 推荐准确率
    模拟：对每个用户，模型预测分数最高的 K 部电影中包含多少实际正样本
    """
    df['pred'] = y_pred
    user_hits = 0
    user_total = 0
    total_hits = 0

    for user_id, group in df.groupby('user_id'):
        topk = group.nlargest(k, 'pred')
        hits = topk['label'].sum()
        total_hits += hits
        user_hits += 1 if hits > 0 else 0
        user_total += 1

    return {
        f'Precision@{k}': total_hits / (user_total * k) if user_total > 0 else 0,
        f'Recall@{k}': total_hits / df['label'].sum() if df['label'].sum() > 0 else 0,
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
        print(f"  测试样本: {len(df)} 条, 正样本: {df['label'].sum()} 条")
    finally:
        conn.close()

    # 2. 特征预处理
    print("\n[2/3] 特征预处理...")
    X, y, feature_columns, df_processed = preprocess(df)

    # 3. 推理
    print("\n[3/3] 模型推理...")
    if args.onnx:
        y_pred, y_pred_binary = test_onnx(args.model, X, y)
    else:
        y_pred, y_pred_binary = test_pytorch(args.model, X, y, feature_columns)

    # 4. 评估
    metrics = compute_metrics(y, y_pred, y_pred_binary)
    topk = compute_topk_metrics(df_processed, y_pred, k=args.topk)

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
