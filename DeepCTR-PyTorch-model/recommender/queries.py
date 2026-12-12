"""Read only the movie and user fields required by the recommender."""

from contextlib import closing
from sqlite3 import Connection as SQLiteConnection

import pandas as pd

ELIGIBLE = "u.use_for_recommendation = TRUE AND u.isDeleted = FALSE"

USERS = f"""
    SELECT u.id AS user_id, u.favorite_genres AS user_favorite_genres,
           u.disliked_genres AS user_disliked_genres,
           (SELECT COUNT(DISTINCT actor_id) FROM UserFavoriteActor
            WHERE user_id = u.id) AS user_fav_actor_count,
           (SELECT COUNT(DISTINCT anime_character_id) FROM UserFavoriteAnimeCharacter
            WHERE user_id = u.id) AS user_fav_role_count
    FROM `User` u
    WHERE {ELIGIBLE}
    ORDER BY u.id
"""

MOVIES = """
    SELECT id AS movie_id, genre, main_type, language, director, country_region,
           runtime, movie_tags
    FROM Movie
    ORDER BY id
"""

# Blocked rows and favorites still exclude a pair from cold-start sampling.
# Their NULL ratings contribute to neither the label nor the comment statistics.
INTERACTIONS = f"""
    SELECT p.user_id, p.movie_id, ROUND(AVG(p.rating), 1) AS label,
           COALESCE(SUM(CASE WHEN p.is_comment THEN p.rating END), 0) AS rating_sum,
           COUNT(CASE WHEN p.is_comment THEN p.rating END) AS comment_count,
           MAX(p.is_favorite) AS is_favorite
    FROM (
        SELECT user_id, movie_id, CASE WHEN isBlocked = FALSE THEN rating END AS rating,
               0 AS is_comment, 0 AS is_favorite
        FROM UserRateMovie
        UNION ALL
        SELECT user_id, movie_id, CASE WHEN is_blocked = FALSE THEN rating END, 1, 0
        FROM movie_comment
        UNION ALL
        SELECT user_id, movie_id, NULL, 0, 1 FROM UserFavoriteMovie
    ) p
    JOIN `User` u ON u.id = p.user_id
    JOIN Movie m ON m.id = p.movie_id
    WHERE {ELIGIBLE}
    GROUP BY p.user_id, p.movie_id
    ORDER BY p.user_id, p.movie_id
"""

EMOTIONS = f"""
    SELECT c.user_id, c.movie_id, t.emotion_category, t.sentiment
    FROM movie_comment c
    JOIN CommentEmotionTag t ON t.comment_id = c.id AND t.comment_type = 'movie'
    JOIN `User` u ON u.id = c.user_id
    WHERE c.is_blocked = FALSE AND {ELIGIBLE}
"""

ACTOR_MATCH = f"""
    SELECT COUNT(DISTINCT a.actor_id) AS matches
    FROM UserFavoriteActor a
    JOIN MovieAndActor m ON m.actor_id = a.actor_id
    JOIN `User` u ON u.id = a.user_id
    WHERE {ELIGIBLE} AND a.user_id = %s AND m.movie_id = %s
"""


def read_frame(conn, sql: str, params: tuple = ()) -> pd.DataFrame:
    """Read a DB-API result with its column names even when it has no rows."""
    if params and isinstance(conn, SQLiteConnection):
        sql = sql.replace("%s", "?")
    with closing(conn.cursor()) as cursor:
        cursor.execute(sql, params)
        return pd.DataFrame.from_records(
            cursor.fetchall(),
            columns=[field[0] for field in cursor.description],
            coerce_float=True,
        )
