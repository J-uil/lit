# -*- coding: utf-8 -*-
import urllib.request, urllib.parse, http.cookiejar, re, io
BASE = 'http://localhost:8080'
cj = http.cookiejar.CookieJar()
op = urllib.request.build_opener(urllib.request.HTTPCookieProcessor(cj))
op.open(urllib.request.Request(BASE + '/login', data=urllib.parse.urlencode({'username':'admin','password':'admin123'}).encode()), timeout=30)

body = op.open(BASE + '/admin/dashboard', timeout=30).read().decode('utf-8','ignore')
out = []
for name in ['dayLabels', 'dayValues', 'statusChart', 'categoryChart']:
    m = re.search(r'var %s = (.{0,160});' % name, body)
    out.append('%s -> %s' % (name, m.group(1) if m else 'NOT FOUND'))
m = re.search(r'<div id="chartDays"', body)
out.append('chartDays div=%s echartsScript=%s' % (bool(m), '/js/echarts.min.js' in body))

det = op.open(BASE + '/admin/orders/10', timeout=30).read().decode('utf-8','ignore')
out.append('admin order detail timeline items=%d hasViolationPanel=%s' % (det.count('tl-item'), '风险管理' in det))
io.open(r'C:\Users\23148\Doubao\chats\2026-11-05\new-chat\campus-order-platform\logs\chart-check.txt','w',encoding='utf-8').write('\n'.join(out))
print('\n'.join(out))
