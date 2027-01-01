"""Draws the chitin, the burst flesh, its tentacles and the fungi. Run from the project folder: python art/mutation_skins.py [preview.png]"""
import sys
import numpy as np
from PIL import Image
from spore_palette import RAMPS, snap
T='src/main/resources/assets/sporeaddon/textures/entity/mutation/'
K=2
rng=np.random.RandomState(7)
G=rng.rand(40,40,40)
def noise(p,f,o=0):
    q=p*f+50+o*7.3; i=np.floor(q).astype(int); t=q-i; t=t*t*(3-2*t); r=0
    for a in (0,1):
        for b in (0,1):
            for c in (0,1):
                w=(t[0] if a else 1-t[0])*(t[1] if b else 1-t[1])*(t[2] if c else 1-t[2])
                r+=w*G[(i[0]+a)%40,(i[1]+b)%40,(i[2]+c)%40]
    return r
# name: u,v,w,h,d and where the box starts in the space of the whole body (y down, feet at 24)
PARTS={'head':(0,0,8,8,8,(-4,-8,-4)),'body':(16,16,8,12,4,(-4,0,-2)),'arm':(40,16,4,12,4,(-8,0,-2)),'slim':(40,32,3,12,4,(-7,0,-2)),'leg':(0,16,4,12,4,(-4,12,-2))}
def faces(u,v,w,h,d):
    yield 'up',u+d,v,w,d
    yield 'down',u+d+w,v,w,d
    yield 'right',u,v+d,d,h
    yield 'front',u+d,v+d,w,h
    yield 'left',u+d+w,v+d,d,h
    yield 'back',u+2*d+w,v+d,w,h
def pixels():
    for n,(u,v,w,h,d,o) in PARTS.items():
        for f,fu,fv,fw,fh in faces(u,v,w,h,d):
            for py in range(fh*K):
                for px in range(fw*K):
                    a=(px+.5)/K; b=(py+.5)/K
                    if f=='up': p=(a,0,d-b); s=a+d
                    elif f=='down': p=(a,h,d-b); s=a+d
                    elif f=='right': p=(0,b,d-a); s=a
                    elif f=='front': p=(a,b,0); s=d+a
                    elif f=='left': p=(w,b,a); s=d+w+a
                    else: p=(w-a,b,d); s=2*d+w+a
                    yield n,f,fu*K+px,fv*K+py,np.array([p[i]+o[i] for i in range(3)],float),s,p[1]/h,(w,h,d),a,b
def ramp(stops,t):
    t=min(max(t,0),1)*(len(stops)-1); i=min(int(t),len(stops)-2); f=t-i
    return np.array(stops[i])*(1-f)+np.array(stops[i+1])*f
