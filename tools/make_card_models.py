#!/usr/bin/env python3
"""Write assets/<ns>/models/card/<path>.json for every PNG in assets/<ns>/textures/item/card/ (and .../item/location/ with --locations).

Usage:  python3 make_card_models.py <path to assets/<ns> folder>
Each model is {"parent":"item/generated","textures":{"layer0":"<ns>:item/card/<path>"}}; the card with id <ns>:<path> is drawn with it.
Existing model files are left alone.
"""
import json, os, sys

def main():
    if len(sys.argv) != 2:
        sys.exit(__doc__)
    root = sys.argv[1].rstrip('/\\')
    ns = os.path.basename(root)
    made = 0
    for sub in ('card', 'location'):
        tex_dir = os.path.join(root, 'textures', 'item', sub)
        if not os.path.isdir(tex_dir):
            continue
        for dirpath, _, files in os.walk(tex_dir):
            for f in sorted(files):
                if not f.endswith('.png'):
                    continue
                rel = os.path.relpath(os.path.join(dirpath, f), tex_dir).replace(os.sep, '/')[:-4]
                if rel == 'missing':
                    continue
                out = os.path.join(root, 'models', 'card', rel + '.json')
                if os.path.exists(out):
                    continue
                os.makedirs(os.path.dirname(out), exist_ok=True)
                with open(out, 'w') as fh:
                    json.dump({"parent": "item/generated", "textures": {"layer0": "%s:item/%s/%s" % (ns, sub, rel)}}, fh)
                made += 1
    print("wrote %d model file(s)" % made)

if __name__ == '__main__':
    main()
