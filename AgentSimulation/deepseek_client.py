"""DeepSeek API client for generating natural-language movie/actor/character reviews."""

import os
import requests
import time
from typing import Optional


class DeepSeekClient:
    """Generates Chinese review comments using the DeepSeek chat API."""

    API_URL = "https://api.deepseek.com/v1/chat/completions"
    DEFAULT_MODEL = "deepseek-chat"

    def __init__(self, api_key: Optional[str] = None, model: Optional[str] = None):
        self.api_key = api_key or os.environ.get("DEEPSEEK_API_KEY", "")
        self.model = model or os.environ.get("DEEPSEEK_MODEL", self.DEFAULT_MODEL)
        self.max_retries = 3
        self.retry_delay = 2.0

    def is_available(self) -> bool:
        """Check if the API key is configured."""
        return bool(self.api_key)

    def generate_review(self, agent_persona: dict, target_type: str,
                        target_info: dict) -> str:
        """
        Generate a Chinese review comment matching the agent's persona.

        agent_persona: {username, nickname, age, gender, occupation, interests}
        target_type: "movie" | "actor" | "character"
        target_info: varies by type — {title, genre, language, type, director, summary}
                      or {name, introduction} for actors, {name, attributes, content} for characters
        """
        if not self.is_available():
            return self._fallback_review(target_type, target_info)

        system_prompt = self._build_system_prompt(agent_persona)
        user_prompt = self._build_user_prompt(target_type, target_info)

        for attempt in range(self.max_retries):
            try:
                response = requests.post(
                    self.API_URL,
                    headers={
                        "Authorization": f"Bearer {self.api_key}",
                        "Content-Type": "application/json",
                    },
                    json={
                        "model": self.model,
                        "messages": [
                            {"role": "system", "content": system_prompt},
                            {"role": "user", "content": user_prompt},
                        ],
                        "temperature": 0.8,
                        "max_tokens": 200,
                        "stream": False,
                    },
                    timeout=60,
                )
                if response.ok:
                    data = response.json()
                    try:
                        # 👈 1. 核心修复：正确从 API 响应格式中提取生成的评论文本
                        content = data["choices"][0]["message"]["content"]
                        
                        # 2. 清洗数据：去掉可能存在的多余引号、前后空格
                        content = content.strip('"').strip("'").strip()
                        if content:
                            return content
                    except (KeyError, IndexError) as parse_err:
                        print(f"[DeepSeek] 无法从响应中解析文本内容: {parse_err}, 完整响应: {data}")
                else:
                    print(f"[DeepSeek] API error (attempt {attempt+1}): {response.status_code} {response.text[:200]}")
            except (requests.RequestException, ValueError) as e:
                print(f"[DeepSeek] Request failed (attempt {attempt+1}): {e}")

            if attempt < self.max_retries - 1:
                time.sleep(self.retry_delay * (attempt + 1))

        return self._fallback_review(target_type, target_info)

    def _build_system_prompt(self, persona: dict) -> str:
        interests = persona.get("interests", [])
        if isinstance(interests, str):
            interests_str = interests
        else:
            interests_str = "、".join(interests) if interests else "电影"

        gender_map = {0: "保密", 1: "男", 2: "女"}
        gender_str = gender_map.get(persona.get("gender", 0), "保密")

        return (
            "你是一个真实的影视社区用户。你的回复必须完全像一个普通用户写的短评。\n"
            f"你的个人信息：年龄{persona.get('age', 25)}岁，{gender_str}，"
            f"职业{persona.get('occupation', '观众')}，"
            f"感兴趣的类型：{interests_str}。\n"
            "评论要求：\n"
            "- 20到80字\n"
            "- 口语化、自然，像真人写的\n"
            "- 不要用「这部作品」「该片」等书面语开头\n"
            "- 不要总结剧情\n"
            "- 不要解释你的想法\n"
            "- 直接输出评论内容，不要加引号或前缀\n"
            "- 评论要符合你的年龄和职业特征"
        )

    def _build_user_prompt(self, target_type: str, target_info: dict) -> str:
        type_names = {"movie": "影视", "actor": "演员", "character": "角色"}

        if target_type == "movie":
            desc = (
                f"名称：{target_info.get('title', '未知')}\n"
                f"类型：{target_info.get('genre', '')} / {target_info.get('type', '')}\n"
                f"语言：{target_info.get('language', '')}\n"
                f"导演：{target_info.get('director', '')}\n"
                f"简介：{target_info.get('summary', '')}"
            )
        elif target_type == "actor":
            desc = (
                f"名称：{target_info.get('name', '未知')}\n"
                f"简介：{target_info.get('introduction', target_info.get('bio', ''))}"
            )
        else:  # character
            desc = (
                f"名称：{target_info.get('name', '未知')}\n"
                f"来自：{target_info.get('from', target_info.get('attributes', ''))}\n"
                f"简介：{target_info.get('content', target_info.get('summary', ''))}"
            )

        return (
            f"请为以下{type_names.get(target_type, '内容')}写一条短评：\n\n{desc}\n\n"
            "直接输出你的评论（不要加任何前缀或解释）："
        )

    def _fallback_review(self, target_type: str, target_info: dict) -> str:
        """Generate a simple fallback review when the API is unavailable."""
        name = (
            target_info.get("title") or
            target_info.get("name") or
            "这个"
        )
        reviews = {
            "movie": [
                f"{name}真的很好看，推荐大家都去看看！",
                f"挺不错的{name}，节奏紧凑，值得一看。",
                f"{name}给了我很大惊喜，远超预期。",
                f"看完{name}感触很深，制作精良。",
                f"冲着口碑去看了{name}，确实没让人失望。",
            ],
            "actor": [
                f"{name}的演技一直很在线，这次也没让人失望。",
                f"很喜欢{name}的表演风格，自然又有张力。",
                f"{name}在这部作品里的表现可圈可点。",
            ],
            "character": [
                f"{name}这个角色塑造得很立体，很有魅力。",
                f"被{name}圈粉了，角色设定很吸引人。",
                f"{name}的人设很棒，期待后续发展。",
            ],
        }
        import random
        pool = reviews.get(target_type, reviews["movie"])
        return random.choice(pool)
