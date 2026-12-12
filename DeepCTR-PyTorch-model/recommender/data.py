"""Build deterministic, pair-disjoint recommendation data from a DB snapshot."""

import math
import re

import numpy as np
import pandas as pd

from . import queries
from .features import DEFAULTS, DENSE_COLUMNS, SPARSE_COLUMNS

PAIR = ["user_id", "movie_id"]
GENRE_SEPARATOR = r"[/,、，]"


def export_actor_match(conn, user_id: int, movie_id: int) -> int:
    """Count the user's favorite actors appearing in the film."""
    matches = queries.read_frame(conn, queries.ACTOR_MATCH, (user_id, movie_id))
    return int(matches.iat[0, 0])


def _genres(value: str | None) -> set[str]:
    if pd.isna(value):
        return set()
    return {part.strip() for part in re.split(GENRE_SEPARATOR, value)} - {""}


def compute_genre_match(user_fav_genres, movie_genre) -> int:
    """Count distinct genres shared by a user preference and a movie."""
    return len(_genres(user_fav_genres) & _genres(movie_genre))


def compute_genre_dislike_match(user_disliked_genres, movie_genre) -> int:
    """Penalize each distinct disliked genre once."""
    return -compute_genre_match(user_disliked_genres, movie_genre)


def _tokens(frame: pd.DataFrame, key: str, column: str) -> pd.DataFrame:
    """Tokenize once per entity, before joining genres to sample pairs."""
    values = frame.set_index(key)[column].astype("string").dropna()
    tokens = values.str.split(GENRE_SEPARATOR).explode().str.strip()
    return tokens[tokens.ne("")].rename("token").reset_index().drop_duplicates()


def _add_genre_scores(samples, users, movies) -> None:
    movie_tokens = _tokens(movies, "movie_id", "genre")
    candidates = samples[PAIR].merge(movie_tokens, on="movie_id")
    sample_index = pd.MultiIndex.from_frame(samples[PAIR])
    for preference, feature, sign in (
        ("user_favorite_genres", "genre_match_score", 1),
        ("user_disliked_genres", "genre_dislike_match_score", -1),
    ):
        preferences = _tokens(users, "user_id", preference)
        hits = candidates.merge(preferences, on=["user_id", "token"])
        counts = hits.groupby(PAIR, sort=False).size()
        samples[feature] = sign * counts.reindex(sample_index, fill_value=0).to_numpy()


def _sample_unrated(users, movies, interactions, limit, rng) -> pd.DataFrame:
    """Sample ranks in each user's free slots without enumerating all films.

    In sorted catalog positions [1, 3, 4], the excluded slots start after
    [1, 2, 2] free slots. A binary search counts how many to skip at each
    sampled rank. Work scales with recorded interactions and requested samples.
    """
    user_ids = users["user_id"].to_numpy()
    movie_ids = movies["movie_id"].to_numpy()
    if not limit:
        return interactions[PAIR].iloc[:0]
    occupied = np.searchsorted(movie_ids, interactions["movie_id"])
    group_sizes = interactions.groupby("user_id").size().reindex(user_ids, fill_value=0)
    sizes = np.minimum(len(movie_ids) - group_sizes.to_numpy(), limit)
    positions = np.empty(sizes.sum(), dtype=np.int64)
    start = offset = 0
    # One independent draw per user. Both queries are ordered by primary keys.
    for occupied_count, size in zip(group_sizes, sizes, strict=True):
        if size:
            excluded = occupied[start : start + occupied_count]
            available = len(movie_ids) - occupied_count
            ranks = rng.choice(available, size=size, replace=False)
            gaps = excluded - np.arange(occupied_count)
            skips = np.searchsorted(gaps, ranks, side="right")
            positions[offset : offset + size] = ranks + skips
            offset += size
        start += occupied_count
    return pd.DataFrame({"user_id": np.repeat(user_ids, sizes), "movie_id": movie_ids[positions]})


def _add_comment_stats(samples: pd.DataFrame) -> None:
    """Aggregate train comments only, excluding all comments on the current pair."""
    history = samples[["rating_sum", "comment_count"]].copy()
    history.loc[samples["validation"]] = 0
    for entity in ("user", "movie"):
        totals = history.groupby(samples[f"{entity}_id"], sort=False).transform("sum")
        others = totals - history
        counts = others["comment_count"]
        samples[f"{entity}_comment_count"] = counts
        averages = others["rating_sum"] / counts.where(counts > 0)
        samples[f"{entity}_avg_rating"] = averages


