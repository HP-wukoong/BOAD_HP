# Doc dump cirrussearch (json.gz) -> cau sach, moi dong 1 cau, am tiet viet thuong cach nhau 1 dau cach
import gzip, json, re, sys, unicodedata, hashlib
src, out, minlen = sys.argv[1], sys.argv[2], int(sys.argv[3])
TOK = re.compile(r"[^\W_]+", re.UNICODE)
SPLIT = re.compile(r"[\.\!\?;:…\n\r\(\)\[\]\"“”«»|=•·–—]+")
seen = {}
n_doc = n_sent = n_tok = 0
with gzip.open(src, 'rt', encoding='utf-8') as f, open(out, 'w', encoding='utf-8') as o:
    for line in f:
        if line.startswith('{"index"'): continue
        try: d = json.loads(line)
        except Exception: continue
        t = d.get('text')
        if not t or len(t) < minlen: continue
        n_doc += 1
        t = unicodedata.normalize('NFC', t).lower()
        for s in SPLIT.split(t):
            toks = TOK.findall(s)
            if len(toks) < 3: continue
            toks = ['<num>' if w.isdigit() else w for w in toks]
            line2 = ' '.join(toks)
            h = hashlib.md5(line2.encode()).digest()[:8]
            c = seen.get(h, 0)
            if c >= 2: continue          # cau lap lai nhieu (bai do bot tao) -> bo
            seen[h] = c + 1
            o.write(line2); o.write('\n')
            n_sent += 1; n_tok += len(toks)
        if n_doc % 50000 == 0: print(src, n_doc, n_sent, n_tok, flush=True)
print('DONE', src, n_doc, n_sent, n_tok, flush=True)
