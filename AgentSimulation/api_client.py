import requests, os

class AgentApiClient:
    def __init__(self, base_url="http://localhost:8081"):
        self.base_url = base_url.rstrip("/"); self.session = requests.Session()
        self.session.headers.update({"Content-Type":"application/json","Accept":"application/json"})
    def _url(self, p): return f"{self.base_url}{p}"
    def _auth(self, t): return {"Authorization": f"Bearer {t}"}
    def _parse(self, r):
        try: p = r.json()
        except: raise AgentApiError(f"Invalid JSON: {r.text[:200]}")
        if not r.ok: raise AgentApiError(p.get("message",r.reason),p.get("code",r.status_code))
        if isinstance(p,dict) and not p.get("success",True): raise AgentApiError(p.get("message",""),p.get("code",0))
        return p.get("data",p) if isinstance(p,dict) else p
    def register(self, username, password, **kw):
        body = {"username":username,"password":password,"nickname":kw.get("nickname",username),"age":kw.get("age",0),"gender":kw.get("gender",0),"occupation":kw.get("occupation",""),"interestsJson":kw.get("interests_json","[]")}
        return self._parse(self.session.post(self._url("/api/agent/register"),json=body,timeout=30))
    def login(self, username, password):
        return self._parse(self.session.post(self._url("/api/agent/login"),json={"username":username,"password":password},timeout=30))
    def get_movies(self, page=1, size=20, keyword=""):
        return self._parse(self.session.get(self._url("/api/movies"),params={"page":page,"size":size,"keyword":keyword},timeout=30))
    def get_actors(self, page=1, size=20, keyword=""):
        return self._parse(self.session.get(self._url("/api/actors"),params={"page":page,"size":size,"keyword":keyword},timeout=30))
    def get_characters(self, page=1, size=20, keyword=""):
        return self._parse(self.session.get(self._url("/api/anime-characters"),params={"page":page,"size":size,"keyword":keyword},timeout=30))
    def submit_movie_review(self, token, movie_id, content):
        return self._parse(self.session.post(self._url(f"/api/agent/movies/{movie_id}/reviews"),headers=self._auth(token),json={"content":content},timeout=30))
    def submit_actor_review(self, token, actor_id, content):
        return self._parse(self.session.post(self._url(f"/api/agent/actors/{actor_id}/reviews"),headers=self._auth(token),json={"content":content},timeout=30))
    def submit_character_review(self, token, char_id, content):
        return self._parse(self.session.post(self._url(f"/api/agent/anime-characters/{char_id}/reviews"),headers=self._auth(token),json={"content":content},timeout=30))
    def favorite_movie(self, token, movie_id):
        return self._parse(self.session.post(self._url(f"/api/agent/movies/{movie_id}/favorite"),headers=self._auth(token),timeout=30))

class AgentApiError(Exception):
    """Raised when the API returns an error response."""

    def __init__(self, message: str, code: int = 0):
        super().__init__(message)
        self.code = code


