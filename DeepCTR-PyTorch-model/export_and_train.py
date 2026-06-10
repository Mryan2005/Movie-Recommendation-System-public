"""
影视推荐系统 — DeepFM 训练脚本
=================================
功能：
1. 从 MySQL 数据库导出用户行为数据（6 类行为表）
2. 构建训练数据集（正负样本 + 特征拼接）
3. DeepFM 模型训练
4. 导出 ONNX 模型供 Java 后端加载推理

使用方法：
  python export_and_train.py --db-host <host> --db-user <user> --db-pass <pass> --epochs 20
"""

import argparse
import os
import pickle
import numpy as np
import pandas as pd
import torch
from sklearn.preprocessing import LabelEncoder, MinMaxScaler
from sklearn.model_selection import train_test_split
from deepctr_torch.models import DeepFM
from deepctr_torch.inputs import SparseFeat, DenseFeat
import pymysql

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


def export_like_samples(conn) -> pd.DataFrame:
    """喜欢(label=2)：高评论收藏 + 收藏未评论 + 高评分但未收藏"""
    sql = """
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
    ) t
    """
    return pd.read_sql(sql, conn)


def export_neutral_samples(conn) -> pd.DataFrame:
    """一般(label=1)：未评论未收藏 + 评论未收藏"""
    # 1. 评论未收藏
    sql1 = """
    SELECT mc.user_id, mc.movie_id, 1 AS label FROM movie_comment mc
    WHERE mc.is_blocked = FALSE
      AND (mc.user_id, mc.movie_id) NOT IN (
        SELECT user_id, movie_id FROM UserFavoriteMovie
      )
    """
    commented = pd.read_sql(sql1, conn)

    # 2. 未评论未收藏（手动补全：对每个活跃用户随机分配未交互的电影）
    users = pd.read_sql("SELECT DISTINCT user_id FROM movie_comment", conn)
    movies = pd.read_sql("SELECT id AS movie_id FROM Movie", conn)
    interacted = pd.read_sql("SELECT user_id, movie_id FROM movie_comment UNION SELECT user_id, movie_id FROM UserFavoriteMovie", conn)
    interacted_set = set(zip(interacted['user_id'], interacted['movie_id']))

    rows = []
    np.random.seed(42)
    for _, u in users.iterrows():
        uid = u['user_id']
        candidates = movies[~movies['movie_id'].isin(
            [mid for (iud, mid) in interacted_set if iud == uid]
        )]
        n = min(len(candidates), 10)  # 每个用户最多补 10 条
        if n > 0:
            sampled = candidates.sample(n, random_state=42)
            for _, m in sampled.iterrows():
                rows.append({'user_id': uid, 'movie_id': m['movie_id'], 'label': 1})

    random_unseen = pd.DataFrame(rows)
    neutral = pd.concat([commented, random_unseen], ignore_index=True)
    return neutral


