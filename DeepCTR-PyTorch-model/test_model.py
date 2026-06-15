"""
影视推荐系统 — 模型测试脚本（评分预测 / Regression）
=======================================================
功能：
1. 加载训练好的 PyTorch 模型（.pth）
2. 从 MySQL 导出测试数据集（评分样本）
3. 回归指标：MAE、RMSE
4. Top-K 推荐评估：按预测评分排序，统计命中率

使用方法：
  python test_model.py --model deepfm_model.pth
"""

import argparse
import os
import pickle
import numpy as np
import pandas as pd
import torch
from sklearn.metrics import mean_absolute_error, mean_squared_error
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
    """导出测试样本：评分数据 + 未评分样本（模拟真实推荐场景）"""
    # 评分样本（1~5 分）
    rating_sql = """
    SELECT user_id, movie_id, ROUND(AVG(rating), 1) AS label FROM (
        SELECT user_id, movie_id, rating FROM UserRateMovie WHERE isBlocked = FALSE
        UNION ALL
        SELECT user_id, movie_id, rating FROM movie_comment WHERE is_blocked = FALSE
    ) t
    GROUP BY user_id, movie_id
    """
    rated = pd.read_sql(rating_sql, conn)
    rated['is_unrated'] = 0

    # 未评分样本（每用户随机抽未交互电影）
    unrated_sql = """
    SELECT u.id AS user_id, m.id AS movie_id
    FROM User u
    CROSS JOIN (SELECT id FROM Movie ORDER BY RAND() LIMIT 500) m
    WHERE (u.id, m.id) NOT IN (
        SELECT user_id, movie_id FROM UserRateMovie WHERE isBlocked = FALSE
    )
      AND (u.id, m.id) NOT IN (
        SELECT user_id, movie_id FROM movie_comment WHERE is_blocked = FALSE
    )
    """
    unrated = pd.read_sql(unrated_sql, conn)
    # 去重
    rated_pairs = set(zip(rated['user_id'], rated['movie_id']))
    unrated = unrated[~unrated.apply(lambda r: (r['user_id'], r['movie_id']) in rated_pairs, axis=1)]
    unrated['label'] = 3.0
    unrated['is_unrated'] = 1

    # 混合：一半评分 + 一半未评分
    n_rated = min(int(limit * 0.5), len(rated))
    n_unrated = min(limit - n_rated, len(unrated))
    rated = rated.sample(n=n_rated, random_state=42)
    unrated = unrated.sample(n=n_unrated, random_state=42)

    samples = pd.concat([rated, unrated], ignore_index=True)
    samples = samples.sample(n=min(limit, len(samples)), random_state=42)
    print(f"  评分样本: {len(rated)} 条, 未评分样本: {len(unrated)} 条 (label=3.0)")

    # 用户特征
    user_feat = pd.read_sql("""
        SELECT u.id AS user_id,
               COALESCE(AVG(mc.rating), 3.0) AS user_avg_rating,
               COUNT(DISTINCT mc.id) AS user_comment_count,
               COUNT(DISTINCT ufa.actor_id) AS user_fav_actor_count,
               COUNT(DISTINCT ufr.anime_character_id) AS user_fav_role_count,
               COUNT(DISTINCT ufm.movie_id) AS user_fav_movie_count,
               COALESCE(u.favorite_genres, '') AS user_favorite_genres,
               COALESCE(u.disliked_genres, '') AS user_disliked_genres
        FROM User u
        LEFT JOIN movie_comment mc ON mc.user_id = u.id AND mc.is_blocked = FALSE
        LEFT JOIN UserFavoriteActor ufa ON ufa.user_id = u.id
        LEFT JOIN UserFavoriteAnimeCharacter ufr ON ufr.user_id = u.id
        LEFT JOIN UserFavoriteMovie ufm ON ufm.user_id = u.id
        GROUP BY u.id, u.favorite_genres, u.disliked_genres
    """, conn)

    # 电影特征
    movie_feat = pd.read_sql("""
        SELECT m.id AS movie_id, m.genre, m.main_type, m.language, m.director,
               m.country_region, m.runtime, m.movie_tags,
               COALESCE(AVG(mc.rating), 3.0) AS movie_avg_rating,
               COUNT(DISTINCT mc.id) AS movie_comment_count,
               COUNT(DISTINCT ufm.user_id) AS movie_fav_count
        FROM Movie m
        LEFT JOIN movie_comment mc ON mc.movie_id = m.id AND mc.is_blocked = FALSE
        LEFT JOIN UserFavoriteMovie ufm ON ufm.movie_id = m.id
        GROUP BY m.id
    """, conn)

    # 用户情感偏好标签特征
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
               'movie_tags': '',
               'user_emotion_tag_count': 0,
               'user_top_emotion_tag': 'unknown',
               'user_sentiment': 'neutral',
               'user_favorite_genres': '',
               'user_disliked_genres': ''}, inplace=True)

    # 计算用户偏好题材与电影题材的重合数
    import re
    def _genre_match(row):
        ug = row.get('user_favorite_genres', '')
        mg = row.get('genre', '')
        if not ug or not mg:
            return 0
        us = set(g.strip() for g in re.split(r'[/,、]', str(ug)) if g.strip())
        ms = set(g.strip() for g in re.split(r'[/,、]', str(mg)) if g.strip())
        return len(us & ms)
    df['genre_match_score'] = df.apply(_genre_match, axis=1)

    # 计算用户不喜欢的题材与电影题材的重合数（负向惩罚）
    def _genre_dislike_match(row):
        dg = row.get('user_disliked_genres', '')
        mg = row.get('genre', '')
        if not dg or not mg:
            return 0
        ds = set(g.strip() for g in re.split(r'[/,、]', str(dg)) if g.strip())
        ms = set(g.strip() for g in re.split(r'[/,、]', str(mg)) if g.strip())
        return -len(ds & ms)
    df['genre_dislike_match_score'] = df.apply(_genre_dislike_match, axis=1)

    df['label'] = df['label'].astype(np.float32)
    return df


