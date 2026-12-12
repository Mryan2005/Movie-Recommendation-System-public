"""Exercise the training queries on isolated, synthetic recommendation data."""

import sqlite3
from contextlib import closing

import numpy as np
import pandas as pd
import pytest

from recommender.data import (
    build_splits,
    compute_genre_dislike_match,
    compute_genre_match,
    export_actor_match,
)
from recommender.features import DENSE_COLUMNS, SPARSE_COLUMNS


@pytest.fixture
def db():
    """No production database or application credentials are needed."""
    with closing(sqlite3.connect(":memory:")) as conn:
        conn.executescript("""
            CREATE TABLE User (id INTEGER PRIMARY KEY, favorite_genres, disliked_genres,
                               use_for_recommendation DEFAULT 1, isDeleted DEFAULT 0);
            CREATE TABLE Movie (id INTEGER PRIMARY KEY, genre, main_type, language,
                                director, country_region, runtime, movie_tags);
            CREATE TABLE UserFavoriteActor (user_id, actor_id);
            CREATE TABLE UserFavoriteAnimeCharacter (user_id, anime_character_id);
            CREATE TABLE UserFavoriteMovie (user_id, movie_id);
            CREATE TABLE UserRateMovie (user_id, movie_id, rating, isBlocked);
            CREATE TABLE movie_comment (id INTEGER PRIMARY KEY, user_id, movie_id,
                                        rating, is_blocked);
            CREATE TABLE CommentEmotionTag (comment_id, comment_type, emotion_category,
                                            sentiment);
            CREATE TABLE MovieAndActor (movie_id, actor_id);

            INSERT INTO User VALUES
                (1, ' 动作/喜剧,喜剧、 ，科幻 ', ' 战争、动作，动作 ', 1, 0),
                (4, NULL, NULL, 1, 0), (7, NULL, NULL, 0, 0), (8, NULL, NULL, 1, 1);
            INSERT INTO Movie (id, genre) VALUES
                (10, '动作，喜剧 、动作/ 战争'), (25, NULL), (30, NULL),
                (41, NULL), (55, NULL), (60, NULL), (70, NULL), (80, NULL);
        """)
        yield conn


def test_eligibility_pair_mean_and_sampling_exclusions(db):
    db.executescript("""
        INSERT INTO UserRateMovie VALUES (1, 10, 4, 0), (1, 25, 1, 1), (8, 30, 1, 0);
        INSERT INTO movie_comment VALUES
            (1, 1, 10, 5, 0), (2, 1, 10, 5, 0), (3, 1, 10, 1, 1),
            (4, 1, 30, 1, 1), (5, 7, 10, 1, 0), (6, 8, 10, 1, 0);
        INSERT INTO UserFavoriteMovie VALUES (1, 41), (7, 41), (8, 41);
        INSERT INTO UserFavoriteActor VALUES (1, 2), (1, 3);
        INSERT INTO MovieAndActor VALUES (10, 3), (10, 4);
        INSERT INTO UserFavoriteAnimeCharacter VALUES (1, 1), (1, 2), (1, 3);
    """)
    train, val = build_splits(db)
    assert val.empty
    assert set(train) == {*SPARSE_COLUMNS, *DENSE_COLUMNS, "label", "is_unrated"}
    assert not train.isna().any().any()
    assert train.label.dtype == np.float32
    assert train.user_id.unique().tolist() == [1, 4]
    rated = train.loc[~train.is_unrated].squeeze()
    assert rated.label == pytest.approx(4.7)
    assert (rated.user_avg_rating, rated.movie_avg_rating) == (3, 3)
    assert (rated.user_comment_count, rated.movie_comment_count) == (0, 0)
    assert (rated.user_fav_actor_count, rated.user_fav_role_count) == (2, 3)
    assert (rated.user_fav_movie_count, export_actor_match(db, 1, 10)) == (1, 1)
    assert (rated.genre_match_score, rated.genre_dislike_match_score) == (2, -2)
    assert train[train.is_unrated].label.eq(3).all()
    assert train[train.user_id == 1].movie_id.tolist() == [10, 55, 60, 70, 80]
    cold = train[train.user_id == 4].set_index("movie_id")
    assert len(cold) == 8
    assert cold.loc[10, "movie_avg_rating"] == 5
    assert cold.loc[10, "movie_comment_count"] == 2
    assert cold.loc[41, "movie_fav_count"] == 1
    assert cold.loc[41, "user_top_emotion_tag"] == "unknown"
    assert cold.loc[41, "user_sentiment"] == "neutral"
    assert cold.loc[41, "runtime"] == 90