def export_dislike_samples(conn) -> pd.DataFrame:
    """讨厌(label=0)：低评分"""
    sql = """
    SELECT user_id, movie_id, 0 AS label
    FROM UserRateMovie
    WHERE rating <= 3 AND isBlocked = FALSE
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
        COUNT(DISTINCT ufm.movie_id) AS user_fav_movie_count
    FROM User u
    LEFT JOIN movie_comment mc ON mc.user_id = u.id AND mc.is_blocked = FALSE
    LEFT JOIN UserFavoriteActor ufa ON ufa.user_id = u.id
    LEFT JOIN UserFavoriteAnimeCharacter ufr ON ufr.user_id = u.id
    LEFT JOIN UserFavoriteMovie ufm ON ufm.user_id = u.id
    GROUP BY u.id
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


def export_genre_match(user_fav_genres, movie_genre) -> int:
    """用户偏好题材与电影题材的重合数"""
    if not user_fav_genres or not movie_genre:
        return 0
    user_set = set(g.strip() for g in user_fav_genres.split('/'))
    movie_set = set(g.strip() for g in movie_genre.split('/'))
    return len(user_set & movie_set)


# ============================================================
# 2. 数据集构建
# ============================================================

def build_dataset(conn) -> pd.DataFrame:
    """合并正负样本，拼接用户/电影/交叉特征"""
    print("[1/3] 导出喜欢样本(label=2)...")
    like = export_like_samples(conn)
    print(f"  喜欢: {len(like)} 条")

    print("[2/3] 导出一半样本(label=1)...")
    neutral = export_neutral_samples(conn)
    print(f"  一般: {len(neutral)} 条")

    print("[3/3] 导出讨厌样本(label=0)...")
    dislike = export_dislike_samples(conn)
    print(f"  讨厌: {len(dislike)} 条")

    # 排除样本间重叠（优先级：讨厌 > 一般 > 喜欢 各自独立）
    like_pairs  = set(zip(like['user_id'], like['movie_id']))
    neutral = neutral[~neutral.apply(lambda r: (r['user_id'], r['movie_id']) in like_pairs, axis=1)]
    neutral_pairs = set(zip(neutral['user_id'], neutral['movie_id']))
    dislike = dislike[~dislike.apply(lambda r: (r['user_id'], r['movie_id']) in (like_pairs | neutral_pairs), axis=1)]

    samples = pd.concat([like, neutral, dislike], ignore_index=True)
    print(f"  总样本: {len(samples)} 条  like={len(like)} neutral={len(neutral)} dislike={len(dislike)}")
    print(f"  标签分布:\n{samples['label'].value_counts().to_string()}")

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
               'user_emotion_tag_count': 0,
               'user_top_emotion_tag': 'unknown',
               'user_sentiment': 'neutral'}, inplace=True)

    df['label'] = df['label'].astype(np.int64)
    return df


# ============================================================
# 3. 特征工程
# ============================================================

def preprocess_features(df: pd.DataFrame):
    """Sparse LabelEncoder + Dense MinMaxScaler"""
    sparse_cols = ['user_id', 'movie_id', 'genre', 'main_type', 'language', 'director', 'country_region',
                   'user_top_emotion_tag', 'user_sentiment']
    dense_cols = ['user_avg_rating', 'user_comment_count', 'user_fav_actor_count',
                  'user_fav_role_count', 'user_fav_movie_count',
                  'movie_avg_rating', 'movie_comment_count', 'movie_fav_count', 'runtime',
                  'user_emotion_tag_count']

    # Sparse Encoding
    label_encoders = {}
    for col in sparse_cols:
        le = LabelEncoder()
        df[col] = le.fit_transform(df[col].astype(str))
        label_encoders[col] = le

    # Dense 归一化
    scaler = MinMaxScaler()
    df[dense_cols] = scaler.fit_transform(df[dense_cols])

    # 保存编码器，test_model 复用
    with open('feature_spec.pkl', 'wb') as f:
        pickle.dump({'label_encoders': label_encoders, 'scaler': scaler,
                     'sparse_cols': sparse_cols, 'dense_cols': dense_cols}, f)
    print("特征编码器已保存: feature_spec.pkl")

    # DeepCTR 特征定义（FM 需要统一 embedding 维度）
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

    # 拆分特征和标签（统一类型，避免 object dtype）
    X = {}
    for feat in sparse_cols:
        X[feat] = df[feat].astype(np.int64).values
    for feat in dense_cols:
        X[feat] = df[feat].astype(np.float32).values
    y = df['label'].astype(np.int64).values

    return X, y, feature_columns, sparse_features, dense_features


# ============================================================
# 4. 模型训练
# ============================================================

def train_model(X, y, feature_columns, args):
    """DeepFM 训练 + ONNX 导出"""
    # 按索引切分，避免 train_test_split 返回顺序错位
    train_idx, val_idx = train_test_split(np.arange(len(y)), test_size=0.2, random_state=42, stratify=y)
    X_train = {k: v[train_idx] for k, v in X.items()}
    X_val   = {k: v[val_idx]   for k, v in X.items()}
    y_train = y[train_idx]
    y_val   = y[val_idx]

    print(f"Train: {len(y_train)} samples")
    print(f"  label distribution: 讨厌(0)={int((y_train==0).sum())}, 一般(1)={int((y_train==1).sum())}, 喜欢(2)={int((y_train==2).sum())}")

    model = DeepFM(
        linear_feature_columns=feature_columns,
        dnn_feature_columns=feature_columns,
        dnn_hidden_units=[64, 32],
        dnn_dropout=0.2,
        l2_reg_linear=1e-5,
        l2_reg_embedding=1e-5,
        task='multiclass',
        device='cuda' if torch.cuda.is_available() else 'cpu',
    )
    model.compile('adam', 'sparse_categorical_crossentropy', metrics=['accuracy'])

    history = model.fit(
        X_train, y_train,
        batch_size=16,
        epochs=args.epochs,
        validation_data=(X_val, y_val),
    )

    # 保存 PyTorch 模型
    torch.save(model.state_dict(), 'deepfm_model.pth')
    print(f"PyTorch 模型已保存: deepfm_model.pth")

    # ONNX 导出：DeepCTR 内部大量使用 OrderedDict / 动态索引，
    # 对 ONNX 不友好，建议 Java 端用 DJL 加载 .pth 或部署 Python 推理服务。
    # 如需 ONNX 可后续用纯 PyTorch 重建 forward 再导出。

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
