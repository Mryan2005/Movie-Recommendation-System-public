import json
import csv
import os

INPUT_FILE = os.path.join(os.path.dirname(__file__), 'anime_characters_poetic.json')
OUTPUT_FILE = os.path.join(os.path.dirname(__file__), 'anime_characters_poetic.csv')

with open(INPUT_FILE, 'r', encoding='utf-8') as f:
    data = json.load(f)

rows = []
seen = set()
char_id = 1
for anime in data:
    for char in anime.get('anibase_characters', []):
        name = char.get('name', '').strip()
        if not name or name in seen:
            continue
        seen.add(name)
        rows.append({
            'id': char_id,
            'character_url': char.get('character_url', ''),
            'name': name,
            'attributes': char.get('attributes', ''),
            'content': char.get('content', ''),
            'image_url': char.get('image_url', ''),
        })
        char_id += 1

with open(OUTPUT_FILE, 'w', encoding='utf-8', newline='') as f:
    writer = csv.DictWriter(f, fieldnames=['id', 'character_url', 'name', 'attributes', 'content', 'image_url'])
    writer.writeheader()
    writer.writerows(rows)

print(f'Done. {len(rows)} characters written to {OUTPUT_FILE}')
