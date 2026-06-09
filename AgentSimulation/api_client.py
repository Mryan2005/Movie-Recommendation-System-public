import requests, os
class AgentApiError(Exception): pass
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
