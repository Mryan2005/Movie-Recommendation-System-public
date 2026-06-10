"""
Extract unique actors from douban_stories.json celebrities field.
Output: actors.csv matching model Actor (id, name, introduction, image_url)
"""

import json
import csv
import os

BASE_DIR = os.path.dirname(__file__)
INPUT = os.path.join(BASE_DIR, 'douban_stories.json')
OUTPUT = os.path.join(BASE_DIR, 'actors.csv')

with open(INPUT, 'r', encoding='utf-8') as f:
    data = json.load(f)

seen = {}
for movie in data:
    for person in movie.get('celebrities', []):
        name = person.get('name', '').strip()
        if not name:
            continue
        if name not in seen:
            seen[name] = {
                'id': None,
                'name': name,
                'introduction': '',
                'image_url': person.get('avatar_url', '') or '',
            }

actors = list(seen.values())
for i, a in enumerate(actors, 1):
    a['id'] = i

with open(OUTPUT, 'w', encoding='utf-8', newline='') as f:
    writer = csv.DictWriter(f, fieldnames=['id', 'name', 'introduction', 'image_url'])
    writer.writeheader()
    writer.writerows(actors)

print(f'Done. {len(actors)} unique actors written to {OUTPUT}')
