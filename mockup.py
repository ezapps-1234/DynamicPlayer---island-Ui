#!/usr/bin/env python3
# Usage: python3 mockup.py [ja|en]  -> docs/ui-mockup-<lang>.png
import sys, os
LANG = sys.argv[1] if len(sys.argv) > 1 else "ja"
T = {
 "ja": {
  "title":"Dynamic Island UIモックアップ（実アプリ寸法準拠）",
  "sub":"島 126×37dp / 展開 360×200dp ・ ダークデザイン",
  "titles":["① 収縮時の島（黒）","② 展開UI（LiquidGlass風）","③ 展開UI（黒背景）","④ 何も再生していない時"],
  "jacket":"ジャケット（タップでアプリを開く）","track":"曲名 / アーティスト",
  "seek":"再生位置バー（シーク可）1:21/3:00","prev":"前へ","play":"再生/停止","next":"次へ",
  "volume":"音量バー（小さめ）","island":"島 126×37dp（黒）タップで展開",
  "notes":["・再生中: 左にジャケット、右にイコライザ","・透明モードも選択可（設定）",
           "・配置/幅/高さ/角丸はスライダーで調整","・横画面では非表示"],
  "nothing":"何も再生していません","spotify":"Spotifyを開く","spotify_label":"タップでSpotify起動",
 },
 "en": {
  "title":"DynamicPlayer UI mockup (actual app dimensions)",
  "sub":"Island 126x37dp / Expanded 360x200dp - Dark design",
  "titles":["1. Collapsed island (black)","2. Expanded card (Liquid Glass)","3. Expanded card (black)","4. Nothing playing"],
  "jacket":"Artwork (tap to open app)","track":"Title / Artist",
  "seek":"Seek bar (draggable) 1:21/3:00","prev":"Prev","play":"Play/Pause","next":"Next",
  "volume":"Volume bar (small)","island":"Island 126x37dp (black), tap to expand",
  "notes":["- Playing: artwork left, equalizer right","- Transparent mode available (settings)",
           "- Position/width/height/corner via sliders","- Hidden in landscape"],
  "nothing":"Nothing is playing","spotify":"Open Spotify","spotify_label":"Tap to launch Spotify",
 },
}[LANG]
from PIL import Image, ImageDraw, ImageFont, ImageFilter
import math

SANS="/usr/share/fonts/opentype/noto/NotoSansCJK-Regular.ttc"
BOLD="/usr/share/fonts/opentype/noto/NotoSansCJK-Bold.ttc"
def F(sz,b=False): return ImageFont.truetype(BOLD if b else SANS,sz)

W,H=1600,1500
img=Image.new("RGB",(W,H),(24,24,28)); d=ImageDraw.Draw(img,"RGBA")
d.text((60,36),T["title"],font=F(40,True),fill=(255,255,255))
d.text((60,92),T["sub"],font=F(26),fill=(170,170,180))

PW,PH=660,600  # phone frame area incl labels
positions=[(60,150),(880,150),(60,830),(880,830)]
titles=T["titles"]

def rr(box,r,**kw): d.rounded_rectangle(box,radius=r,**kw)
def center_text(cx,y,s,font,fill):
    bb=d.textbbox((0,0),s,font=font); d.text((cx-(bb[2]-bb[0])/2,y),s,font=font,fill=fill)

def jacket(x,y,s,r=14):
    # gradient-ish album art
    for i in range(s):
        t=i/s
        col=(int(30+120*t),int(180-60*t),int(90+120*(1-t)))
        d.line([(x,y+i),(x+s,y+i)],fill=col)
    mask=Image.new("L",(s,s),0); md=ImageDraw.Draw(mask); md.rounded_rectangle([0,0,s,s],radius=r,fill=255)
    art=Image.new("RGBA",(s,s),(0,0,0,0))
    # rebuild gradient on art
    ad=ImageDraw.Draw(art)
    for i in range(s):
        t=i/s; ad.line([(0,i),(s,i)],fill=(int(20+140*t),int(190-80*t),int(80+140*(1-t)),255))
    ad.ellipse([s*0.55,s*0.12,s*0.88,s*0.45],fill=(255,255,255,70))
    ad.polygon([(s*0.42,s*0.38),(s*0.42,s*0.66),(s*0.66,s*0.52)],fill=(255,255,255,220))
    img.paste(art,(x,y),mask)

