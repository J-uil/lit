import urllib.request, urllib.parse, http.cookiejar, io, sys

base = 'http://localhost:8080'
cj = http.cookiejar.CookieJar()
opener = urllib.request.build_opener(urllib.request.HTTPCookieProcessor(cj))
data = urllib.parse.urlencode({'username': 'student01', 'password': '123456'}).encode()
out = []
try:
    resp = opener.open(urllib.request.Request(base + '/login', data=data), timeout=30)
    body = resp.read().decode('utf-8', 'ignore')
    out.append('login-follow status=%s url=%s len=%s indexHit=%s errHit=%s' % (
        resp.status, resp.url, len(body), '最新待接需求' in body, '页面走丢了' in body))
except urllib.error.HTTPError as e:
    body = e.read().decode('utf-8', 'ignore')
    out.append('login-follow HTTPError %s len=%s' % (e.code, len(body)))
    out.append('BODYHEAD=' + body[:600].replace('\n', ' ').replace('\r', ' '))

for path in ['/', '/orders', '/orders/new', '/orders/1', '/my/orders', '/my/history', '/my/auth', '/my/profile', '/announcements']:
    try:
        resp = opener.open(base + path, timeout=30)
        body = resp.read().decode('utf-8', 'ignore')
        out.append('%-14s %s len=%s' % (path, resp.status, len(body)))
    except urllib.error.HTTPError as e:
        out.append('%-14s ERR %s' % (path, e.code))

open(r'C:\Users\23148\Doubao\chats\2026-11-05\new-chat\campus-order-platform\logs\py-probe.txt', 'w', encoding='utf-8').write('\n'.join(out))
print('\n'.join(out))
