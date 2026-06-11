"""
影视标签体系生成脚本
====================
使用 DeepSeek API（thinking 模式）根据电影简介（synopsis）提取标签，
存储到 Movie.movie_tags 字段。

标签体系包含 5 个维度：
- 题材（Genre）
- 主题（Theme）
- 世界观（World）
- 冲突（Conflict）
- 角色关系（Relationship）

用法：
  # 首次全量生成（跳过已有标签的电影）
  python generate_movie_tags.py

  # 全量重跑（覆盖所有已有标签）
  python generate_movie_tags.py --rerun all

  # 只重跑失败的（movie_tags 为空的）
  python generate_movie_tags.py --rerun failed

  # 重跑指定 ID
  python generate_movie_tags.py --rerun ids --ids 1,5,100

  # 断点续跑（从指定 ID 开始）
  python generate_movie_tags.py --start 500

  # 限制数量测试
  python generate_movie_tags.py --limit 10 --dry-run
"""

import os
import sys
import time
import argparse
from typing import Optional, List
import requests
import pymysql

# ============================================================
# 配置
# ============================================================

DB_CONFIG = {
    'host': os.getenv('DB_HOST', 'localhost'),
    'port': int(os.getenv('DB_PORT', '3306')),
    'user': os.getenv('DB_USER', os.getenv('SPRING_DATASOURCE_USERNAME', '')),
    'password': os.getenv('DB_PASSWORD', os.getenv('SPRING_DATASOURCE_PASSWORD', '')),
    'database': os.getenv('DB_NAME', 'movie_demo'),
    'charset': 'utf8mb4',
}

# DeepSeek API 配置
DEEPSEEK_API_KEY = os.environ.get("DEEPSEEK_API_KEY", "")
DEEPSEEK_API_URL = "https://api.deepseek.com/v1/chat/completions"
DEEPSEEK_MODEL = "deepseek-v4-flash"  # 用户指定模型

# ============================================================
# Prompt 模板
# ============================================================

SYSTEM_PROMPT = """你是一个专业的影视内容分析助手。你的任务是根据电影简介，为电影打上结构化的标签。

你需要从以下 5 个维度提取标签，每个标签用逗号分隔，每个维度最多选 5 个最贴切的标签。如果某个维度没有匹配的标签，输出"无"。

【题材（Genre）】可选标签：
动作,冒险,奇幻,科幻,悬疑,推理,恐怖,惊悚,战争,历史,
犯罪,校园,青春,职场,日常,音乐,体育,浪漫,喜剧,治愈

【主题（Theme）】可选标签：
成长,友情,亲情,爱情,梦想,奋斗,责任,牺牲,救赎,复仇,
生存,命运,自由,信念,正义,人性,孤独,背叛,宽恕,阶级冲突

【世界观（World）】可选标签：
现代都市,近未来,未来科技,赛博朋克,蒸汽朋克,异世界,
魔法世界,修仙世界,神话世界,末日废土,灾难世界,
星际文明,古代王朝,架空历史,平行世界,超自然社会,
地下世界,虚拟世界

【冲突（Conflict）】可选标签：
人与人,人与社会,人与命运,人与自我,人与自然,
人与怪物,人与科技,权力斗争,国家战争,家族斗争,
生存竞争,理念冲突

【角色关系（Relationship）】可选标签：
友情,亲情,爱情,伙伴,团队,师徒,宿敌,兄弟姐妹,
青梅竹马,家族,主仆,上下级

输出格式要求（严格遵守）：
- 每行一个维度，格式为：维度名: 标签1,标签2,标签3
- 不要输出任何其他内容，不要解释
- 示例：
题材: 悬疑,推理,犯罪
主题: 正义,复仇,人性,生存
世界观: 现代都市
冲突: 人与人,人与自我,权力斗争
角色关系: 宿敌,伙伴"""


def build_user_prompt(title: str, synopsis: str) -> str:
    return f"""请为以下电影提取标签：

电影名称：{title}
电影简介：{synopsis}

请严格按照输出格式，从 5 个维度输出标签："""


# ============================================================
# 标签解析
# ============================================================