def put(im,x,y,c,a=255): im[y,x]=[*np.clip(c,0,255).astype(int),a]
CH=RAMPS['flesh']
FL=RAMPS['flesh'][:6]   # the same flesh, only deeper in the shade
chitin=np.zeros((128,128,4),np.uint8); flesh=chitin.copy(); glow=chitin.copy(); field=np.ones((128,128))*9; patch=np.ones((128,128))*-9; root=np.zeros((128,128)); rootc=np.zeros((128,128,3)); gap=np.zeros((128,128)); high=np.zeros((128,128)); pauldron=high.copy(); room=high.copy()
for n,f,x,y,p,s,r,(w,h,d),a,b in pixels():
    # overlapping scutes: each row hangs over the next, seams shifted by half
    flat=f in('up','down')
    yy=(p[2]+20 if flat else p[1]+20)+ (noise(p,.35,1)-.5)*1.2
    H,W=2.6,4.0
    row=int(np.floor(yy/H)); cx=(s+(row%2)*W/2+ (noise(p,.3,2)-.5)*.8)/W; fx=cx-np.floor(cx); arch=(abs(fx-.5)*2)**2*.45
    fy=(yy/H-row)+arch; 
    if fy>=1: fy-=1; row+=1; cx=(s+(row%2)*W/2)/W; fx=cx-np.floor(cx)
    edge=abs(fx-.5)*2
    t=.30+.42*fy+ (noise(p,1.9,3)-.5)*.42
    if fy<.16: t=.02+.1*noise(p,2,4)
    elif fy>.84: t=.86+(noise(p,2,5)-.5)*.3
    if fy<.16: gap[y,x]=max(gap[y,x],.5*(noise(p,.9,9)>.25))
    if edge>.88 and fy>.16: t*=.45
    c=ramp(CH,t)
    if fy<.16 and noise(p,1.1,6)>.63: c=np.array(RAMPS['cap'][2],float); gap[y,x]=1   # raw flesh shines through
    if f=='down': c*=.75
    face=n=='head' and f=='front'
    if face:
        if 3.5<=b<5.0 and (1<=a<3.2 or 4.8<=a<7): c=None           # the eyes stay free
        elif 3.0<=b<5.5 and (.5<=a<3.7 or 4.3<=a<7.5): c=ramp(CH,.04+.1*noise(p,2,8))
        if b>6 and int(a*K)%3==0: c=ramp(CH,.95) if b<7 else ramp(CH,.1)  # mandibles
    if c is not None: put(chitin,x,y,c)
    # the chitin sits in patches: one shoulder and the chest below it, the spine, the outside of the arms, the shins
    spots={'head':[((-4,-6.5,1.5),3.4),((1,-8,3),3),((3.6,-1,2.5),2.2)],'body':[((-3,2,-2),3.6),((2.4,7.5,-2),2.5),((0,4,2),3.6),((-2,10.5,1.5),2.3),((4,1,0),2.2),((3,2.4,-2),2),((-.5,10.6,-2),1.9)],
      'arm':[((-7.5,1,0),3.7),((-8,7.5,.5),2.7),((-5,10.6,-2),1.6)],'slim':[((-6.5,1,0),3.7),((-7,7.5,.5),2.7),((-5,10.6,-2),1.6)],'leg':[((-4,14.5,-.5),2.8),((-2.6,20.5,-1.6),3),((-1.5,17,2),2),((-1.6,14,-2),1.7)]}[n]
    near=max(R-np.linalg.norm(p-np.array(c0)) for c0,R in spots)
    patch[y,x]=near+(noise(p,.55,31)-.5)*3+(noise(p,1.7,32)-.5)*1.1
    if face:
        # a mask that closes level by level: a cheek and a temple, then that half with the brow and the jaw, in the end all but the eyes and a cheek
        ja,jb=a+(noise(p,.9,61)-.5)*1.8,b+(noise(p,.9,62)-.5)*1.6
        one=ja<2.1 and jb>4.9 or ja<2.6 and jb<1.5
        two=ja<3.7 or jb<1.9 and ja<6.6 or jb>6.7
        three=not(ja>5 and 5.1<jb<6.5)
        patch[y,x]=2 if one else .3 if two else -.16 if three else -1.4
        if c is None: patch[y,x]=-9
    root[y,x]=abs(noise(p+noise(p,.8,34)*1.2,.75,33)-.5); rootc[y,x]=ramp(RAMPS['thread'],noise(p,1.5,35)*1.1)
    # how far the scutes stand out, in units of the model: they rise towards the lower edge, which hangs over the next row
    hi=.12 if fy<.16 else .28+.62*fy-.28*edge**2+(noise(p,1.5,41)-.5)*.1
    if n in('arm','slim'): pauldron[y,x]=max(0,1-np.linalg.norm(p-np.array((-8 if n=='arm' else -7,.5,0)))/3.6)   # a pauldron
    # where parts of the body touch there is no room
    tight={('body','right'):.2,('body','left'):.2,('body','down'):.12,('arm','left'):.2,('slim','left'):.2,('arm','down'):.3,('slim','down'):.3,('leg','left'):.1,('leg','up'):.1,('leg','down'):.1,('head','down'):.1}
    if face: hi=.12 if 3<=b<5.5 and .5<=a<7.5 else hi+(.25 if 2.2<=b<3 else 0)   # the sockets lie deep below the brow
    high[y,x]=max(hi,.12); room[y,x]=tight.get((n,f),2 if n in('arm','slim') else 1 if face else 1.4)
    # braided muscle, strands run down and twist
    q=p+np.array([(noise(p,.45,11)-.5)*3.4,(noise(p,.3,12)-.5)*3,(noise(p,.45,13)-.5)*3.4])
    strand=abs(np.sin((s+ (q[0]-p[0])*1.1 + p[1]*.38)*2.1))
    t=.12+.62*strand*(.55+.6*noise(p,.9,14))+(noise(p,2.4,15)-.5)*.22
    if strand>.93 and noise(p,1.3,16)>.5: t=.95
    put(flesh,x,y,ramp(FL,t))
    crack=abs(noise(q*np.array([1,.55,1]),.62,17)-.5)
    hot=max(0,1-crack/.055)*(noise(p,.33,18)>.46)
    if hot>.15:
        put(glow,x,y,ramp([RAMPS['cap'][1],RAMPS['cap'][2],RAMPS['thread'][3],RAMPS['thread'][4]],hot),int(90+165*hot))
        flesh[y,x,:3]=(flesh[y,x,:3]*.5+np.array(RAMPS['cap'][1])*.5).astype(np.uint8)
    field[y,x]=(r if not flat else (0 if f=='up' else 1))*.66+noise(p,.75,19)*.25+noise(p,2.2,20)*.09
