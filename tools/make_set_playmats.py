#!/usr/bin/env python3
"""Run from the project root: python3 tools/make_set_playmats.py
Set playmats: overworld / nether / end, 64x64 each, one half-mat, same slot geometry as the fancy mat. Deterministic (seeded)."""
import random
TEX='src/main/resources/assets/cardbound/textures/block/'
from PIL import Image
def H(h,a=255): h=h.lstrip('#'); return (int(h[0:2],16),int(h[2:4],16),int(h[4:6],16),a)
SLOTS=[(13,35,15,23),(35,35,15,23),(4,9,15,23)]
def shade(c,f): return tuple(max(0,min(255,round(v*f))) for v in c[:3])+(255,)
def mix(a,b,t): return tuple(round(a[i]*(1-t)+b[i]*t) for i in range(3))+(255,)
THEMES={
 'overworld':dict(outline='#12301a',rim='#5aa63f',field='#2f6b27',panel='#3b8531',stud='#8a5a33',line='#f2f7d2',
                  speck=['#2f7428','#4a9a3c','#33802c'],deco=[('#e8c53a',3),('#d94b4b',2),('#f4f4f4',2)],deco_zone='margin'),
 'nether':dict(outline='#2a0a0a',rim='#b5421c',field='#5c1717',panel='#7c2121',stud='#ff9a2e',line='#ffb347',
                  speck=['#6a1c1c','#8e2a22','#5a1414'],deco=[('#ff9a2e',9),('#ffd25a',3)],deco_zone='any'),
 'end':dict(outline='#0d0818',rim='#6a32a8',field='#1e1038',panel='#2a1650',stud='#e8b0ff',line='#e8b0ff',
                  speck=['#321a5c','#241244','#3a2068'],deco=[('#ffffff',6),('#e8b0ff',6),('#b97af0',4)],deco_zone='any'),
}
def in_slot(x,y,pad=1):
    if any(sx-pad<=x<=sx+w+pad and sy-pad<=y<=sy+h+pad for sx,sy,w,h in SLOTS): return True
    return 19<=x<=44 and y<=8
def build(name,t):
    rnd=random.Random(name); a=Image.new('RGBA',(64,64),H(t['outline']))
    def box(i0,i1,c):
        for x in range(i0,i1):
            for y in range(i0,i1): a.putpixel((x,y),c)
    box(1,63,H(t['rim'])); box(3,61,H(t['field'])); box(4,60,H(t['panel']))
    for x in range(4,60):                        # texture noise on the panel
        for y in range(4,60):
            if rnd.random()<0.22: a.putpixel((x,y),H(rnd.choice(t['speck'])))
    for x in range(1,63):                        # a little grain in the rim
        for y in range(1,63):
            if (x<3 or x>=61 or y<3 or y>=61) and rnd.random()<0.18: a.putpixel((x,y),shade(a.getpixel((x,y)),rnd.choice([0.88,1.1])))
    for col,n in t['deco']:                      # small motifs in free panel space
        placed=0
        while placed<n:
            x,y=rnd.randint(5,58),rnd.randint(5,58)
            if in_slot(x,y,2): continue
            if t['deco_zone']=='margin' and 8<x<56 and 8<y<56: continue
            a.putpixel((x,y),H(col)); placed+=1
    stud=H(t['stud'])
    for cx,cy in [(3,3),(58,3),(3,58),(58,58)]:
        for i in range(3):
            for j in range(3): a.putpixel((cx+i,cy+j),stud)
    dark=H(t['outline'])
    for x,y,w,h in SLOTS:
        for i in range(1,w):
            for j in range(1,h): a.putpixel((x+i,y+j),mix(a.getpixel((x+i,y+j)),dark,0.45))
    line=H(t['line'])
    for x,y,w,h in SLOTS:
        for i in range(w+1): a.putpixel((x+i,y),line); a.putpixel((x+i,y+h),line)
        for j in range(h+1): a.putpixel((x,y+j),line); a.putpixel((x+w,y+j),line)
    for y in range(8): a.putpixel((20,y),line); a.putpixel((43,y),line)
    for x in range(20,44): a.putpixel((x,7),line)
    return a
mats={}
for n,t in THEMES.items():
    mats[n]=build(n,t); mats[n].save(TEX+f'{n}_playmat.png')
