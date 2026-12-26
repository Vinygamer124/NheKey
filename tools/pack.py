import json,gzip,sys,re,collections
# usage: pack.py wiki.json out.bin
d=json.load(open(sys.argv[1],encoding='utf-8'))['words']
ok=lambda w: w.isalpha() and len(w)<=20
f=collections.Counter()
for p,l in d.items():
    for w,c in l: f[w]+=c
top=[w for w,_ in f.most_common() if ok(w)][:30000]; keep=set(top)
with gzip.open(sys.argv[2],'wt',encoding='utf-8',compresslevel=9) as o:
    for w in top:
        n=[x for x,_ in sorted(d.get(w,[]),key=lambda t:-t[1]) if x in keep][:8]
        o.write(f"{w}\t{f[w]}\t{' '.join(n)}\n")
