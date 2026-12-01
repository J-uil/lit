# -*- coding: utf-8 -*-
import urllib.request, urllib.parse, http.cookiejar, io
BASE='http://localhost:8080'
out=[]
b=urllib.request.urlopen(BASE+'/', timeout=20).read().decode('utf-8','ignore')
out.append('home announceTitlePresent=%s e2eLeft=%s' % ('平台服务规范' in b, 'E2E' in b))

cj=http.cookiejar.CookieJar(); op=urllib.request.build_opener(urllib.request.HTTPCookieProcessor(cj))
try:
    r=op.open(BASE+'/admin/dashboard', timeout=20)
    out.append('anon admin -> %s url=%s' % (r.status, r.url))
except urllib.error.HTTPError as e:
    out.append('anon admin -> %s loc=%s' % (e.code, e.headers.get('Location')))
except Exception as e:
    out.append('anon admin -> %s' % e)

st=urllib.request.urlopen(BASE+'/orders', timeout=20).read().decode('utf-8','ignore')
out.append('orders e2eLeft=%s hasCompleted=%s' % ('E2E' in st, '已完成' in st))
io.open(r'C:\Users\23148\Doubao\chats\2026-11-05\new-chat\campus-order-platform\logs\last-check.txt','w',encoding='utf-8').write('\n'.join(out))
print('\n'.join(out))