levels=[]
# from a thin crust to a heavy shell: thickness of the scutes, height of the pauldrons, step between heights
THICK={1:(.42,.12,.08),2:(.95,.5,.15),3:(1.55,1,.15)}
for lv,lim in((1,.55),(2,-.15),(3,-.55)):
    o=chitin.copy(); on=(patch>lim)&(chitin[...,3]>0); o[~on]=0
    rim=(patch>lim)&(patch<lim+.38)&on; o[rim,:3]=(o[rim,:3]*.35).astype(np.uint8)
    web=~on&(patch>lim-1.5)&(root<.085*(1+(patch-lim)/1.5*.85)); o[web,:3]=rootc[web]; o[web,3]=255
    print('level',lv,'covers',round(on.sum()/(chitin[...,3]>0).sum(),2)); levels.append(o)
    o=snap(o,'flesh','cap','thread'); levels[-1]=o
    Image.fromarray(o).save(T+f'chitin_skin_{lv}.png')
    # what lights up with the heartbeat: the flesh between the scutes
    lit=np.zeros_like(o); m2=on&~rim&(gap>0); lit[m2,:3]=np.where(gap[m2][:,None]>.9,RAMPS['thread'][4],RAMPS['cap'][2]); lit[m2,3]=np.where(gap[m2]>.9,255,190)
    hm=np.zeros_like(o); thick,shoulder,step=THICK[lv]; hv=np.minimum(high*thick+pauldron*shoulder,room); hv=np.where(rim,hv*.5,hv); hv=np.where(web,.1,hv)
    hm[...,0]=np.maximum(np.round(hv/step)*step*100,8); hm[...,3]=o[...,3]   # red: height in hundredths
    Image.fromarray(hm).save(T+f'chitin_height_{lv}.png')
    Image.fromarray(lit).save(T+f'chitin_glow_{lv}.png')
# mushrooms, shelves and bulbs in the colours of Spore's own fungi, 32x16 units
F=np.zeros((32,64,4),np.uint8)
def box(u,v,w,h,d,top,side,under):
    for f,fu,fv,fw,fh in faces(u,v,w,h,d):
        for j in range(int(fh*K)):
            for i in range(int(fw*K)):
                col=(top if f=='up' else under if f=='down' else side)(i/(fw*K-1 or 1),j/(fh*K-1 or 1),f)
                q=rng.rand(); F[int(fv*K)+j,int(fu*K)+i]=[*np.clip(np.array(col)*(.9+.2*q),0,255).astype(int),255]