def parse_tags_response(raw_response: str) -> str:
    """
    将 API 返回的文本解析为存储格式的逗号分隔字符串。
    输入示例：
      题材: 悬疑,推理,犯罪
      主题: 正义,复仇,人性
      ...
    输出示例：
      悬疑,推理,犯罪,正义,复仇,人性,...
    """
    all_tags = []
    for line in raw_response.strip().split("\n"):
        line = line.strip()
        if not line:
            continue
        # 移除维度前缀 "题材: " 等
        if ":" in line or "：" in line:
            # 统一冒号
            line = line.replace("：", ":")
            parts = line.split(":", 1)
            if len(parts) == 2:
                tags_part = parts[1].strip()
            else:
                tags_part = line
        else:
            tags_part = line

        # 跳过 "无"
        if tags_part == "无" or tags_part == "无。" or not tags_part:
            continue

        # 拆分标签
        for tag in tags_part.split(","):
            tag = tag.strip().rstrip("。").strip()
            if tag and tag != "无":
                all_tags.append(tag)

    # 去重（保持顺序）
    seen = set()
    unique_tags = []
    for tag in all_tags:
        if tag not in seen:
            seen.add(tag)
            unique_tags.append(tag)

    return ",".join(unique_tags)


# ============================================================
# DeepSeek API 调用
# ============================================================

def call_deepseek_tagging(title: str, synopsis: str, max_retries: int = 3) -> Optional[str]:
    """
    调用 DeepSeek API 生成标签。
    返回原始响应文本，失败返回 None。
    """
    user_prompt = build_user_prompt(title, synopsis)

    payload = {
        "model": DEEPSEEK_MODEL,
        "messages": [
            {"role": "system", "content": SYSTEM_PROMPT},
            {"role": "user", "content": user_prompt},
        ],
        "temperature": 0.3,
        "max_tokens": 512,
        "stream": False,
        "thinking": {"type": "disabled"},  # 关闭 thinking 模式
    }

    headers = {
        "Authorization": f"Bearer {DEEPSEEK_API_KEY}",
        "Content-Type": "application/json",
    }

    # 使用 Session 绕过 Windows 系统代理
    session = requests.Session()
    session.trust_env = False

    for attempt in range(max_retries):
        try:
            resp = session.post(
                DEEPSEEK_API_URL,
                headers=headers,
                json=payload,
                timeout=120,
            )
            if resp.ok:
                data = resp.json()
                # 提取 assistant 的 content
                choices = data.get("choices", [])
                if choices:
                    content = choices[0].get("message", {}).get("content", "")
                    if content:
                        return content.strip()
                print(f"  ⚠️ 响应格式异常: {data}", flush=True)
            else:
                print(f"  ⚠️ API 错误 (attempt {attempt+1}): {resp.status_code} {resp.text[:300]}", flush=True)
        except requests.RequestException as e:
            print(f"  ⚠️ 请求失败 (attempt {attempt+1}): {e}", flush=True)

        if attempt < max_retries - 1:
            wait = 2.0 * (attempt + 1)
            print(f"  ⏳ 等待 {wait:.0f}s 后重试...", flush=True)
            time.sleep(wait)

    return None


# ============================================================
# 主逻辑
# ============================================================

