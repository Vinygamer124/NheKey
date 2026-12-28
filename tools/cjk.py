#!/usr/bin/env python3
"""Downloads open CJK data and writes app/src/main/assets/cjk_*.xz (lines: code<TAB>candidates)."""
import http.client, io, json, lzma, math, pathlib, re, time, unicodedata, urllib.request, zipfile
from collections import defaultdict

OUT = pathlib.Path("app/src/main/assets")
UNIHAN = "https://www.unicode.org/Public/UCD/latest/ucd/Unihan.zip"
ESSAY = "https://raw.githubusercontent.com/rime/rime-essay/master/essay.txt"
STROKE = "https://raw.githubusercontent.com/rime/rime-stroke/master/stroke.dict.yaml"
HANZI = "https://raw.githubusercontent.com/skishore/makemeahanzi/master/graphics.txt"
MOZC = "https://raw.githubusercontent.com/google/mozc/master/src/data/dictionary_oss/dictionary%02d.txt"

CACHE = pathlib.Path(".cjk-cache")

def mirrors(url):
    """The URL itself, then jsDelivr for GitHub raw files."""
    m = re.match(r"https://raw\.githubusercontent\.com/([^/]+)/([^/]+)/([^/]+)/(.+)", url)
    return [url] + (["https://cdn.jsdelivr.net/gh/%s/%s@%s/%s" % m.groups()] if m else [])

def get(url):
    """Download with retries and a mirror; keeps a copy so later builds skip the network."""
    saved = CACHE / url.rsplit("/", 1)[-1]
    if saved.exists():
        print("cached", url)
        return saved.read_bytes()
    error = None
    for attempt in range(5):
        for source in mirrors(url):
            try:
                print("get", source, flush=True)
                data = urllib.request.urlopen(source, timeout=120).read()
                CACHE.mkdir(exist_ok=True)
                part = saved.with_name(saved.name + ".part")
                part.write_bytes(data)
                part.replace(saved)
                return data
            except (OSError, http.client.HTTPException) as e:
                error = e
                print("  failed:", e, flush=True)
        if attempt < 4: time.sleep(10 * 2 ** attempt)
    raise RuntimeError("cannot download " + url) from error

INITIALS = dict(zip("b p m f d t n l g k h j q x zh ch sh r z c s".split(), "ㄅㄆㄇㄈㄉㄊㄋㄌㄍㄎㄏㄐㄑㄒㄓㄔㄕㄖㄗㄘㄙ"))
FINALS = dict(p.split(":") for p in (
    "a:ㄚ o:ㄛ e:ㄜ ai:ㄞ ei:ㄟ ao:ㄠ ou:ㄡ an:ㄢ en:ㄣ ang:ㄤ eng:ㄥ er:ㄦ i:ㄧ ia:ㄧㄚ io:ㄧㄛ ie:ㄧㄝ iao:ㄧㄠ iu:ㄧㄡ "
    "ian:ㄧㄢ in:ㄧㄣ iang:ㄧㄤ ing:ㄧㄥ iong:ㄩㄥ u:ㄨ ua:ㄨㄚ uo:ㄨㄛ uai:ㄨㄞ ui:ㄨㄟ uan:ㄨㄢ un:ㄨㄣ uang:ㄨㄤ ong:ㄨㄥ "
    "ueng:ㄨㄥ v:ㄩ ve:ㄩㄝ van:ㄩㄢ vn:ㄩㄣ").split())

def zhuyin(p):
    """Toneless pinyin (ü written v) to Bopomofo, or None."""
    if p.startswith("yu"): p = "v" + p[2:]
    elif p.startswith("yi"): p = p[1:]
    elif p.startswith("y"): p = "i" + p[1:]
    elif p.startswith("wu"): p = p[1:]
    elif p.startswith("w"): p = "u" + p[1:]
    p = {"iou": "iu", "uei": "ui", "uen": "un"}.get(p, p)
    head = p[:2] if p[:2] in INITIALS else p[:1] if p[:1] in INITIALS else ""
    rest = p[len(head):]
    if head in ("zh", "ch", "sh", "r", "z", "c", "s") and rest == "i": return INITIALS[head]
    if head in ("j", "q", "x") and rest.startswith("u"): rest = "v" + rest[1:]
    if rest not in FINALS: return None
    return INITIALS.get(head, "") + FINALS[rest]

def toneless(s):
    s = unicodedata.normalize("NFD", s.lower()).replace("u\u0308", "v")
    return "".join(c for c in s if "a" <= c <= "z")

def write(name, table, limit=80):
    """table: code -> {text: score}."""
    lines = []
    for code in sorted(table):
        best = sorted(table[code].items(), key=lambda kv: (-kv[1], kv[0]))[:limit]
        lines.append(code + "\t" + " ".join(k for k, _ in best))
    with lzma.open(OUT / f"cjk_{name}.xz", "wt", encoding="utf-8") as f:
        f.write("\n".join(lines))
    print(name, len(lines))

def common(c):
    return len(c) == 1 and "\u4e00" <= c <= "\u9fff"