def _history_mode(samples, tags, column) -> pd.Series:
    """Return the user's modal value after excluding this pair's tags.

    Only values present on the pair can lose votes. Compare their remaining
    counts with the first unaffected value in the user's frequency ranking.
    This avoids expanding every sample into the user's entire tag history.
    """
    by_pair = tags.groupby(["sample", "user_id", column], sort=False).size()
    totals = by_pair.groupby(["user_id", column]).sum().rename("votes").reset_index()
    totals = totals.sort_values(["votes", column], ascending=[False, True])
    totals["rank"] = totals.groupby("user_id").cumcount()
    top = totals[totals["rank"] == 0].set_index("user_id")[column]
    result = samples["user_id"].map(top)
    if by_pair.empty:
        return result

    affected = by_pair.rename("own").reset_index().merge(totals, on=["user_id", column])
    affected["votes"] -= affected["own"]
    affected = affected.sort_values("rank")
    # The length of the contiguous prefix 0,1,... is the first missing rank.
    affected["prefix"] = affected["rank"].eq(affected.groupby("sample").cumcount())
    first_gap = affected.groupby(["sample", "user_id"])["prefix"].sum()
    unaffected = first_gap.rename("rank").reset_index().merge(totals, on=["user_id", "rank"])
    winners = (
        pd.concat([affected, unaffected])
        .sort_values(["votes", column], ascending=[False, True])
        .drop_duplicates("sample")
        .set_index("sample")
    )
    result.loc[winners.index] = winners[column].where(winners["votes"] > 0)
    return result


def _add_emotions(samples, emotions) -> None:
    train = samples.loc[~samples["validation"] & ~samples["is_unrated"], PAIR]
    tags = train.rename_axis("sample").reset_index().merge(emotions, on=PAIR)
    totals = tags.groupby("user_id").size()
    own = tags.groupby("sample").size()
    samples["user_emotion_tag_count"] = totals.reindex(
        samples["user_id"], fill_value=0
    ).to_numpy() - own.reindex(samples.index, fill_value=0)
    samples["user_top_emotion_tag"] = _history_mode(samples, tags, "emotion_category")
    samples["user_sentiment"] = _history_mode(samples, tags, "sentiment")


def build_splits(
    conn,
    *,
    seed: int = 42,
    unrated_per_user: int = 10,
    validation_fraction: float = 0.2,
) -> tuple[pd.DataFrame, pd.DataFrame]:
    """Split real pairs first, then build features from training history only.

    A lone real pair stays in training. A zero validation fraction disables
    holdout. Unrated samples are synthetic training targets and never history.
    """
    if not 0 <= validation_fraction < 1:
        raise ValueError("validation_fraction 必须在 [0, 1) 内")
    if not isinstance(unrated_per_user, int) or unrated_per_user < 0:
        raise ValueError("unrated_per_user 必须为非负整数")

    interactions = queries.read_frame(conn, queries.INTERACTIONS)
    rated = interactions.dropna(subset=["label"]).drop(columns="is_favorite")
    if rated.empty:
        raise ValueError("没有可用于训练的真实评分")
    rng = np.random.default_rng(seed)
    holdout = min(len(rated) - 1, math.ceil(len(rated) * validation_fraction))
    rated["validation"] = rng.permutation(len(rated)) < holdout
    rated["is_unrated"] = False
    users = queries.read_frame(conn, queries.USERS)
    movies = queries.read_frame(conn, queries.MOVIES)
    unrated = _sample_unrated(users, movies, interactions, unrated_per_user, rng).assign(
        label=3.0, is_unrated=True, validation=False, rating_sum=0, comment_count=0
    )
    samples = pd.concat([rated, unrated], ignore_index=True)
    samples = samples.sort_values(PAIR, ignore_index=True)

    samples = samples.merge(users, on="user_id", validate="many_to_one")
    samples = samples.merge(movies, on="movie_id", validate="many_to_one")
    for key, feature in (("user_id", "user_fav_movie_count"), ("movie_id", "movie_fav_count")):
        counts = interactions.groupby(key)["is_favorite"].sum()
        samples[feature] = counts.reindex(samples[key], fill_value=0).to_numpy()
    _add_comment_stats(samples)
    _add_emotions(samples, queries.read_frame(conn, queries.EMOTIONS))
    _add_genre_scores(samples, users, movies)

    columns = [*SPARSE_COLUMNS, *DENSE_COLUMNS, "label", "is_unrated"]
    samples["runtime"] = pd.to_numeric(samples["runtime"], errors="coerce")
    result = samples[columns].fillna(DEFAULTS)
    result["label"] = result["label"].astype(np.float32)
    validation = samples["validation"]
    train = result.loc[~validation].reset_index(drop=True)
    return train, result.loc[validation].reset_index(drop=True)
