"""
影视推荐系统 — DeepFM 训练脚本（评分预测 / Regression）
========================================================
功能：
1. 从 MySQL 导出用户评分数据（UserRateMovie + movie_comment, rating 1~5）
2. 构建训练数据集（评分样本 + 特征拼接）
3. DeepFM 回归模型训练（task='regression', loss='mse'）
4. 推理时预测评分（如 4.72），按评分排序推荐

使用方法：
  python export_and_train.py --epochs 20
"""

import argparse
import os
import json
import pickle
import numpy as np
import pandas as pd
import torch
from sklearn.preprocessing import LabelEncoder, MinMaxScaler
from sklearn.model_selection import train_test_split
from deepctr_torch.models import DeepFM
from deepctr_torch.inputs import SparseFeat, DenseFeat
import pymysql
import sys
import io

# 强制标准输出和错误输出使用 UTF-8 编码
sys.stdout = io.TextIOWrapper(sys.stdout.buffer, encoding='utf-8')
sys.stderr = io.TextIOWrapper(sys.stderr.buffer, encoding='utf-8')

# ============================================================
# 1. 数据库配置与数据导出
# ============================================================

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


def export_rating_samples(conn) -> pd.DataFrame:
    """从 UserRateMovie + movie_comment 导出真实评分（1~5），去重取均值"""
    sql = """
    SELECT user_id, movie_id, ROUND(AVG(rating), 1) AS label FROM (
        SELECT user_id, movie_id, rating FROM UserRateMovie WHERE isBlocked = FALSE
        UNION ALL
        SELECT user_id, movie_id, rating FROM movie_comment WHERE is_blocked = FALSE
    ) t
    GROUP BY user_id, movie_id
    """
    return pd.read_sql(sql, conn)


