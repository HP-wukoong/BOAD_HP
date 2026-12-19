import numpy as np, time
t0=time.time()
a = np.load('work/ids.npy'); N=len(a)
def merge(parts):
    k = np.concatenate([p[0] for p in parts]); c = np.concatenate([p[1] for p in parts])
    o = np.argsort(k, kind='stable'); k = k[o]; c = c[o]
    st = np.flatnonzero(np.r_[True, k[1:] != k[:-1]])
    return k[st], np.add.reduceat(c, st)
CH = 40_000_000
bi=[]; tri=[]
for s in range(0, N-2, CH):
    e = min(N, s+CH+2)
    x = a[s:e].astype(np.uint32)
    k2 = (x[:-1] << 16) | x[1:]
    m = (x[1:] > 1)
    u, c = np.unique(k2[m], return_counts=True); bi.append((u, c.astype(np.int64))); del k2, m
    x64 = x.astype(np.uint64)
    k3 = (x64[:-2] << 32) | (x64[1:-1] << 16) | x64[2:]
    m = (x[1:-1] > 1) & (x[2:] > 1)
    u, c = np.unique(k3[m], return_counts=True)
    keep = c >= 2                                  # bo trigram chi gap 1 lan trong 1 khuc (giam bo nho)
    tri.append((u[keep], c[keep].astype(np.int64))); del k3, m, x64
    if len(bi) >= 3: bi = [merge(bi)]
    if len(tri) >= 3: tri = [merge(tri)]
    print(s, time.time()-t0, flush=True)
bk, bc = merge(bi); tk, tc = merge(tri)
print('bi', len(bk), 'tri', len(tk), time.time()-t0)
np.savez('work/bi.npz', k=bk, c=bc); np.savez('work/tri.npz', k=tk, c=tc)
