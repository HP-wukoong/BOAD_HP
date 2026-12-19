import numpy as np, struct, sys, array, time, collections
t0=time.time()
# ---- tu vung ----
canon = {}; cnt = collections.Counter(); kind = {}
for l in open('work/canon.tsv', encoding='utf-8'):
    w, cw, k, n = l.rstrip('\n').split('\t'); n = int(n)
    canon[w] = (cw, k); cnt[cw] += n; kind[cw] = k
vi_words = [w for w in cnt if kind[w] in ('v', 'p')]
en_words = sorted([w for w in cnt if kind[w] == 'e' and cnt[w] >= 150], key=lambda w: -cnt[w])[:12000]
vocab = ['<s>', '<unk>', '<num>'] + sorted(vi_words + en_words, key=lambda w: -cnt[w])
V = len(vocab); assert V < 65535
wid = {w: i for i, w in enumerate(vocab)}
tok2id = {}
for w, (cw, k) in canon.items(): tok2id[w] = wid.get(cw, 1)
print('V', V, 'vi', len(vi_words), 'en', len(en_words), time.time()-t0, flush=True)
# ---- ma hoa toan bo kho chu ----
ids = array.array('H')
for fn in sys.argv[1:]:
    rep = 2 if 'source' in fn else 1     # van ban van hoc / doi thuong: tang trong so
    for _ in range(rep):
        with open(fn, encoding='utf-8') as f:
            for line in f:
                ids.append(0)
                ids.extend([tok2id.get(t, 1) for t in line.split()])
ids.append(0)
a = np.frombuffer(ids, dtype=np.uint16).copy(); del ids
N = len(a); print('tokens', N, time.time()-t0, flush=True)
np.save('work/ids.npy', a)
uni = np.bincount(a, minlength=V).astype(np.int64)
np.save('work/uni.npy', uni)
with open('work/vocab.txt', 'w', encoding='utf-8') as o:
    for i, w in enumerate(vocab): o.write(f"{w}\t{kind.get(w,'s')}\t{uni[i]}\n")
