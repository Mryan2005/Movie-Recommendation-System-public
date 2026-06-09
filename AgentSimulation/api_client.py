#!/usr/bin/env python3
"""REST API client for the Java backend (PortalModule).

Wraps every endpoint the simulation needs:
  - Auth: register, login, get_me, logout
  - Catalog: get_movies, get_actors, get_characters
  - Reviews: submit_movie_review, submit_actor_review, submit_character_review
  - Favorites: favorite_movie
"""

from __future__ import annotations

from typing import Any, Optional
import requests


class AgentApiError(Exception):
    """Raised when the backend returns a non-success response."""

    def __init__(self, message: str, status_code: int = 0, response_data: Any = None):
        super().__init__(message)
        self.status_code = status_code
        self.response_data = response_data


class AgentApiClient:
    """HTTP client for the Java REST API.

    Usage:
        client = AgentApiClient("http://localhost:8081")
        auth = client.register("agent_01", "pass123", "agent_01@example.com")
        client.login("agent_01", "pass123")
        movies = client.get_movies(1, 20)
    """

    def __init__(self, base_url: str = "http://localhost:8081", timeout: int = 30):
        self.base_url = base_url.rstrip("/")
        self.timeout = timeout
        self.session = requests.Session()
        # Common headers sent with every request
        self.session.headers.update({
            "Content-Type": "application/json",
            "Accept": "application/json",
        })

    # ── Auth ──────────────────────────────────────────────────────────

    def register(self, username: str, password: str, email: str,
                 nickname: str = "", confirm_password: Optional[str] = None) -> dict[str, Any]:
        """Register a new user.

        Returns the AuthResponse dict on success.
        """
        payload = {
            "username": username,
            "password": password,
            "confirmPassword": confirm_password or password,
            "email": email,
            "nickname": nickname or username,
        }
        return self._post("/api/auth/register", payload)

    def login(self, username: str, password: str) -> dict[str, Any]:
        """Authenticate and store the JWT token for subsequent requests.

        Returns the AuthResponse dict.
        """
        payload = {"account": username, "password": password, "remember": True}
        data = self._post("/api/auth/login", payload)
        # Store the token on the session
        token = data.get("token", "")
        if token:
            self.session.headers.update({"Authorization": f"Bearer {token}"})
        return data

    def get_me(self) -> dict[str, Any]:
        """Fetch the currently-authenticated user profile."""
        return self._get("/api/auth/me")

    def logout(self) -> dict[str, Any]:
        """Log out the current session."""
        result = self._post("/api/auth/logout", None)
        self.session.headers.pop("Authorization", None)
        return result

    # ── Catalog ───────────────────────────────────────────────────────

    def get_movies(self, page: int = 1, size: int = 20,
                   keyword: Optional[str] = None,
                   genre: Optional[str] = None,
                   language: Optional[str] = None,
                   main_type: Optional[str] = None,
                   release_year: Optional[str] = None) -> list[dict[str, Any]]:
        """Fetch a paginated list of movies.

        Returns the ``items`` list from the PageResponse envelope.
        """
        params: dict[str, Any] = {"page": page, "size": size}
        if keyword:
            params["keyword"] = keyword
        if genre:
            params["genre"] = genre
        if language:
            params["language"] = language
        if main_type:
            params["mainType"] = main_type
        if release_year:
            params["releaseYear"] = release_year
        data = self._get("/api/movies", params=params)
        # PageResponse envelope: { "items": [...], "total": ..., "page": ..., "size": ... }
        if isinstance(data, dict):
            return data.get("items") or []
        return data if isinstance(data, list) else []

    def get_actors(self, page: int = 1, size: int = 20,
                   keyword: Optional[str] = None) -> list[dict[str, Any]]:
        """Fetch a paginated list of actors."""
        params: dict[str, Any] = {"page": page, "size": size}
        if keyword:
            params["keyword"] = keyword
        data = self._get("/api/actors", params=params)
        if isinstance(data, dict):
            return data.get("items") or []
        return data if isinstance(data, list) else []

    def get_characters(self, page: int = 1, size: int = 20,
                       keyword: Optional[str] = None) -> list[dict[str, Any]]:
        """Fetch a paginated list of anime characters."""
        params: dict[str, Any] = {"page": page, "size": size}
        if keyword:
            params["keyword"] = keyword
        data = self._get("/api/anime-characters", params=params)
        if isinstance(data, dict):
            return data.get("items") or []
        return data if isinstance(data, list) else []

    # ── Reviews (ratings) ─────────────────────────────────────────────

    def submit_movie_review(self, movie_id: int, rating: int,
                            rationale: str) -> dict[str, Any]:
        """Submit a movie rating/review.

        Note: the Java backend does not currently expose a REST endpoint for
        ratings, so this method may raise an AgentApiError (404). The caller
        should handle that gracefully and fall back to local-only recording.
        """
        payload = {"rating": rating, "rationale": rationale}
        return self._post(f"/api/users/me/ratings/movies/{movie_id}", payload)

    def submit_actor_review(self, actor_id: int, rating: int,
                            rationale: str) -> dict[str, Any]:
        """Submit an actor rating/review."""
        payload = {"rating": rating, "rationale": rationale}
        return self._post(f"/api/users/me/ratings/actors/{actor_id}", payload)

    def submit_character_review(self, character_id: int, rating: int,
                                rationale: str) -> dict[str, Any]:
        """Submit an anime character rating/review."""
        payload = {"rating": rating, "rationale": rationale}
        return self._post(f"/api/users/me/ratings/characters/{character_id}", payload)

    # ── Favorites ─────────────────────────────────────────────────────

    def favorite_movie(self, token: str, movie_ids: list[int]) -> dict[str, Any]:
        """Update the authenticated user's favorite movies list.

        Replaces the entire set of favorites with the given ids.
        """
        return self._put(
            "/api/users/me/favorites/movies",
            {"ids": movie_ids},
            token=token,
        )

    def favorite_actor(self, token: str, actor_ids: list[int]) -> dict[str, Any]:
        """Update the authenticated user's favorite actors list."""
        return self._put(
            "/api/users/me/favorites/actors",
            {"ids": actor_ids},
            token=token,
        )

    def favorite_character(self, token: str, character_ids: list[int]) -> dict[str, Any]:
        """Update the authenticated user's favorite anime characters list."""
        return self._put(
            "/api/users/me/favorites/anime-characters",
            {"ids": character_ids},
            token=token,
        )

    # ── Generic HTTP helpers ──────────────────────────────────────────

    def _request(self, method: str, path: str,
                 json_data: Any = None,
                 params: Optional[dict[str, Any]] = None,
                 token: Optional[str] = None) -> Any:
        """Execute an HTTP request and unwrap the ApiResponse envelope.

        API response shape:
            { "success": bool, "code": int, "message": str, "data": T }
        """
        url = self.base_url + path
        headers = {}
        if token:
            headers["Authorization"] = f"Bearer {token}"

        try:
            resp = self.session.request(
                method=method,
                url=url,
                json=json_data if method in ("POST", "PUT", "PATCH") else None,
                params=params,
                headers=headers or None,
                timeout=self.timeout,
            )
        except requests.ConnectionError as exc:
            raise AgentApiError(
                f"Cannot connect to {url}: {exc}", status_code=0
            ) from exc
        except requests.Timeout as exc:
            raise AgentApiError(
                f"Request timed out after {self.timeout}s: {url}", status_code=0
            ) from exc

        # Try to decode JSON regardless of status code
        try:
            body = resp.json()
        except ValueError:
            body = {}

        # Check the API-level success flag
        api_ok = body.get("success", resp.ok)
        if not api_ok:
            msg = body.get("message", resp.reason or "Unknown API error")
            raise AgentApiError(msg, status_code=resp.status_code, response_data=body)

        return body.get("data", body)

    def _get(self, path: str, params: Optional[dict[str, Any]] = None,
             token: Optional[str] = None) -> Any:
        return self._request("GET", path, params=params, token=token)

    def _post(self, path: str, json_data: Any = None,
              token: Optional[str] = None) -> Any:
        return self._request("POST", path, json_data=json_data, token=token)

    def _put(self, path: str, json_data: Any = None,
             token: Optional[str] = None) -> Any:
        return self._request("PUT", path, json_data=json_data, token=token)