# ============================================================
# 特征预处理
# ============================================================

def preprocess(df: pd.DataFrame, spec_path='feature_spec.pkl'):
    """加载训练时保存的映射，transform 而非 re-fit"""
    with open(spec_path, 'rb') as f:
        spec = pickle.load(f)

    mappings = spec['mappings']  # 修改：加载 mappings 
    scaler = spec['scaler']
    sparse_cols = spec['sparse_cols']
    dense_cols = spec['dense_cols']

    # Sparse: 使用保存的 mappings 映射，未见过的值用 map().fillna(0) 自动归为 0 (unknown)
    for col in sparse_cols:
        col_map = mappings[col]["mapping"]
        series = df[col].fillna("unknown").astype(str)
        df[col] = series.map(col_map).fillna(0).astype(np.int64)

    # Dense: 用训练时的 scaler transform
    df[dense_cols] = scaler.transform(df[dense_cols].fillna(0))

    # 用训练时的 mappings 定义 SparseFeat
    EMBED_DIM = 4
    sparse_features = [
        SparseFeat(col, mappings[col]["vocab_size"], EMBED_DIM) for col in sparse_cols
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
    """加载 PyTorch 回归模型并预测评分"""
    model = DeepFM(
        linear_feature_columns=feature_columns,
        dnn_feature_columns=feature_columns,
        dnn_hidden_units=[64, 32],
        dnn_dropout=0.2,
        task='regression',
        device='cuda' if torch.cuda.is_available() else 'cpu',
    )
    model.compile('adam', 'mse', metrics=['mae'])
    model.load_state_dict(torch.load(model_path, map_location='cpu'))
    model.eval()

    y_pred = model.predict(X, batch_size=1024).flatten()
    return y_pred


# ============================================================
# 评估指标
# ============================================================

def compute_metrics(y_true, y_pred):
    """计算回归指标"""
    return {
        'MAE': mean_absolute_error(y_true, y_pred),
        'RMSE': np.sqrt(mean_squared_error(y_true, y_pred)),
    }


def compute_topk_metrics(df: pd.DataFrame, y_pred, k=20):
    """Top-K：按预测评分排序，统计高评分(>=4)电影的命中率"""
    df = df.copy()
    df['pred'] = y_pred
    total_hits = 0
    user_total = 0
    total_liked = 0

    for user_id, group in df.groupby('user_id'):
        topk = group.nlargest(k, 'pred')
        hits = (topk['label'] >= 4).sum()
        total_hits += hits
        total_liked += (group['label'] >= 4).sum()
        user_total += 1

    return {
        f'Precision@{k}': total_hits / (user_total * k) if user_total > 0 else 0,
        f'HitRate@{k}': sum(
            (group.nlargest(k, 'pred')['label'] >= 4).any()
            for _, group in df.groupby('user_id')
        ) / user_total if user_total > 0 else 0,
    }


# ============================================================
# 主函数
# ============================================================

def main():
    parser = argparse.ArgumentParser(description='DeepFM 回归模型测试脚本')
    parser.add_argument('--model', required=True, help='模型路径 (.pth)')
    parser.add_argument('--samples', type=int, default=20000, help='测试样本数')
    parser.add_argument('--topk', type=int, default=20, help='Top-K 推荐评估')
    parser.add_argument('--spec', default='feature_spec.pkl', help='特征编码器文件路径')
    args = parser.parse_args()

    print("=" * 60)
    print("  影视推荐系统 — 模型测试（评分预测）")
    print(f"  模型: {args.model}")
    print("=" * 60)

    # 1. 导出测试数据
    print("\n[1/3] 导出测试数据...")
    conn = get_connection()
    try:
        df = export_test_data(conn, limit=args.samples)
        print(f"  测试样本: {len(df)} 条, y_mean={df['label'].mean():.2f}")
    finally:
        conn.close()

    # 2. 特征预处理
    print("\n[2/3] 特征预处理...")
    X, y, feature_columns, df_processed = preprocess(df, args.spec)

    # 3. 推理
    print("\n[3/3] 模型推理...")
    y_pred = test_pytorch(args.model, X, y, feature_columns)

    # 4. 评估
    metrics = compute_metrics(y, y_pred)
    topk = compute_topk_metrics(df_processed, y_pred, k=args.topk)

    print("\n" + "=" * 60)
    print("  回归指标")
    print("=" * 60)
    for k, v in metrics.items():
        print(f"  {k:6s}: {v:.4f}")

    print("\n" + "=" * 60)
    print(f"  Top-{args.topk} 推荐指标")
    print("=" * 60)
    for k, v in topk.items():
        print(f"  {k:12s}: {v:.4f}")

    # 5. 样例预测（分层展示）
    print("\n" + "=" * 60)
    print("  样例预测")
    print("=" * 60)
    # 已评分：1~5 分各 10 条
    print("  [已评分样本]")
    for rating in [1.0, 2.0, 3.0, 4.0, 5.0]:
        count = 0
        for i in range(len(y)):
            if y[i] == rating and count < 10:
                if count == 0:
                    print(f"  --- 评分 {int(rating)} ---")
                print(f"    真实: {y[i]:.1f}  →  预测: {y_pred[i]:.2f}  (偏差: {y_pred[i]-y[i]:+.2f})")
                count += 1
    # 未评分（冷启动，label=3.0）
    print("  [未评分/冷启动样本]")
    count = 0
    for i in range(len(y)):
        if df_processed['is_unrated'].iloc[i] == 1 and count < 10:
            print(f"    真实: {y[i]:.1f}  →  预测: {y_pred[i]:.2f}  (偏差: {y_pred[i]-y[i]:+.2f})")
            count += 1
    print()


if __name__ == '__main__':
    main()