red=RAMPS['cap']; pale=RAMPS['mycelium']; flesh2=RAMPS['stalk']
dist=lambda a,b:min(1,np.hypot(a-.5,b-.5)*2)
box(0,0,1,2,1,lambda a,b,f:flesh2[1],lambda a,b,f:ramp(flesh2,1-b*.8),lambda a,b,f:flesh2[0])
box(4,0,1,2,1,lambda a,b,f:pale[1],lambda a,b,f:ramp(pale,.9-b*.7),lambda a,b,f:pale[0])
box(8,0,2,2,2,lambda a,b,f:ramp(red,.75-.3*a),lambda a,b,f:ramp(RAMPS['bulb'],.9-b*.8-.2*a),lambda a,b,f:RAMPS['bulb'][0])
box(0,4,3,1,3,lambda a,b,f:ramp(red,1-.75*dist(a,b)),lambda a,b,f:ramp(red,.45-.4*b),lambda a,b,f:flesh2[2] if int(a*5)%2 else flesh2[0])
box(12,4,2,1,2,lambda a,b,f:ramp(red,1-.3*a),lambda a,b,f:ramp(red,.75-.4*b),lambda a,b,f:flesh2[0])
shelf=lambda a,b,f:pale[3] if b<.3 else ramp(red,.85) if b<.6 else ramp(red,.25)     # the outer edge is pale
edge=lambda a,b,f:pale[3] if b<.5 else pale[1]
gill=lambda a,b,f:pale[2] if int(a*7)%2 else pale[0]
box(0,9,4,1,2,shelf,edge,gill); box(12,9,3,1,2,shelf,edge,gill)
F=snap(F,'cap','mycelium','stalk','bulb')
Image.fromarray(F).save(T+'fungi.png')
m=field<8; field[m]=(field[m]-field[m].min())/(field[m].max()-field[m].min())
def frame(i,mask):
    for name,im in(('flesh',flesh),('glow',glow)):
        o=im.copy(); o[~mask]=0
        if name=='flesh':
            # a wet dark rim at the edge of the wave
            e=mask&~(np.roll(mask,1,0)&np.roll(mask,-1,0)&np.roll(mask,1,1)&np.roll(mask,-1,1))&m; 
            if i!=6: o[e&(o[...,3]>0),:3]=RAMPS['flesh'][0]
        Image.fromarray(snap(o,*(('flesh','cap') if name=='flesh' else ('cap','thread')))).save(f'{T}burst_{name}_{i}.png')
