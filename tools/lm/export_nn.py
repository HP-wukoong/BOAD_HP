import numpy as np, pickle, struct, sys
P=pickle.load(open('work/nn.pkl','rb'))
sv=[l.rstrip('\n') for l in open('work/strip_vocab.txt',encoding='utf-8')]
S,E=P['ein'].shape; H=P['fw'].shape[1]//3; V=P['eout'].shape[0]
def q8(M):
    s=np.abs(M).max(1)/127.0; s[s==0]=1e-8
    return np.round(M/s[:,None]).clip(-127,127).astype(np.int8), s.astype('<f4')
with open(sys.argv[1],'wb') as o:
    o.write(b'VND1'); o.write(struct.pack('<4i',S,E,H,V))
    for w in sv:
        b=w.encode('utf-8')[:255]; o.write(struct.pack('<B',len(b))); o.write(b)
    qi,si=q8(P['ein']); o.write(si.tobytes()); o.write(qi.tobytes())
    for k in ['fw','fb','bw','bb','pw','pb']: o.write(P[k].astype('<f4').tobytes())
    qo,so=q8(P['eout']); o.write(so.tobytes()); o.write(qo.tobytes())
    o.write(P['bout'].astype('<f4').tobytes())
import os; print('S',S,'E',E,'H',H,'V',V,'MB',os.path.getsize(sys.argv[1])/1e6)
