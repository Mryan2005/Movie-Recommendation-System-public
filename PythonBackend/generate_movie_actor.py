"""
Generate MovieAndActor join table from:
  - douban_stories.json → movie title → celebrities
  - douban_stories1.csv → movie id by title
  - actors.csv → actor id by name

Output: movie_actor_join.csv
  Columns: movie_id, actor_id, type, role, anime_character_id
"""

import json
import csv
import os
import re
from difflib import SequenceMatcher

BASE_DIR = os.path.dirname(__file__)

JSON_PATH = os.path.join(BASE_DIR, 'douban_stories.json')
DOUBAN_CSV = os.path.join(BASE_DIR, 'douban_stories1.csv')
ACTORS_CSV = os.path.join(BASE_DIR, 'actors.csv')
OUTPUT = os.path.join(BASE_DIR, 'movie_actor_join.csv')

# ── Load actors.csv → {name: id} ──
actor_map = {}
with open(ACTORS_CSV, 'r', encoding='utf-8') as f:
    for r in csv.DictReader(f):
        name = r.get('name', '').strip()
        aid = r.get('id', '').strip()
        if name and aid:
            actor_map[name] = int(aid)
print(f'Loaded {len(actor_map)} actors')

# ── Load douban_stories1.csv → {normalized_title: id} ──
def norm(s):
    s = s.strip()
    s = re.sub(r'\s*\(\d{4}\)\s*$', '', s)
    return s.lower()

movie_map = {}     # normalized_title → id
movie_titles = {}  # id → original title
with open(DOUBAN_CSV, 'r', encoding='utf-8') as f:
    for r in csv.DictReader(f):
        mid = r.get('id', '').strip()
        title = r.get('title', '').strip()
        if mid and title:
            movie_map[norm(title)] = int(mid)
            movie_titles[int(mid)] = title
print(f'Loaded {len(movie_map)} movies')

# ── Build normalized movie index for fuzzy matching ──
movie_norms = list(movie_map.keys())

def find_movie_id(json_title):
    """Match JSON anime title → douban_stories1.csv movie id."""
    nt = norm(json_title)
    if nt in movie_map:
        return movie_map[nt], 1.0
    best_id, best_score = None, 0
    for mn, mid in movie_map.items():
        score = SequenceMatcher(None, nt, mn).ratio()
        if score > best_score:
            best_score = score
            best_id = mid
    if best_score >= 0.6:
        return best_id, best_score
    return None, best_score

# ── Load douban_stories.json & match ──
with open(JSON_PATH, 'r', encoding='utf-8') as f:
    movies = json.load(f)

rows = []
seen = set()
unmatched_movies = set()
unmatched_actors = set()
stats = {'matched': 0, 'dup': 0}

for movie in movies:
    json_title = movie.get('title', '')
    movie_id, score = find_movie_id(json_title)
    if not movie_id:
        unmatched_movies.add(json_title)
        continue

    for person in movie.get('celebrities', []):
        actor_name = person.get('name', '').strip()
        if not actor_name:
            continue
        actor_id = actor_map.get(actor_name)
        if not actor_id:
            unmatched_actors.add(actor_name)
            continue

        pair = (movie_id, actor_id)
        if pair in seen:
            stats['dup'] += 1
            continue
        seen.add(pair)

        raw_role = person.get('role', '') or ''
        # Parse "饰 XXX", "配 XXX", "配  XXX" patterns
        parsed_type = raw_role
        parsed_role = ''
        for prefix, ptype in [('饰 ', '演员'), ('配 ', '配音'), ('配  ', '配音')]:
            if raw_role.startswith(prefix):
                parsed_type = ptype
                parsed_role = raw_role[len(prefix):].strip()
                break

        rows.append({
            'movie_id': movie_id,
            'actor_id': actor_id,
            'type': parsed_type,
            'role': parsed_role,
            'anime_character_id': '',
        })
        stats['matched'] += 1

# ── Write output ──
fields = ['movie_id', 'actor_id', 'type', 'role', 'anime_character_id']
with open(OUTPUT, 'w', encoding='utf-8', newline='') as f:
    writer = csv.DictWriter(f, fieldnames=fields)
    writer.writeheader()
    writer.writerows(rows)

print(f'\nDone. {len(rows)} rows written to {OUTPUT}')
print(f'  Matched pairs:  {stats["matched"]}')
print(f'  Dups skipped:   {stats["dup"]}')
print(f'  Unmatched films:  {len(unmatched_movies)}')
print(f'  Unmatched actors: {len(unmatched_actors)}')