class AgentApiClient:
    """Client for the Agent API (/api/agent/*) endpoints."""

    def __init__(self, base_url: str = "http://localhost:8081"):
        self.base_url = base_url.rstrip("/")
        self.session = requests.Session()
        self.session.headers.update({
            "Content-Type": "application/json",
            "Accept": "application/json",
        })

    def _url(self, path: str) -> str:
        return f"{self.base_url}{path}"

    def _auth_header(self, token: str) -> dict:
        return {"Authorization": f"Bearer {token}"}

    def _parse(self, response: requests.Response) -> dict:
        """Parse API response. Returns data field on success, raises on error."""
        try:
            payload = response.json()
        except ValueError:
            raise AgentApiError(f"Invalid JSON response: {response.text[:200]}")

        if not response.ok:
            msg = payload.get("message", response.reason)
            code = payload.get("code", response.status_code)
            raise AgentApiError(f"HTTP {response.status_code}: {msg}", code)

        if isinstance(payload, dict) and not payload.get("success", True):
            msg = payload.get("message", "Unknown error")
            code = payload.get("code", 0)
            raise AgentApiError(msg, code)

        # Return the data field or the whole payload
        if isinstance(payload, dict) and "data" in payload:
            return payload["data"]
        return payload

    # ---- Auth ----

    def register(self, username: str, password: str, nickname: str = "",
                 age: int = 0, gender: int = 0, occupation: str = "",
                 interests_json: str = "[]") -> dict:
        """Register a new agent. Returns {token, tokenType, expiresIn, agent}."""
        body = {
            "username": username,
            "password": password,
            "confirmPassword": password,
            "nickname": nickname or username,
            "age": age,
            "gender": gender,
            "occupation": occupation,
            "interestsJson": interests_json,
        }
        response = self.session.post(self._url("/api/agent/register"), json=body, timeout=30)
        return self._parse(response)

    def login(self, username: str, password: str) -> dict:
        """Login an agent. Returns {token, tokenType, expiresIn, agent}."""
        body = {"username": username, "password": password}
        response = self.session.post(self._url("/api/agent/login"), json=body, timeout=30)
        return self._parse(response)

    def get_me(self, token: str) -> dict:
        """Get current agent profile."""
        response = self.session.get(
            self._url("/api/agent/me"),
            headers=self._auth_header(token),
            timeout=30
        )
        return self._parse(response)

    def logout(self, token: str) -> None:
        """Logout agent."""
        response = self.session.post(
            self._url("/api/agent/logout"),
            headers=self._auth_header(token),
            timeout=30
        )
        self._parse(response)

    # ---- Browse Content ----

    def _paginated_get(self, path: str, page: int = 1, size: int = 20,
                       keyword: str = "") -> dict:
        """Helper: GET a paginated resource with optional keyword filter."""
        params: dict = {"page": page, "size": size}
        if keyword:
            params["keyword"] = keyword
        response = self.session.get(self._url(path), params=params, timeout=30)
        return self._parse(response)

    def get_movies(self, page: int = 1, size: int = 20, keyword: str = "") -> dict:
        """Get paginated movie list. Returns {items, total, page, size}."""
        return self._paginated_get("/api/movies", page, size, keyword)

    def get_actors(self, page: int = 1, size: int = 20, keyword: str = "") -> dict:
        """Get paginated actor list."""
        return self._paginated_get("/api/actors", page, size, keyword)

    def get_characters(self, page: int = 1, size: int = 20, keyword: str = "") -> dict:
        """Get paginated anime character list."""
        return self._paginated_get("/api/anime-characters", page, size, keyword)

    # ---- Reviews ----

    def submit_movie_review(self, token: str, movie_id: int, content: str) -> None:
        """Submit a movie review."""
        body = {"content": content}
        response = self.session.post(
            self._url(f"/api/agent/movies/{movie_id}/reviews"),
            headers=self._auth_header(token),
            json=body,
            timeout=30
        )
        return self._parse(response)

    # ---- Favorites ----

    def favorite_movie(self, token: str, movie_id: int) -> None:
        """Favorite a movie."""
        response = self.session.post(
            self._url(f"/api/agent/movies/{movie_id}/favorite"),
            headers=self._auth_header(token),
            timeout=30
        )
        return self._parse(response)

    def update_agent_profile(self, token: str, nickname: str = None,
                             age: int = None, gender: int = None,
                             occupation: str = None,
                             interests_json: str = None,
                             favorite_genres: str = None,
                             email: str = None,
                             disliked_genres: str = None) -> dict:
        """Update agent profile on the backend. Only non-None fields are sent."""
        body = {}
        if nickname is not None:
            body["nickname"] = nickname
        if age is not None:
            body["age"] = age
        if gender is not None:
            body["gender"] = gender
        if occupation is not None:
            body["occupation"] = occupation
        if interests_json is not None:
            body["interestsJson"] = interests_json
        if favorite_genres is not None:
            body["favoriteGenres"] = favorite_genres
        if email is not None:
            body["email"] = email
        if disliked_genres is not None:
            body["dislikedGenres"] = disliked_genres

        response = self.session.put(
            self._url("/api/agent/profile"),
            headers=self._auth_header(token),
            json=body,
            timeout=30
        )
        return self._parse(response)

    def clear_agent_reviews(self, token: str) -> dict:
        """Clear all reviews & favorites for the authenticated agent on the backend.
        Returns {movieReviews, actorReviews, characterReviews, favorites, total}."""
        response = self.session.delete(
            self._url("/api/agent/reviews"),
            headers=self._auth_header(token),
            timeout=30
        )
        return self._parse(response)

    def delete_user(self, token: str) -> None:
        """Delete the current user account and all associated data (cascade)."""
        response = self.session.delete(
            self._url("/api/users/me"),
            headers=self._auth_header(token),
            timeout=30
        )
        return self._parse(response)

    def close(self):
        """Close the HTTP session."""
        self.session.close()