def eq(cx,cy,color=(60,220,120)):
    for i,h in enumerate([10,20,14,24]):
        x=cx+i*9; rr([x,cy-h//2,x+5,cy+h//2],2,fill=color)

def phone(px,py,title):
    d.text((px,py),title,font=F(30,True),fill=(255,255,255))
    # phone body 360x520 scaled 1.5 => 540x? keep 600x520 area
    x0,y0=px,py+52
    rr([x0,y0,x0+600,y0+520],44,fill=(38,44,58),outline=(90,95,110),width=3)
    # wallpaper gradient blobs
    for (cx,cy,r,col) in [(x0+120,y0+430,180,(70,60,140,90)),(x0+500,y0+120,160,(30,110,130,80)),(x0+430,y0+470,140,(140,60,90,70))]:
        d.ellipse([cx-r,cy-r,cx+r,cy+r],fill=col)
    d.text((x0+28,y0+18),"14:30",font=F(24,True),fill=(255,255,255,220))
    return x0,y0

def label(x,y,s,tx,ty):
    d.line([(x,y),(tx,ty)],fill=(255,200,80),width=2)
    d.ellipse([x-4,y-4,x+4,y+4],fill=(255,200,80))
    d.text((tx+6,ty-14),s,font=F(22),fill=(255,220,140))

def controls(cx,cy,playing=True):
    # prev
    d.polygon([(cx-118,cy),(cx-88,cy-18),(cx-88,cy+18)],fill=(255,255,255))
    d.rectangle([cx-126,cy-18,cx-118,cy+18],fill=(255,255,255))
    # play/pause circle
    d.ellipse([cx-34,cy-34,cx+34,cy+34],fill=(255,255,255))
    if playing:
        d.rectangle([cx-13,cy-16,cx-4,cy+16],fill=(10,10,12)); d.rectangle([cx+5,cy-16,cx+14,cy+16],fill=(10,10,12))
    else:
        d.polygon([(cx-10,cy-17),(cx-10,cy+17),(cx+18,cy)],fill=(10,10,12))
    # next
    d.polygon([(cx+118,cy),(cx+88,cy-18),(cx+88,cy+18)],fill=(255,255,255))
    d.rectangle([cx+118,cy-18,cx+126,cy+18],fill=(255,255,255))

def expanded(px,py,glass,label_all=False):
    x0,y0=phone(px,py,titles[1] if glass else titles[2])
    # card 360x200dp scaled x1.5 = 540x300, centered
    cx,cy=x0+300,y0+26
    card=[cx-270,cy,cx+270,cy+300]
    if glass:
        # translucent glass: light gradient overlay
        overlay=Image.new("RGBA",(540,300),(0,0,0,0)); od=ImageDraw.Draw(overlay)
        for i in range(300):
            t=i/300; od.line([(0,i),(540,i)],fill=(int(90+40*(1-t)),int(110+40*(1-t)),int(140+50*(1-t)),165))
        od.ellipse([-80,-160,340,20],fill=(255,255,255,38))
        mask=Image.new("L",(540,300),0); ImageDraw.Draw(mask).rounded_rectangle([0,0,540,300],radius=48,fill=255)
        img.paste(overlay,(int(card[0]),int(card[1])),mask)
        rr(card,48,outline=(255,255,255,150),width=2)
        rr([card[0]+3,card[1]+3,card[2]-3,card[3]-3],45,outline=(255,255,255,45),width=1)
    else:
        rr(card,48,fill=(5,5,7),outline=(55,55,60),width=2)
    # jacket 58dp=87px
    jacket(int(card[0]+27),int(card[1]+24),87,18)
    d.text((card[0]+135,card[1]+34),"Midnight Drive",font=F(30,True),fill=(255,255,255))
    d.text((card[0]+135,card[1]+76),"Neon Coast",font=F(25),fill=(190,195,205))
    # seek
    sx0,sx1,sy=card[0]+27,card[2]-27,card[1]+150
    rr([sx0,sy-4,sx1,sy+4],4,fill=(255,255,255,70))
    frac=81/180; rr([sx0,sy-4,sx0+(sx1-sx0)*frac,sy+4],4,fill=(255,255,255))
    d.ellipse([sx0+(sx1-sx0)*frac-9,sy-9,sx0+(sx1-sx0)*frac+9,sy+9],fill=(255,255,255))
    d.text((sx0,sy+14),"1:21 / 3:00",font=F(23),fill=(200,205,215))
    controls(cx,int(card[1]+225),True)
    # volume small
    vx0,vx1,vy=cx-105,cx+105,card[1]+278
    d.polygon([(vx0-30,vy-5),(vx0-20,vy-5),(vx0-12,vy-12),(vx0-12,vy+12),(vx0-20,vy+5),(vx0-30,vy+5)],fill=(255,255,255))
    d.arc([vx0-16,vy-9,vx0-2,vy+9],-60,60,fill=(255,255,255),width=2)
    rr([vx0,vy-3,vx1,vy+3],3,fill=(255,255,255,70)); rr([vx0,vy-3,vx0+(vx1-vx0)*0.6,vy+3],3,fill=(255,255,255,220))
    if label_all:
        label(card[0]+70,card[1]+60,T["jacket"],px+10,y0+395)
        label(card[0]+250,card[1]+50,T["track"],px+360,y0+395)
        label(sx0+200,sy,T["seek"],px+10,y0+440)
        label(cx-105,card[1]+225,T["prev"],px+440,y0+440)
        label(cx,card[1]+225,T["play"],px+490,y0+440)
        label(cx+105,card[1]+225,T["next"],px+580,y0+440)
        label(cx,vy,T["volume"],px+10,y0+485)

# 1 collapsed
px,py=positions[0]; x0,y0=phone(px,py,titles[0])
cx=x0+300
rr([cx-95,y0+22,cx+95,y0+78],28,fill=(0,0,0),outline=(60,60,66),width=2)  # 126x37dp x1.5
jacket(int(cx-82),int(y0+29),42,21)
eq(cx+38,y0+50)
label(cx,y0+50,T["island"],px+120,y0+150)
d.text((px+30,y0+210),T["notes"][0],font=F(24),fill=(230,230,235))
d.text((px+30,y0+252),T["notes"][1],font=F(24),fill=(230,230,235))
d.text((px+30,y0+294),T["notes"][2],font=F(24),fill=(230,230,235))
d.text((px+30,y0+336),T["notes"][3],font=F(24),fill=(230,230,235))

expanded(*positions[1],glass=True,label_all=True)
expanded(*positions[2],glass=False)

# 4 nothing playing
px,py=positions[3]; x0,y0=phone(px,py,titles[3])
cx=x0+300; card=[cx-270,y0+26,cx+270,y0+326]
rr(card,48,fill=(5,5,7),outline=(55,55,60),width=2)
center_text(cx,y0+70,"♪",F(64),fill=(120,125,135))
center_text(cx,y0+155,T["nothing"],F(28,True),fill=(255,255,255))
rr([cx-150,y0+215,cx+150,y0+285],35,fill=(30,215,96))
center_text(cx,y0+232,T["spotify"],F(30,True),fill=(0,0,0))
label(cx,y0+250,T["spotify_label"],px+330,y0+400)

os.makedirs(os.path.join(os.path.dirname(os.path.abspath(__file__)),"docs"),exist_ok=True)
out=os.path.join(os.path.dirname(os.path.abspath(__file__)),"docs",f"ui-mockup-{LANG}.png")
img.save(out)
print(out)
print("saved")
