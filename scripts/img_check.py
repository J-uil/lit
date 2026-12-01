# -*- coding: utf-8 -*-
import urllib.request, io
BASE='http://localhost:8080'
out=[]
for p in ['/images/hero-campus.jpg','/images/cat-take.jpg','/images/cat-run.jpg','/images/cat-write.jpg','/images/cat-other.jpg','/images/auth-bg.jpg']:
    try:
        r=urllib.request.urlopen(BASE+p, timeout=15)
        out.append('%s -> %s %s %dB' % (p, r.status, r.headers.get('Content-Type'), len(r.read())))
    except Exception as e:
        out.append('%s -> ERR %s' % (p, e))
for page in ['/', '/login', '/orders/7']:
    try:
        b=urllib.request.urlopen(BASE+page, timeout=20).read().decode('utf-8','ignore')
        out.append('%s -> 200 len=%d hasImgRef=%s' % (page, len(b), ('/images/' in b)))
    except Exception as e:
        out.append('%s -> ERR %s' % (page, e))
io.open(r'C:\Users\23148\Doubao\chats\2026-11-05\new-chat\campus-order-platform\logs\img-check.txt','w',encoding='utf-8').write('\n'.join(out))
print('\n'.join(out))
