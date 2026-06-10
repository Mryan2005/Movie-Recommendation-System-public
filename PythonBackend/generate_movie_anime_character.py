"""
Generate MovieAndAnimeCharacter join CSV from:
  - douban_stories1.csv  → Movie (id, title)
  - AnimeCharacter.csv   → AnimeCharacter (id, character_url)
  - anime_characters_poetic.json → anime_title → characters mapping

Output: movie_anime_character_join.csv
  Columns: movie_id, anime_character_id, cvName
"""

import json
import csv
import os
import re
from difflib import SequenceMatcher

BASE_DIR = os.path.dirname(__file__)

DOUBAN_CSV = os.path.join(BASE_DIR, 'douban_stories1.csv')
ANIME_CHAR_CSV = os.path.join(BASE_DIR, 'AnimeCharacter.csv')
JSON_PATH = os.path.join(BASE_DIR, 'anime_characters_poetic.json')
OUTPUT_CSV = os.path.join(BASE_DIR, 'movie_anime_character_join.csv')

# ── Load douban_stories1.csv → {id: title} ──
movies = {}
with open(DOUBAN_CSV, 'r', encoding='utf-8') as f:
    for r in csv.DictReader(f):
        mid = r.get('id', '').strip()
        mtitle = r.get('title', '').strip()
        if mid and mtitle:
            movies[int(mid)] = mtitle
print(f'Loaded {len(movies)} movies from douban_stories1.csv')

# ── Load AnimeCharacter.csv → {character_url: id} for exact matching ──
char_by_url = {}
char_by_name = {}
with open(ANIME_CHAR_CSV, 'r', encoding='utf-8') as f:
    for r in csv.DictReader(f):
        cid = r.get('id', '').strip()
        curl = r.get('character_url', '').strip()
        cname = r.get('name', '').strip()
        if cid:
            cid_int = int(cid)
            if curl:
                char_by_url[curl] = cid_int
            if cname:
                char_by_name[cname.lower()] = cid_int
print(f'Loaded {len(char_by_url)} characters from AnimeCharacter.csv (by url)')
print(f'Loaded {len(char_by_name)} characters from AnimeCharacter.csv (by name)')

# ── Load anime_characters_poetic.json ──
with open(JSON_PATH, 'r', encoding='utf-8') as f:
    anime_data = json.load(f)

# ── Normalize title ──
def normalize_title(s):
    s = s.strip()
    s = re.sub(r'\s*\(\d{4}\)\s*$', '', s)
    return s.lower()

def title_similarity(a, b):
    return SequenceMatcher(None, normalize_title(a), normalize_title(b)).ratio()

# ── Pre-build normalized movie title index for faster matching ──
movie_norms = {mid: normalize_title(t) for mid, t in movies.items()}

# ── Main: match ──
output_rows = []
seen_pairs = set()  # dedup (movie_id, anime_character_id)
unmatched_anime = set()
unmatched_char = set()
stats = {'movie': 0, 'char_url': 0, 'char_name': 0, 'dup': 0}

for anime in anime_data:
    anime_title = anime.get('title', '')
    if not anime_title:
        continue

    # Match anime title → movie_id
    movie_id = None
    best_score = 0
    norm_at = normalize_title(anime_title)
    for mid, mnorm in movie_norms.items():
        score = SequenceMatcher(None, norm_at, mnorm).ratio()
        if score > best_score and score >= 0.6:
            best_score = score
            movie_id = mid

    if not movie_id:
        unmatched_anime.add(anime_title)
        continue
    stats['movie'] += 1

    for char in anime.get('anibase_characters', []):
        char_url = char.get('character_url', '').strip()
        char_name = char.get('name', '').strip()

        # Match character → anime_character_id (prefer url)
        char_id = None
        if char_url and char_url in char_by_url:
            char_id = char_by_url[char_url]
            stats['char_url'] += 1
        elif char_name and char_name.lower() in char_by_name:
            char_id = char_by_name[char_name.lower()]
            stats['char_name'] += 1
        else:
            unmatched_char.add(f'{anime_title}  /  {char_name}')
            continue

        pair = (movie_id, char_id)
        if pair in seen_pairs:
            stats['dup'] += 1
            continue
        seen_pairs.add(pair)
        output_rows.append({
            'movie_id': movie_id,
            'anime_character_id': char_id,
            'cvName': '',
        })

# ── Write output ──
with open(OUTPUT_CSV, 'w', encoding='utf-8', newline='') as f:
    writer = csv.DictWriter(f, fieldnames=['movie_id', 'anime_character_id', 'cvName'])
    writer.writeheader()
    writer.writerows(output_rows)

print(f'\nDone. {len(output_rows)} rows written to {OUTPUT_CSV}')
print(f'  Movie matched (titles):   {stats["movie"]}')
print(f'  Char matched (by url):    {stats["char_url"]}')
print(f'  Char matched (by name):   {stats["char_name"]}')
print(f'  Duplicates skipped:       {stats["dup"]}')
print(f'  Unmatched anime titles:   {len(unmatched_anime)}')
print(f'  Unmatched characters:     {len(unmatched_char)}')
