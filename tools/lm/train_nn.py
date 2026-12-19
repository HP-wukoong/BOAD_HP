import numpy as np, jax, jax.numpy as jnp, optax, time, sys, pickle
STEPS=int(sys.argv[1]); B=128; T=32; E=64; H=128
v2s=np.load('work/v2s.npy'); V=len(v2s); S=int(v2s.max())+1
voc=[l.split('\t') for l in open('work/vocab.txt',encoding='utf-8')]
isvi=np.array([k in('v','p') for w,k,n in voc]); isvi[:3]=False
# bang ung vien theo dang bo dau
groups=[[] for _ in range(S)]
for i in range(3,V):
    if isvi[i]: groups[v2s[i]].append(i)
K=max(len(g) for g in groups)
cand=np.full((S,K),-1,np.int32)
for s,g in enumerate(groups): cand[s,:len(g)]=g
ncand=np.array([len(g) for g in groups])
# vi tri trong cand cua dap an
pos_in=np.zeros(V,np.int32)
for s,g in enumerate(groups):
    for j,i in enumerate(g): pos_in[i]=j
ids=np.load('work/ids.npy')
starts=np.flatnonzero(ids==0)
lens=np.diff(starts)-1
ok=np.flatnonzero((lens>=3))
ok=ok[:-1]
rng=np.random.default_rng(0)
def batch():
    sel=rng.choice(ok,B)
    X=np.zeros((B,T),np.int32); Y=np.zeros((B,T),np.int32); M=np.zeros((B,T),np.float32); L=np.zeros(B,np.int32)
    for b,si in enumerate(sel):
        s=starts[si]+1; n=min(lens[si],T)
        if lens[si]>T: s+=rng.integers(0,lens[si]-T+1)
        if rng.random()<0.5: n=rng.integers(1,n+1)     # cat bot ve phai: gia lap dang go do dang
        w=ids[s:s+n].astype(np.int64)
        X[b,:n]=v2s[w]; Y[b,:n]=pos_in[w]
        M[b,:n]=(isvi[w] & (ncand[v2s[w]]>1))
        L[b]=n
    return X,Y,M,L
key=jax.random.PRNGKey(0)
def init(k,shape,s=None):
    s=s or (1/np.sqrt(shape[0]));return jax.random.normal(k,shape)*s
ks=jax.random.split(key,12)
P={'ein':init(ks[0],(S,E),0.1),
   'fw':init(ks[1],(E+H,3*H)),'fb':jnp.zeros(3*H),
   'bw':init(ks[2],(E+H,3*H)),'bb':jnp.zeros(3*H),
   'pw':init(ks[3],(2*H,E)),'pb':jnp.zeros(E),
   'eout':init(ks[4],(V,E),0.1),'bout':jnp.zeros(V)}
candj=jnp.array(cand)
def gru(W,bias,x,h):
    z=jnp.concatenate([x,h],-1)@W+bias
    r=jax.nn.sigmoid(z[...,:H]); u=jax.nn.sigmoid(z[...,H:2*H])
    # bien the gon: ung vien tinh tu [x, r*h]
    return h
def cell(W,bias,x,h):
    zx=jnp.concatenate([x,h],-1)
    g=zx@W[:, :2*H]+bias[:2*H]
    r=jax.nn.sigmoid(g[...,:H]); u=jax.nn.sigmoid(g[...,H:])
    c=jnp.tanh(jnp.concatenate([x,r*h],-1)@W[:,2*H:]+bias[2*H:])
    return u*h+(1-u)*c
def forward(P,X,L):
    x=P['ein'][X]                      # B,T,E
    mask=(jnp.arange(T)[None,:]<L[:,None]).astype(jnp.float32)
    def fstep(h,inp):
        xt,mt=inp; hn=cell(P['fw'],P['fb'],xt,h); h=mt[:,None]*hn+(1-mt[:,None])*h; return h,h
    h0=jnp.zeros((X.shape[0],H))
    _,hf=jax.lax.scan(fstep,h0,(x.transpose(1,0,2),mask.T))
    _,hb=jax.lax.scan(fstep_b:=(lambda h,inp:(lambda hn:( (inp[1][:,None]*hn+(1-inp[1][:,None])*h), (inp[1][:,None]*hn+(1-inp[1][:,None])*h)))(cell(P['bw'],P['bb'],inp[0],h))),h0,(x.transpose(1,0,2)[::-1],mask.T[::-1]))
    hb=hb[::-1]
    hcat=jnp.concatenate([hf,hb],-1).transpose(1,0,2)   # B,T,2H
    q=jnp.tanh(hcat@P['pw']+P['pb'])                     # B,T,E
    c=candj[X]                                           # B,T,K
    cm=c>=0; cc=jnp.maximum(c,0)
    lo=jnp.einsum('bte,btke->btk',q,P['eout'][cc])+P['bout'][cc]
    lo=jnp.where(cm,lo,-1e9)
    return lo
def loss(P,X,Y,M,L):
    lo=forward(P,X,L)
    lp=jax.nn.log_softmax(lo,-1)
    nll=-jnp.take_along_axis(lp,Y[...,None],-1)[...,0]
    return (nll*M).sum()/jnp.maximum(M.sum(),1), ((jnp.argmax(lo,-1)==Y)*M).sum()/jnp.maximum(M.sum(),1)
opt=optax.chain(optax.clip_by_global_norm(1.0),optax.adam(optax.cosine_decay_schedule(3e-3,STEPS,0.05)))
st=opt.init(P)
@jax.jit
def step(P,st,X,Y,M,L):
    (l,acc),g=jax.value_and_grad(loss,has_aux=True)(P,X,Y,M,L)
    u,st=opt.update(g,st,P); return optax.apply_updates(P,u),st,l,acc
t0=time.time(); al=aa=0
for i in range(1,STEPS+1):
    X,Y,M,L=batch()
    P,st,l,acc=step(P,st,X,Y,M,L); al+=float(l); aa+=float(acc)
    if i%200==0:
        print(i,round(al/200,4),round(aa/200,4),round(time.time()-t0),flush=True); al=aa=0
        if i%2000==0: pickle.dump({k:np.array(v) for k,v in P.items()},open('work/nn.pkl','wb'))
pickle.dump({k:np.array(v) for k,v in P.items()},open('work/nn.pkl','wb'))
