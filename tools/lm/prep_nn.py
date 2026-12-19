import numpy as np, unicodedata, collections
voc=[l.rstrip('\n').split('\t') for l in open('work/vocab.txt',encoding='utf-8')]
V=len(voc)
def strip(w):
    s=unicodedata.normalize('NFD',w.replace('đ','d').replace('Đ','D'))
    s=''.join(c for c in s if unicodedata.category(c)!='Mn')
    return unicodedata.normalize('NFC',s)
# stripped vocab: chi cho tu tieng Viet; tu khac giu nguyen
sid={'<s>':0,'<unk>':1,'<num>':2}; v2s=np.zeros(V,np.int32)
groups=collections.defaultdict(list)
for i,(w,k,n) in enumerate(voc):
    if i<3: v2s[i]=i; continue
    s=strip(w) if k in('v','p') else w
    if s not in sid: sid[s]=len(sid)
    v2s[i]=sid[s]
    if k in('v','p'): groups[sid[s]].append(i)
S=len(sid)
K=max(len(g) for g in groups.values())
print('V',V,'S',S,'maxcand',K, sorted(((len(g),s) for s,g in groups.items()),reverse=True)[:3])
np.save('work/v2s.npy',v2s)
with open('work/strip_vocab.txt','w',encoding='utf-8') as o:
    for s,i in sorted(sid.items(),key=lambda x:x[1]): o.write(s+'\n')
