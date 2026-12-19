import numpy as np, struct, sys
BI_MIN, TRI_MIN = int(sys.argv[1]), int(sys.argv[2])
voc = [l.rstrip('\n').split('\t') for l in open('work/vocab.txt', encoding='utf-8')]
V = len(voc); uni = np.load('work/uni.npy').astype(np.float64)
b = np.load('work/bi.npz'); t = np.load('work/tri.npz')
bk, bc = b['k'].astype(np.int64), b['c'].astype(np.float64)
tk, tc = t['k'].astype(np.int64), t['c'].astype(np.float64)
def q(lp): return np.clip(np.round(-lp * 12), 0, 255).astype(np.uint8)
N = uni[2:].sum()
q1 = q(np.log(np.maximum(uni, 1) / N))
# bigram: P(w2|w1) = c(w1w2)/c(w1)
w1 = bk >> 16
p2 = np.log(bc / np.maximum(uni[w1], 1))
keep = bc >= BI_MIN
bk2, q2 = bk[keep], q(p2[keep])
off = np.searchsorted(bk2 >> 16, np.arange(V + 1)).astype(np.int32)
# trigram: P(w3|w1w2) = c(w1w2w3)/c(w1w2) (mau so tu bigram day du)
ctxk = tk >> 16
idx = np.searchsorted(bk, ctxk)
den = bc[np.minimum(idx, len(bk) - 1)]
assert (bk[np.minimum(idx, len(bk)-1)] == ctxk).all()
p3 = np.log(tc / den)
keep = tc >= TRI_MIN
tk2, q3 = tk[keep], q(p3[keep])
ctx = (tk2 >> 16).astype(np.uint32)
uc, cc = np.unique(ctx, return_counts=True)
assert cc.max() < 65536
with open(sys.argv[3], 'wb') as o:
    o.write(b'VLM1'); o.write(struct.pack('<i', V))
    for w, k, n in voc:
        bb = w.encode('utf-8'); o.write(struct.pack('<B', len(bb))); o.write(bb)
    o.write(np.array([1 if k in ('v', 'p') else 0 for w, k, n in voc], np.uint8).tobytes())
    o.write(q1.tobytes())
    o.write(struct.pack('<i', len(bk2))); o.write(off.astype('<i4').tobytes())
    o.write((bk2 & 0xFFFF).astype('<u2').tobytes()); o.write(q2.tobytes())
    o.write(struct.pack('<ii', len(uc), len(tk2)))
    o.write(uc.astype('<u4').tobytes()); o.write(cc.astype('<u2').tobytes())
    o.write((tk2 & 0xFFFF).astype('<u2').tobytes()); o.write(q3.tobytes())
import os; print('V', V, 'bi', len(bk2), 'tri', len(tk2), 'ctx', len(uc), 'MB', os.path.getsize(sys.argv[3]) / 1e6)