def test_emotion_modes_and_comments_leave_out_entire_pair(db):
    db.executescript("""
        INSERT INTO movie_comment VALUES (1, 1, 10, 5, 0), (2, 1, 10, 3, 0),
            (3, 1, 25, 2, 0), (4, 1, 30, 1, 0), (5, 1, 41, 3, 1), (6, 4, 10, 2, 0);
        INSERT INTO CommentEmotionTag VALUES
            (1, 'movie', 'b', 'positive'), (2, 'movie', 'b', 'positive'),
            (3, 'movie', 'a', 'negative'), (4, 'movie', 'c', 'positive'),
            (4, 'movie', 'c', NULL), (5, 'movie', 'x', 'negative'),
            (1, 'character', 'x', 'negative');
    """)
    train, val = build_splits(db, validation_fraction=0)
    assert val.empty
    pairs = train.set_index(["user_id", "movie_id"])
    first = pairs.loc[1, 10]
    assert (first.user_comment_count, first.user_avg_rating) == (2, 1.5)
    assert (first.movie_comment_count, first.movie_avg_rating) == (1, 2)
    assert first.user_emotion_tag_count == 3
    assert (first.user_top_emotion_tag, first.user_sentiment) == ("c", "negative")
    assert pairs.loc[(1, 25), "user_top_emotion_tag"] == "b"
    assert pairs.loc[(1, 55), "user_emotion_tag_count"] == 5
    assert pairs.loc[(1, 55), "user_top_emotion_tag"] == "b"
    assert pairs.loc[(1, 55), "user_sentiment"] == "positive"
    assert pairs.loc[(4, 10), "user_top_emotion_tag"] == "unknown"


def test_validation_changes_cannot_affect_features(db):
    db.executescript("""
        INSERT INTO movie_comment VALUES (1, 1, 10, 5, 0), (2, 1, 25, 4, 0),
            (3, 4, 10, 3, 0), (4, 4, 25, 2, 0);
        INSERT INTO CommentEmotionTag
            SELECT id, 'movie', 'initial', 'positive' FROM movie_comment;
    """)
    train, val = build_splits(db, seed=9, unrated_per_user=2)
    assert len(val) == 1 and not val.is_unrated.any()
    assert train[train.is_unrated].groupby("user_id").size().tolist() == [2, 2]
    assert not pd.concat([train, val]).duplicated(["user_id", "movie_id"]).any()
    for split in train, val:
        assert split.set_index(["user_id", "movie_id"]).index.is_monotonic_increasing
    pair = tuple(val.loc[0, ["user_id", "movie_id"]].astype(int).tolist())
    db.execute("UPDATE movie_comment SET rating=1 WHERE user_id=? AND movie_id=?", pair)
    db.execute(
        """
        UPDATE CommentEmotionTag SET sentiment='negative', emotion_category='changed'
        WHERE comment_id IN (
            SELECT id FROM movie_comment WHERE user_id=? AND movie_id=?
        )
    """,
        pair,
    )
    again, changed = build_splits(db, seed=9, unrated_per_user=2)
    pd.testing.assert_frame_equal(train, again)
    pd.testing.assert_frame_equal(val.drop(columns="label"), changed.drop(columns="label"))
    assert changed.label.item() == 1 and val.label.item() != 1
    only_real, same_val = build_splits(db, seed=9, unrated_per_user=0)
    assert not only_real.is_unrated.any()
    pd.testing.assert_frame_equal(changed, same_val)


def test_no_eligible_ratings_and_invalid_options(db):
    db.execute("INSERT INTO UserRateMovie VALUES (7, 10, 4, 0)")
    with pytest.raises(ValueError, match="真实评分"):
        build_splits(db)
    with pytest.raises(ValueError, match="unrated_per_user"):
        build_splits(db, unrated_per_user=-1)
    with pytest.raises(ValueError, match="validation_fraction"):
        build_splits(db, validation_fraction=1)


def test_genre_helpers_ignore_spaces_duplicates_and_empty_values():
    assert compute_genre_match("喜剧/推理， 日常,喜剧 ", "喜剧、日常") == 2
    assert compute_genre_dislike_match("喜剧、喜剧 ", "喜剧、日常") == -1
    assert compute_genre_match("", None) == 0


def test_exhausted_catalog_and_missing_fields(db):
    db.executescript("""
        UPDATE User SET favorite_genres = NULL, disliked_genres = NULL;
        UPDATE Movie SET genre = NULL;
        INSERT INTO UserFavoriteMovie
            SELECT 1, id FROM Movie UNION ALL SELECT 4, id FROM Movie;
        INSERT INTO movie_comment VALUES (1, 1, 10, 4, 0), (2, 4, 10, 2, 0);
        INSERT INTO CommentEmotionTag VALUES (1, 'movie', 'x', NULL);
    """)
    train, valid = build_splits(db, unrated_per_user=500)
    assert len(train) == len(valid) == 1
    assert train.movie_fav_count.item() == 2
    assert valid.movie_comment_count.item() == 1
    assert valid.movie_avg_rating.item() == train.label.item()
    for frame in (train, valid):
        assert not frame.is_unrated.item()
        assert frame.user_sentiment.item() == "neutral"
        assert frame.genre_match_score.item() == 0
        assert frame.genre_dislike_match_score.item() == 0
        assert not frame.isna().any().any()