def main():
    parser = argparse.ArgumentParser(description="为电影生成标签体系")
    parser.add_argument("--rerun", type=str, default=None,
                        choices=["all", "failed", "ids"],
                        help="重跑模式：all=全量重跑, failed=只重跑失败的, ids=重跑指定ID")
    parser.add_argument("--ids", type=str, default="",
                        help="指定重跑的电影 ID，逗号分隔（配合 --rerun ids 使用）")
    parser.add_argument("--start", type=int, default=0,
                        help="起始 movie id（断点续跑）")
    parser.add_argument("--limit", type=int, default=0,
                        help="最多处理数量，0=全部")
    parser.add_argument("--delay", type=float, default=1.0,
                        help="每次请求间隔秒数")
    parser.add_argument("--dry-run", action="store_true",
                        help="只预览不写入数据库")
    args = parser.parse_args()

    # 检查 API Key
    if not DEEPSEEK_API_KEY:
        print("❌ 请设置 DEEPSEEK_API_KEY 环境变量", flush=True)
        print("   export DEEPSEEK_API_KEY='your-api-key'", flush=True)
        sys.exit(1)

    # 连接数据库
    conn = pymysql.connect(**DB_CONFIG)
    print("✅ 数据库连接成功", flush=True)

    try:
        with conn.cursor() as cur:
            # ---- 构建 WHERE 条件 ----
            if args.rerun == "ids" and args.ids:
                # 重跑指定 ID
                id_list = [int(x.strip()) for x in args.ids.split(",") if x.strip()]
                id_placeholders = ",".join(str(i) for i in id_list)
                where_clause = f"WHERE id IN ({id_placeholders})"
                print(f"🎯 重跑指定 ID: {id_list}", flush=True)

            elif args.rerun == "all":
                # 全量重跑：先清空所有 movie_tags
                print("🔄 全量重跑模式：先清空所有已有标签...", flush=True)
                cur.execute("UPDATE Movie SET movie_tags = NULL WHERE movie_tags IS NOT NULL")
                conn.commit()
                print(f"   已清空 {cur.rowcount} 条记录", flush=True)
                where_clause = "WHERE synopsis IS NOT NULL AND synopsis != ''"

            elif args.rerun == "failed":
                # 只跑失败的
                where_clause = "WHERE synopsis IS NOT NULL AND synopsis != '' AND (movie_tags IS NULL OR movie_tags = '')"
                print("🔁 重跑失败模式：只处理 movie_tags 为空的电影", flush=True)

            else:
                # 默认：跳过已有标签的
                where_clause = "WHERE synopsis IS NOT NULL AND synopsis != '' AND (movie_tags IS NULL OR movie_tags = '')"
                if not args.rerun:
                    print("🆕 增量模式：跳过已有标签的电影（用 --rerun all 全量重跑）", flush=True)

            # ---- 查询 ----
            sql = f"""
                SELECT id, title, synopsis FROM Movie
                {where_clause}
                AND id >= {args.start}
                ORDER BY id ASC
            """
            if args.limit > 0:
                sql += f" LIMIT {args.limit}"

            cur.execute(sql)
            movies = cur.fetchall()
            total = len(movies)

            if total == 0:
                print("✅ 没有需要处理的电影！", flush=True)
                return

            print(f"📋 待处理电影: {total} 部 (start={args.start}, limit={args.limit})", flush=True)
            print(f"🤖 模型: {DEEPSEEK_MODEL} | thinking: disabled", flush=True)
            print(f"⏱️  请求间隔: {args.delay}s", flush=True)
            if args.dry_run:
                print("🔍 DRY RUN 模式 — 不会写入数据库", flush=True)
            print("=" * 60, flush=True)

            success_count = 0
            fail_count = 0
            failed_ids: List[int] = []

            for idx, (movie_id, title, synopsis) in enumerate(movies):
                print(f"\n[{idx+1}/{total}] Movie #{movie_id}: {title}", flush=True)

                # 截断过长的简介（节省 token）
                synopsis_trimmed = synopsis[:2000] if len(synopsis) > 2000 else synopsis

                raw_response = call_deepseek_tagging(title, synopsis_trimmed)

                if raw_response:
                    tags_str = parse_tags_response(raw_response)
                    print(f"  📌 标签: {tags_str if tags_str else '(无)'}", flush=True)

                    if not args.dry_run and tags_str:
                        with conn.cursor() as update_cur:
                            update_cur.execute(
                                "UPDATE Movie SET movie_tags = %s WHERE id = %s",
                                (tags_str, movie_id)
                            )
                            conn.commit()
                    success_count += 1
                else:
                    print(f"  ❌ 生成失败", flush=True)
                    fail_count += 1
                    failed_ids.append(movie_id)

                # 速率控制
                if idx < total - 1:
                    time.sleep(args.delay)

            # 汇总
            print("\n" + "=" * 60, flush=True)
            print(f"✅ 完成！成功: {success_count}, 失败: {fail_count}, 总计: {total}", flush=True)
            if failed_ids:
                print(f"❌ 失败 ID 列表（可用 --rerun ids --ids '{','.join(map(str, failed_ids))}' 重试）:", flush=True)
                print(f"   {','.join(map(str, failed_ids))}", flush=True)

    finally:
        conn.close()
        print("🔒 数据库连接已关闭", flush=True)


if __name__ == "__main__":
    main()
