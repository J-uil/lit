# -*- coding: utf-8 -*-
import urllib.request, urllib.parse, http.cookiejar, io
BASE='http://localhost:8080'
out=[]
cj=http.cookiejar.CookieJar(); op=urllib.request.build_opener(urllib.request.HTTPCookieProcessor(cj))
r=op.open(BASE+'/uploads/demo-student-card.svg', timeout=20)
out.append('svg status=%s ctype=%s len=%s' % (r.status, r.headers.get('Content-Type'), len(r.read())))
op.open(urllib.request.Request(BASE+'/login', data=urllib.parse.urlencode({'username':'admin','password':'admin123'}).encode()), timeout=30).read()
b=op.open(BASE+'/admin/auths', timeout=30).read().decode('utf-8','ignore')
out.append('auths page hasImg=%s cardPath=%s' % ('proof-img' in b, '/uploads/demo-student-card.svg' in b))
b=op.open(BASE+'/admin/dashboard', timeout=30).read().decode('utf-8','ignore')
out.append('dashboard ok=%s len=%s' % ('数据看板' in b, len(b)))
io.open(r'C:\Users\23148\Doubao\chats\2026-11-05\new-chat\campus-order-platform\logs\final-check.txt','w',encoding='utf-8').write('\n'.join(out))
print('\n'.join(out))