for i in range(1,7): frame(i,m&(field<=i/6+1e-6))
for i in range(1,6): frame(6+i,m&(field>i/6))
# tentacles of the growth in the layout of tentacle.png
base=Image.open(T+'tentacle.png').convert('RGBA'); A=np.array(base); out=np.zeros_like(A); gl=np.zeros_like(A)
for y in range(A.shape[0]):
    for x in range(A.shape[1]):
        if not A[y,x,3]: continue
        p=np.array([x*.5,y*.5,3.]); tip=x>=40
        t=.12+.4*noise(p,.9,21)+(.22 if (y+x//3)%4==0 else 0)
        c=ramp(FL,t) if not tip else ramp([RAMPS['flesh'][1],RAMPS['flesh'][5],RAMPS['stalk'][2]],noise(p,1.2,22)+.1)
        out[y,x]=[*c.astype(int),255]
        if not tip and noise(p,.5,23)>.66: gl[y,x]=[*RAMPS['cap' if noise(p,1.2,24)<.6 else 'thread'][2 if noise(p,1.2,24)<.6 else 3],230]
out=snap(out,'flesh','stalk')
Image.fromarray(out).save(T+'burst_tentacle.png'); Image.fromarray(gl).save(T+'burst_tentacle_glow.png')
# the heart in the chest: lobes and brim of a mushroom above, a fleshy body below. 64x16 units
H=np.zeros((32,128,4),np.uint8); HG=H.copy()
def organ(u,v,w,h,d,kind):
    for f,fu,fv,fw,fh in faces(u,v,w,h,d):
        for y in range(int(round(fv*K)),int(np.ceil((fv+fh)*K))):
            for x in range(int(round(fu*K)),int(np.ceil((fu+fw)*K))):
                b=(y+.5-fv*K)/(fh*K); q=np.array([x*.5,y*.5,3+u*.37]); k=noise(q,1.3,51); crack=abs(noise(q,.85,52)-.5)
                side=f not in('up','down'); lit=None
                if kind=='lobe': c=ramp(RAMPS['cap'],(1-.55*b if side else 1 if f=='up' else .1)*(.55+.6*k)); lit=crack<.05
                elif kind=='brim':
                    c=ramp(RAMPS['cap'],.25+.5*k) if f!='down' else RAMPS['stalk'][2 if x%2 else 0]
                    if side and b>.5: c=RAMPS['stalk'][1+(x%2)]
                    lit=(f=='down' or side and b>.5) and x%2==1
                elif kind=='body': c=ramp(RAMPS['flesh'],(.85-.55*b if side else .2)+(k-.5)*.5+(.2 if (x+int(noise(q,.7,53)*4))%4==0 else 0)); lit=crack<.065
                elif kind=='tube': c=ramp(RAMPS['stalk'],.85-.6*b if side else 0)
                else: c=ramp(RAMPS['thread'],.1+.6*k+(.2 if x%2 else 0)); lit=k>.62
                H[y,x]=[*np.array(c).astype(int),255]
                if lit: HG[y,x]=[*RAMPS['thread'][4 if k>.45 else 3],255]
for a in((0,0,3,2.2,2.4,'lobe'),(12,0,2.8,2,2.2,'lobe'),(0,5,6.6,1,3,'brim'),(24,0,2,.8,1.6,'lobe'),(20,5,4,2,2.4,'body'),(34,5,2.8,1.6,1.8,'body'),
          (44,5,1.4,1.4,1.2,'body'),(34,0,1,1.6,1,'tube'),(40,0,1.8,.8,1.8,'lobe'),(50,5,.7,4,.5,'root')): organ(*a)
Image.fromarray(snap(H,'cap','flesh','stalk','thread')).save(T+'heart.png'); Image.fromarray(HG).save(T+'heart_glow.png')
# older pictures that stand next to these
for name,ramps in(('growths',('flesh','cap','stalk','bone')),('tentacle',('flesh','cap','stalk','bone')),('../../gui/burst_bar',('flesh','bile','stalk'))):
    Image.fromarray(snap(Image.open(T+name+'.png').convert('RGBA'),*ramps)).save(T+name+'.png')
# preview: front and back of a flat figure
def fig(t,slim=False):
    t=Image.fromarray(t) if isinstance(t,np.ndarray) else t; c=Image.new('RGBA',(72,64),(96,100,104,255))
    def g(u,v,w,h): return t.crop((u*K,v*K,(u+w)*K,(v+h)*K))
    for ox,hu,bu,au,lu in((0,8,20,44,4),(20,24,32,52,12)):
        for im,x,y in((g(hu,8,8,8),4,0),(g(bu,20,8,12),4,8),(g(au,20,4,12),0,8),(g(au,20,4,12).transpose(0),12,8),(g(lu,20,4,12),4,20),(g(lu,20,4,12).transpose(0),8,20)): c.alpha_composite(im,((x+ox)*K,y*K))
    return c
L=[fig(levels[0]),fig(levels[1]),fig(levels[2])]
for i in(6,): x=fig(np.array(Image.open(f'{T}burst_flesh_{i}.png'))); x2=fig(np.array(Image.open(f'{T}burst_glow_{i}.png'))); f=Image.fromarray(np.where((np.array(x2)[...,:3]!=(96,100,104)).any(-1)[...,None],np.array(x2),np.array(x))); L.append(f)
o=Image.new('RGB',(72*6*4+30,64*6),(40,40,44))
for i,x in enumerate(L): o.paste(x.resize((72*6,64*6),0).convert('RGB'),(i*(72*6+10),0))
if len(sys.argv)>1: o.save(sys.argv[1])
