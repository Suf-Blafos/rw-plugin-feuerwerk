# Erzeugt resources/batterie.jpg (2048x2048): Rohre mit Etikett (deutsch und englisch), Raketen, Kistenschild, Holzwolle
import numpy as np, cv2, math
from PIL import Image, ImageDraw, ImageFont
R=np.random.default_rng(7); S=2048; atlas=np.zeros((S,S,3),np.float32)
def rausch(h,w,sy,sx):
    a=R.random((max(2,int(h/sy)+2),max(2,int(w/sx)+2))).astype(np.float32); return cv2.resize(a,(w,h),interpolation=cv2.INTER_CUBIC)
def flecken(h,w): return (rausch(h,w,90,90)*.5+rausch(h,w,35,35)*.3+rausch(h,w,9,9)*.2)
def hexf(c): return np.array([c>>16&255,c>>8&255,c&255],np.float32)
def f(n,g):
    p={'s':'/usr/share/texmf/fonts/opentype/public/tex-gyre/texgyrebonum-bold.otf','c':'/usr/share/fonts/truetype/adf/GilliusADF-BoldCond.otf'}[n]; return ImageFont.truetype(p,g)
def stern(d,x,y,r,n,c,r2=.35,b=0):
    p=[]
    for k in range(2*n): a=math.pi*k/n+b; q=r if k%2==0 else r*r2; p.append((x+math.sin(a)*q,y-math.cos(a)*q))
    d.polygon(p,fill=c)
def mitte(d,x,y,s,ft,c): d.text((x,y),s,font=ft,fill=c,anchor='mm')
def altern(a,st=1.0):
    h,w=a.shape[:2]; m=flecken(h,w); a=a*(1-st*.3+st*.5*m)[...,None]; s=np.clip((rausch(h,w,14,14)-.78)*4,0,1)*st*.3; a=a*(1-s[...,None])+np.array([96,76,54],np.float32)*s[...,None]
    k=np.clip((rausch(h,w,6,26)-.88)*7,0,1)*st*.22; a=a*(1-k[...,None])+np.array([168,146,116],np.float32)*k[...,None]; return a*(.94+.12*R.random((h,w,1)).astype(np.float32))
# Rohre 680x640: gedecktes Papier, helles Etikett zweimal rundum; oben deutsch, darunter englisch
for en in (0,1):
  for i,(ton,dunkel,name,nr) in enumerate(((0x6B2A22,0x3E1512,('ROTGLUT','RED EMBER'),'No 3'),(0x343D42,0x1A2126,('NACHTSTERN','NIGHT STAR'),'No 5'),(0x7A5F3A,0x46341C,('GOLDREGEN','GOLDEN RAIN'),'No 7'))):
    im=Image.new('RGB',(680,640),tuple(int(v) for v in hexf(ton))); d=ImageDraw.Draw(im); du=tuple(int(v) for v in hexf(dunkel)); pap=(196,176,136)
    for y,h in ((16,10),(34,4),(596,10),(584,4)): d.rectangle([0,y,680,y+h],fill=(158,128,74))
    for x in (0,340):
        d.rectangle([x+34,130,x+306,500],fill=pap); d.rectangle([x+44,140,x+296,490],outline=du,width=4)
        mitte(d,x+170,184,('FEUERWERK','FIREWORKS')[en],f('s',34),du); d.line([x+70,212,x+270,212],fill=du,width=2)
        stern(d,x+170,300,74,12,tuple(int(v) for v in hexf(ton)),.42); stern(d,x+170,300,34,8,pap,.45); stern(d,x+82,248,12,5,du,.4); stern(d,x+258,248,12,5,du,.4); stern(d,x+82,356,12,5,du,.4); stern(d,x+258,356,12,5,du,.4)
        mitte(d,x+170,406,name[en],f('c',42 if len(name[en])<11 else 38),du); mitte(d,x+170,446,nr+('  ·  1 SCHUSS','  ·  1 SHOT')[en],f('c',25),du); mitte(d,x+170,470,('NUR IM FREIEN','OUTDOOR USE ONLY')[en],f('c',17),du)
    a=altern(np.asarray(im,np.float32)); y=np.arange(640,dtype=np.float32)[:,None,None]/640; a*=1.02-.5*np.clip((y-.72)/.28,0,1); a*=1-.55*np.clip((.05-y)/.05,0,1)**2
    atlas[en*640:en*640+640,i*680:(i+1)*680]=a