def chinese():
    props = defaultdict(dict)
    with zipfile.ZipFile(io.BytesIO(get(UNIHAN))) as z:
        for name in z.namelist():
            for line in z.read(name).decode("utf-8").splitlines():
                if line.startswith("U+"):
                    code, key, value = line.split("\t", 2)
                    props[chr(int(code[2:], 16))][key] = value
    def variants(c, key):
        return [chr(int(v.split("<")[0][2:], 16)) for v in props[c].get(key, "").split()]
    def simple(c):
        v = variants(c, "kSimplifiedVariant")
        return c if not v or c in v else v[0]
    trad_only = lambda c: simple(c) != c
    simp_only = lambda c: bool(variants(c, "kTraditionalVariant")) and c not in variants(c, "kTraditionalVariant")

    essay = {}
    for line in get(ESSAY).decode("utf-8").splitlines():
        p = line.split("\t")
        if len(p) >= 2 and p[1].isdigit(): essay[p[0]] = int(p[1])
    weight = {"t": essay, "s": defaultdict(int)}
    for word, n in essay.items():
        weight["s"]["".join(simple(c) for c in word)] += n

    chars = [c for c in list(props) if common(c)]
    reading = {}
    for c in chars:
        all_ = [toneless(x) for x in props[c].get("kMandarin", "").split()]
        all_ += [toneless(x.split("(")[0]) for x in props[c].get("kHanyuPinlu", "").split()]
        if all_: reading[c] = list(dict.fromkeys(x for x in all_ if x))
    stroke_codes = []
    body = False
    for line in get(STROKE).decode("utf-8").splitlines():
        if line == "...": body = True; continue
        p = line.split("\t")
        if body and len(p) >= 2 and common(p[0]): stroke_codes.append((p[0], p[1]))

    for script in "ts":
        w = weight[script]
        keep = lambda c: not (trad_only(c) if script == "s" else simp_only(c))
        score = lambda c: w.get(c, 0)
        py, zy, st = defaultdict(dict), defaultdict(dict), defaultdict(dict)
        for c, rs in reading.items():
            if not keep(c): continue
            for i, r in enumerate(rs):
                n = score(c) if i == 0 else score(c) // 10
                py[r][c] = n
                if zhuyin(r): zy[zhuyin(r)][c] = n
        for word, n in w.items():
            if not (2 <= len(word) <= 4 and n >= 100 and all(x in reading and keep(x) for x in word)): continue
            parts = [reading[x][0] for x in word]
            py["".join(parts)][word] = n
            z = [zhuyin(p) for p in parts]
            if all(z): zy["".join(z)][word] = n
        for c, code in stroke_codes:
            if keep(c): st[code][c] = score(c)
        with lzma.open(OUT / f"cjk_rank_{script}.xz", "wt", encoding="utf-8") as f:
            f.write("\n".join(sorted((c for c in reading if keep(c)), key=lambda c: (-score(c), c))))
        write("py_" + script, py)
        write("st_" + script, st)
        if script == "t":
            write("zy", zy)
            cj = defaultdict(dict)
            for c in chars:
                if keep(c):
                    for code in props[c].get("kCangjie", "").split():
                        cj[code.lower()][c] = score(c)
            write("cj", cj)

def point_at(stroke, t):
    """The point a fraction t of the way along a polyline."""
    lengths = [math.dist(a, b) for a, b in zip(stroke, stroke[1:])]
    left = sum(lengths) * t
    for (a, b), n in zip(zip(stroke, stroke[1:]), lengths):
        if left <= n and n > 0:
            return (a[0] + (b[0] - a[0]) * left / n, a[1] + (b[1] - a[1]) * left / n)
        left -= n
    return stroke[-1]

def handwriting():
    lines = []
    for line in get(HANZI).decode("utf-8").splitlines():
        d = json.loads(line)
        strokes = [[(x, 900 - y) for x, y in s] for s in d["medians"]]  # make y point down
        xs = [x for s in strokes for x, _ in s]; ys = [y for s in strokes for _, y in s]
        size = max(max(xs) - min(xs), max(ys) - min(ys), 1)
        cx, cy = (max(xs) + min(xs)) / 2, (max(ys) + min(ys)) / 2
        out = []
        for s in strokes:
            length = sum(math.dist(a, b) for a, b in zip(s, s[1:]))
            steps = max(2, round(length / size * 12))  # enough points to keep corners and hooks
            pts = [point_at(s, k / steps) for k in range(steps + 1)]
            out.append(",".join(f"{round((x - cx) / size * 200)},{round((y - cy) / size * 200)}" for x, y in pts))
        lines.append(d["character"] + "\t" + ";".join(out))
    with lzma.open(OUT / "cjk_hand.xz", "wt", encoding="utf-8") as f:
        f.write("\n".join(lines))
    print("hand", len(lines))

def japanese():
    table = defaultdict(dict)
    for i in range(10):
        for line in get(MOZC % i).decode("utf-8").splitlines():
            p = line.split("\t")
            if len(p) < 5: continue
            reading, cost, surface = p[0], int(p[3]), p[4]
            if cost < 9000 and surface != reading and " " not in surface:
                table[reading][surface] = max(-cost, table[reading].get(surface, -10**9))
    write("ja", table, 20)

if __name__ == "__main__":
    OUT.mkdir(parents=True, exist_ok=True)
    chinese(); handwriting(); japanese()
