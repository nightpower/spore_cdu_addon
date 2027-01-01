"""Draws the cocoon, its view from the inside, the bone spikes and the heartbeat wave.
Run from the project folder: python art/skill_effects.py [preview.png]"""
import sys
import numpy as np
from PIL import Image
from spore_palette import RAMPS, snap
T='src/main/resources/assets/sporeaddon/textures/entity/mutation/'
GUI='src/main/resources/assets/sporeaddon/textures/gui/'
G=np.random.RandomState(11).rand(64,64)
def noise(x,y,o=0):
    x=x+o*7.3+40; y=y+o*3.1+40; i=int(np.floor(x)); j=int(np.floor(y)); a=x-i; b=y-j; a=a*a*(3-2*a); b=b*b*(3-2*b)
    g=lambda p,q:G[p%64,q%64]
    return (g(i,j)*(1-a)+g(i+1,j)*a)*(1-b)+(g(i,j+1)*(1-a)+g(i+1,j+1)*a)*b
def ramp(stops,t):
    t=min(max(t,0),1)*(len(stops)-1); i=min(int(t),len(stops)-2); f=t-i
    return np.array(stops[i],float)*(1-f)+np.array(stops[i+1],float)*f
FL,TH,BO,CAP=RAMPS['flesh'],RAMPS['thread'],RAMPS['bone'],RAMPS['cap']
def scute(a,b,o):
    """a across -1 to 1, b down 0 to 1. Colour and whether a crack runs here"""
    rings=b+.28*a*a+(noise(a*3,b*4,o)-.5)*.18
    t=.22+.45*b+.22*(1-abs(a))+(.13 if int(rings*9)%2 else 0)+(noise(a*7,b*9,o+1)-.5)*.3
    c=ramp(FL,t)
    if b>.88 or abs(a)>.9: c=ramp(TH,.35+.6*noise(a*6,b*6,o+2))      # a worn, paler rim
    if b<.1: c=ramp(FL,.02)
    if noise(a*5,b*6,o+3)>.83: c=np.array(CAP[1],float)
    crack=abs(noise(a*2.2+noise(a*4,b*4,o+5),b*2.6,o+4)-.5)
    return c,crack
# four scutes of 32x32
S=np.zeros((64,64,4),np.uint8); L=S.copy()
for y in range(64):
    for x in range(64):
        k=x//32+2*(y//32); c,crack=scute((x%32+.5)/16-1,(y%32+.5)/32,k*11)
        S[y,x]=[*np.clip(c,0,255).astype(int),255]
        if crack<.05: L[y,x]=[*(RAMPS['bile'][4] if crack<.02 else RAMPS['bile'][2]),255 if crack<.025 else 150]
Image.fromarray(snap(S,'flesh','thread','cap')).save(T+'cocoon.png'); Image.fromarray(L).save(T+'cocoon_glow.png')
# bone: light edges at the top, flesh where it comes out of the ground
P=np.zeros((32,16,4),np.uint8)
for y in range(32):
    for x in range(16):
        up=1-(y+.5)/32; n=noise(x*.55,y*.16,2)
        c=ramp([*TH[2:],*BO],.3+.75*up+(n-.5)*.7)
        if noise(x*.9,y*.12,5)>.74: c=ramp(TH,.5)                     # long cracks
        if up<.2+.12*noise(x*.6,0,7): c=ramp(FL,.2+.7*n)
        P[y,x]=[*np.clip(c,0,255).astype(int),255]
Image.fromarray(snap(P,'bone','thread','flesh')).save(T+'bone_spike.png')
# the wave: threads that reach up from a bright line on the ground. Repeats to the sides
W=np.zeros((32,64,4),np.uint8)
for x in range(64):
    w=x/64*2*np.pi; n=noise(3+2.6*np.cos(w),3+2.6*np.sin(w),3); m=noise(8+7*np.cos(w),8+7*np.sin(w),4)
    tall=3+27*(.45*n+.55*m)**1.6
    for y in range(32):
        up=31-y
        if up<=tall and (up<3 or m>.38 or noise(x*.8,y*.4,8)>.62):
            f=1-up/tall; W[y,x]=[*ramp(TH,.35+.65*f).astype(int),int(40+215*f)]
a=W[...,3].copy(); W=snap(W,'thread'); W[...,3]=a
Image.fromarray(W).save(T+'heart_wave.png')
# from the inside: scutes close in from the edges, the middle stays free
X,Y=480,270; O=np.zeros((Y,X,4),np.uint8); OG=O.copy(); ROWS=4
order=np.full((Y,X),-1.); N=26
yy,xx=np.mgrid[0:Y,0:X]; px=(xx+.5)/X*2-1; py=(yy+.5)/Y*2-1
# a rounded rectangle instead of an ellipse keeps the corners closed and the middle wide
rad=(np.abs(px)**3.2+np.abs(py)**3.2)**(1/3.2); ang=np.arctan2(py,px)
for y in range(Y):
    for x in range(X):
        r=rad[y,x]
        for row in range(ROWS-1,-1,-1):
            pos=(ang[y,x]/(2*np.pi)*N+.5*(row%2)); k=int(np.floor(pos)); a=(pos-k)*2-1
            tipr=1.02-.095*(ROWS-1-row)+.02*noise(k*1.7,row*3,9)-0.02
            b=1-(r-(tipr+.06*a*a))/.17                                 # 1 at the tip that points to the middle
            # the lower rows reach further in, the outer ones hang over them
            if b<=1 and tipr>order[y,x]:
                    order[y,x]=tipr; c,crack=scute(a,min(1,max(0,b)),(k*5+row*3)%23)
                    shade=.3+.5*max(0,min(1,(1.05-r)/.42))
                    O[y,x]=[*np.clip(c*(.62+.3*shade),0,255).astype(int),255]
                    OG[y,x]=[*(RAMPS['bile'][4] if crack<.02 else RAMPS['bile'][2]),235 if crack<.03 else 130] if crack<.045 else [0,0,0,0]
Image.fromarray(snap(O,'flesh','thread','cap')).save(GUI+'cocoon.png'); Image.fromarray(OG).save(GUI+'cocoon_glow.png')
if len(sys.argv)>1:
    o=Image.new('RGB',(1500,900),(96,120,104)); 
    def put(path,x,y,k,over=None):
        im=Image.open(path).convert('RGBA')
        if over: im.alpha_composite(Image.open(over))
        im=im.resize((im.width*k,im.height*k),0); o.paste(im,(x,y),im)
    put(T+'cocoon.png',10,10,5); put(T+'cocoon.png',340,10,5,T+'cocoon_glow.png'); put(T+'bone_spike.png',680,10,10); put(T+'heart_wave.png',860,10,9)
    put(GUI+'cocoon.png',10,345,1); put(GUI+'cocoon.png',500,345,2,GUI+'cocoon_glow.png')
    o.save(sys.argv[1])