def export_unrated_samples(conn, n_per_user: int = 10) -> pd.DataFrame:
    """未评分样本：每用户随机抽取未交互电影，label 填总体均值（冷启动补全）"""
    sql = """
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
    return pd.read_sql(sql, conn)


def export_user_features(conn) -> pd.DataFrame:
    """用户侧特征"""
    sql = """
    SELECT
        u.id AS user_id,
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
    GROUP BY u.id, u.favorite_genres
    """
    return pd.read_sql(sql, conn)


def export_movie_features(conn) -> pd.DataFrame:
    """电影侧特征"""
    sql = """
    SELECT
        m.id AS movie_id,
        m.genre,
        m.main_type,
        m.language,
        m.director,
        m.country_region,
        m.runtime,
        m.movie_tags,
        COALESCE(AVG(mc.rating), 3.0) AS movie_avg_rating,
        COUNT(DISTINCT mc.id) AS movie_comment_count,
        COUNT(DISTINCT ufm.user_id) AS movie_fav_count
    FROM Movie m
    LEFT JOIN movie_comment mc ON mc.movie_id = m.id AND mc.is_blocked = FALSE
    LEFT JOIN UserFavoriteMovie ufm ON ufm.movie_id = m.id
    GROUP BY m.id
    """
    return pd.read_sql(sql, conn)


def export_user_emotion_features(conn) -> pd.DataFrame:
    """从 CommentEmotionTag 提取用户偏好标签特征（三级标签体系）"""
    sql = """
    SELECT
        mc.user_id,
        COUNT(DISTINCT cet.id) AS user_emotion_tag_count,
        COALESCE(
            (SELECT cet2.emotion_category
             FROM movie_comment mc2
             JOIN CommentEmotionTag cet2 ON cet2.comment_id = mc2.id
             WHERE mc2.user_id = mc.user_id AND cet2.comment_type = 'movie'
             GROUP BY cet2.emotion_category
             ORDER BY COUNT(*) DESC LIMIT 1),
            'unknown'
        ) AS user_top_emotion_tag,
        COALESCE(
            (SELECT cet3.sentiment
             FROM movie_comment mc3
             JOIN CommentEmotionTag cet3 ON cet3.comment_id = mc3.id
             WHERE mc3.user_id = mc.user_id AND cet3.sentiment IS NOT NULL
             GROUP BY cet3.sentiment
             ORDER BY COUNT(*) DESC LIMIT 1),
            'neutral'
        ) AS user_sentiment
    FROM movie_comment mc
    JOIN CommentEmotionTag cet ON cet.comment_id = mc.id
    GROUP BY mc.user_id
    """
    return pd.read_sql(sql, conn)


def export_actor_match(conn, user_id, movie_id) -> int:
    """用户偏好演员与电影演员的重合数"""
    sql = """
    SELECT COUNT(*) AS cnt
    FROM UserFavoriteActor ufa
    JOIN MovieAndActor maa ON maa.actor_id = ufa.actor_id
    WHERE ufa.user_id = %s AND maa.movie_id = %s
    """
    return pd.read_sql(sql, conn, params=(user_id, movie_id)).iloc[0]['cnt']


def compute_genre_match(user_fav_genres, movie_genre) -> int:
    """用户偏好题材与电影题材的重合数（支持、/,逗号分隔）"""
    if not user_fav_genres or not movie_genre:
        return 0
    import re
    user_set = set(g.strip() for g in re.split(r'[/,、]', user_fav_genres) if g.strip())
    movie_set = set(g.strip() for g in re.split(r'[/,、]', movie_genre) if g.strip())
    return len(user_set & movie_set)


def compute_genre_dislike_match(user_disliked_genres, movie_genre) -> int:
    """用户不喜欢的题材与电影题材的重合数（负向惩罚）"""
    if not user_disliked_genres or not movie_genre:
        return 0
    import re
    disliked_set = set(g.strip() for g in re.split(r'[/,、]', user_disliked_genres) if g.strip())
    movie_set = set(g.strip() for g in re.split(r'[/,、]', movie_genre) if g.strip())
    return -len(disliked_set & movie_set)


# ============================================================
# 2. 数据集构建
# ============================================================

def build_dataset(conn) -> pd.DataFrame:
    """构建评分数据集：评分样本 + 未评分样本（冷启动），拼接用户/电影特征"""
    print("[1/2] 导出评分样本（UserRateMovie + movie_comment）...")
    rated = export_rating_samples(conn)
    print(f"  评分样本: {len(rated)} 条")
    print(f"  评分分布: mean={rated['label'].mean():.2f}, "
          f"min={rated['label'].min():.0f}, max={rated['label'].max():.0f}")

    print("[2/2] 导出未评分样本（冷启动补全）...")
    unrated = export_unrated_samples(conn)
    # 去重：排除已评分对
    rated_pairs = set(zip(rated['user_id'], rated['movie_id']))
    unrated = unrated[~unrated.apply(lambda r: (r['user_id'], r['movie_id']) in rated_pairs, axis=1)]
    # 未评分缺省值 = 3.0
    unrated['label'] = 3.0
    print(f"  未评分样本: {len(unrated)} 条 (label=3.0)")

    samples = pd.concat([rated, unrated], ignore_index=True)
    print(f"  总样本: {len(samples)} 条")

    print("[3/5] 导出用户特征...")
    user_feat = export_user_features(conn)
    print(f"  用户特征: {len(user_feat)} 行")

    print("[4/5] 导出电影特征...")
    movie_feat = export_movie_features(conn)
    print(f"  电影特征: {len(movie_feat)} 行")

    print("[5/5] 导出用户情感偏好特征...")
    emotion_feat = export_user_emotion_features(conn)
    print(f"  情感标签特征: {len(emotion_feat)} 行")

    print("[6/6] 拼接特征...")
    df = samples.merge(user_feat, on='user_id', how='left')
    df = df.merge(movie_feat, on='movie_id', how='left')
    df = df.merge(emotion_feat, on='user_id', how='left')

    # 填充缺失值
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

    # 计算用户偏好题材与电影题材的重合数（冷启动关键特征）
    print("[7/7] 计算 genre_match_score（用户-电影题材重合度）...")
    df['genre_match_score'] = df.apply(
        lambda r: compute_genre_match(r['user_favorite_genres'], r['genre']), axis=1
    )
    match_stats = df['genre_match_score'].describe()
    print(f"  genre_match_score: mean={match_stats['mean']:.2f}, max={match_stats['max']:.0f}")

    # 计算用户不喜欢的题材与电影题材的重合数（负向惩罚）
    df['genre_dislike_match_score'] = df.apply(
        lambda r: compute_genre_dislike_match(r['user_disliked_genres'], r['genre']), axis=1
    )
    dislike_stats = df['genre_dislike_match_score'].describe()
    print(f"  genre_dislike_match_score: mean={dislike_stats['mean']:.2f}, min={dislike_stats['min']:.0f}")

    df['label'] = df['label'].astype(np.float32)
    return df


# ============================================================
# 3. 特征工程
# ============================================================

def preprocess_features(df: pd.DataFrame):
    EMBED_DIM = 4
    sparse_cols = ['user_id', 'movie_id', 'genre', 'main_type', 'language', 'director', 'country_region', 'movie_tags', 'user_top_emotion_tag', 'user_sentiment', 'user_favorite_genres', 'user_disliked_genres']
    dense_cols = ['user_avg_rating', 'user_comment_count', 'user_fav_actor_count', 'user_fav_role_count', 'user_fav_movie_count', 'movie_avg_rating', 'movie_comment_count', 'movie_fav_count', 'runtime', 'user_emotion_tag_count', 'genre_match_score', 'genre_dislike_match_score']

    # 1. 手动构建支持 OOV 的映射字典 (0 预留给 "unknown")
    mappings = {}
    for col in sparse_cols:
        series = df[col].fillna("unknown").astype(str)
        # 提取除 "unknown" 以外的所有唯一值
        uniques = [val for val in pd.unique(series) if val != "unknown"]
        # 映射关系：已知值 -> 1 到 N
        mapping = {val: idx + 1 for idx, val in enumerate(uniques)}
        mapping["unknown"] = 0
        
        mappings[col] = {
            "mapping": mapping,
            "vocab": uniques,
            "vocab_size": len(uniques) + 1  # 包含了 0 (unknown) 占位符
        }
        # 应用映射
        df[col] = series.map(mapping).fillna(0).astype(np.int64)

    # Dense 归一化
    scaler = MinMaxScaler()
    df[dense_cols] = scaler.fit_transform(df[dense_cols])

    # 保存编码器，供 test_model.py 复用
    with open('feature_spec.pkl', 'wb') as f:
        pickle.dump({'mappings': mappings, 'scaler': scaler,
                     'sparse_cols': sparse_cols, 'dense_cols': dense_cols}, f)
    print("特征编码器已保存: feature_spec.pkl")

    # 导出 JSON 格式 spec，供 RecommendationModule Java 推理使用
    sparse_spec = {}
    for col in sparse_cols:
        spec = mappings[col]
        sparse_spec[col] = {
            "vocab_size": int(spec["vocab_size"]),
            "vocab": spec["vocab"],  # 纯已知词表
            "embedding_dim": EMBED_DIM,
        }
        
    feature_spec_json = {
        "model": "DeepFM",
        "embedding_dim": EMBED_DIM,
        "task": "regression",
        "sparse_features": sparse_spec,
        "dense_features": dense_cols,
        "sequence_features": {},
        "feature_order": sparse_cols + dense_cols,
        "label": "label",
        "model_params": {
            "dnn_hidden_units": [64, 32],
            "dnn_dropout": 0.2,
            "l2_reg_linear": 1e-5,
            "l2_reg_embedding": 1e-5,
        },
    }
    with open('feature_spec.json', 'w', encoding='utf-8') as f:
        json.dump(feature_spec_json, f, ensure_ascii=False, indent=2)
    print("特征规格已保存: feature_spec.json")

    # DeepCTR 特征定义（词表大小直接取 mapping 的 vocab_size）
    sparse_features = [
        SparseFeat(col, mappings[col]['vocab_size'], EMBED_DIM) for col in sparse_cols
    ]
    dense_features = [DenseFeat(col, 1) for col in dense_cols]
    feature_columns = sparse_features + dense_features

    X = {}
    for feat in sparse_cols:
        X[feat] = df[feat].values
    for feat in dense_cols:
        X[feat] = df[feat].values
    y = df['label'].astype(np.float32).values

    return X, y, feature_columns, sparse_features, dense_features


# ============================================================
# 4. 模型训练
# ============================================================

def train_model(X, y, feature_columns, args):
    """DeepFM 回归训练（task='regression', loss='mse'）"""
    # 回归不需要 stratify，普通随机切分
    train_idx, val_idx = train_test_split(np.arange(len(y)), test_size=0.2, random_state=42)
    X_train = {k: v[train_idx] for k, v in X.items()}
    X_val   = {k: v[val_idx]   for k, v in X.items()}
    y_train = y[train_idx]
    y_val   = y[val_idx]

    print(f"Train: {len(y_train)} samples, y_mean={y_train.mean():.2f}, y_std={y_train.std():.2f}")
    print(f"Val:   {len(y_val)} samples, y_mean={y_val.mean():.2f}, y_std={y_val.std():.2f}")

    model = DeepFM(
        linear_feature_columns=feature_columns,
        dnn_feature_columns=feature_columns,
        dnn_hidden_units=[64, 32],
        dnn_dropout=0.2,
        l2_reg_linear=1e-5,
        l2_reg_embedding=1e-5,
        task='regression',
        device='cuda' if torch.cuda.is_available() else 'cpu',
    )
    # 回归：预测评分 1~5
    model.compile('adam', 'mse', metrics=['mae'])

    history = model.fit(
        X_train, y_train,
        batch_size=64,
        epochs=args.epochs,
        validation_data=(X_val, y_val),
    )

    # 保存 PyTorch 模型
    torch.save(model.state_dict(), 'deepfm_model.pth')
    print(f"PyTorch 模型已保存: deepfm_model.pth")

    return model, history


# ============================================================
# 5. 主函数
# ============================================================

def main():
    parser = argparse.ArgumentParser(description='DeepFM 训练脚本')
    parser.add_argument('--db-host', default=DB_CONFIG['host'])
    parser.add_argument('--db-port', type=int, default=DB_CONFIG['port'])
    parser.add_argument('--db-user', default=DB_CONFIG['user'])
    parser.add_argument('--db-pass', default=DB_CONFIG['password'])
    parser.add_argument('--db-name', default=DB_CONFIG['database'])
    parser.add_argument('--epochs', type=int, default=20, help='训练轮数')
    parser.add_argument('--output', default='deepfm.onnx', help='ONNX 输出路径')
    args = parser.parse_args()

    DB_CONFIG.update({
        'host': args.db_host, 'port': args.db_port,
        'user': args.db_user, 'password': args.db_pass,
        'database': args.db_name,
    })

    print("=" * 60)
    print("  影视推荐系统 — DeepFM 训练 + ONNX 导出")
    print("=" * 60)

    conn = get_connection()
    try:
        df = build_dataset(conn)
        print(f"\n数据集构建完成: {len(df)} 条样本, {len(df.columns)} 个特征")

        X, y, feature_columns, sparse_feats, dense_feats = preprocess_features(df)
        print(f"Sparse 特征: {[f.name for f in sparse_feats]}")
        print(f"Dense 特征:  {[f.name for f in dense_feats]}")

        model, history = train_model(X, y, feature_columns, args)
        print(f"\n训练完成! ONNX 模型: {args.output}")
    finally:
        conn.close()


if __name__ == '__main__':
    main()