# Raketenkoerper 340x256 und Spitzen 170x256
for i,(ton,sp) in enumerate(((0x6B2A22,0x2B3942),(0x34454F,0x7C5E32),(0x7A5F3A,0x642720))):
    im=Image.new('RGB',(340,256),(176,154,114)); d=ImageDraw.Draw(im); c=tuple(int(v) for v in hexf(ton))
    for x in range(-260,340,68): d.polygon([(x,256),(x+30,256),(x+30+230,0),(x+230,0)],fill=c)
    d.rectangle([0,0,340,22],fill=(92,72,46)); atlas[1280:1536,i*340:(i+1)*340]=altern(np.asarray(im,np.float32),1.1)
    im=Image.new('RGB',(170,256),tuple(int(v) for v in hexf(sp))); d=ImageDraw.Draw(im); d.rectangle([0,226,170,240],fill=(158,128,74)); atlas[1280:1536,1020+i*170:1190+i*170]=altern(np.asarray(im,np.float32),.9)
# Kistenschilder 900x384
for en in (0,1):
    im=Image.new('RGB',(900,384),(190,169,128)); d=ImageDraw.Draw(im); du=(48,30,22); ro=(110,42,32)
    d.rectangle([14,14,885,369],outline=du,width=7)
    for x in (110,790): stern(d,x,150,70,12,ro,.42); stern(d,x,150,32,8,(190,169,128),.45)
    mitte(d,450,82,('GROSSES','GRAND')[en],f('s',40),ro); mitte(d,450,158,('FEUERWERK','FIREWORKS')[en],f('s',68),du); d.line([200,214,700,214],fill=du,width=3); mitte(d,450,250,('RAKETENBATTERIE  ·  9 SCHUSS','ROCKET BATTERY  ·  9 SHOTS')[en],f('c',46),du)
    d.rectangle([60,290,840,338],fill=ro); mitte(d,450,314,('VORSICHT!  NUR IM FREIEN ZÜNDEN  ·  ABSTAND HALTEN','DANGER!  OUTDOOR USE ONLY  ·  KEEP YOUR DISTANCE')[en],f('c',31),(205,186,146))
    a=altern(np.asarray(im,np.float32),1.15); X=np.minimum(np.arange(900),899-np.arange(900))[None,:]; Y=np.minimum(np.arange(384),383-np.arange(384))[:,None]; a*=(.7+.3*np.clip(np.minimum(X,Y)/26,0,1))[...,None]; atlas[1536:1920,en*900:en*900+900]=a
# Holzwolle 510x256
h=np.full((256,510,3),(38,28,18),np.float32)
for k in range(1000):
    x,y=R.random()*560-24,R.random()*300-24; w=R.random()*6.28; p=[]; dw=R.normal(0,.22)
    for _ in range(9): p.append([x,y]); x+=math.cos(w)*9; y+=math.sin(w)*9; w+=dw
    t=.35+.65*k/1000*R.uniform(.7,1.1); cv2.polylines(h,[np.array(p,np.int32)],False,tuple(float(v)*t for v in (176,146,98)),2,cv2.LINE_AA)
atlas[1280:1536,1530:2040]=h
# Rohrrand und Russ
atlas[1536:1920,1800:1924]=hexf(0x8C7352)*(.6+.6*rausch(384,124,3,30))[...,None]
atlas[1536:1920,1924:2048]=hexf(0x1A1612)*(.6+.8*flecken(384,124))[...,None]
Image.fromarray(np.clip(atlas,0,255).astype(np.uint8)).save('resources/batterie.jpg',quality=88)
