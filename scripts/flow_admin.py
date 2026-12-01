# -*- coding: utf-8 -*-
"""后台管理端验证：页面渲染 + 实名审核 + 公告发布 + 举报处理 + 信用调整/封禁"""
import urllib.request, urllib.parse, http.cookiejar, re, io

BASE = 'http://localhost:8080'
LOG = []
def log(s):
    LOG.append(s)

def opener():
    cj = http.cookiejar.CookieJar()
    return urllib.request.build_opener(urllib.request.HTTPCookieProcessor(cj))

def get(op, path):
    r = op.open(BASE + path, timeout=30)
    return r.status, r.read().decode('utf-8', 'ignore'), r.url

def post(op, path, data):
    body = urllib.parse.urlencode(data).encode()
    r = op.open(urllib.request.Request(BASE + path, data=body), timeout=30)
    return r.status, r.read().decode('utf-8', 'ignore'), r.url

op = opener()
st, body, url = post(op, '/login', {'username': 'admin', 'password': 'admin123'})
log('admin login -> %s %s' % (st, url))

pages = ['/admin/dashboard', '/admin/users', '/admin/auths', '/admin/orders', '/admin/orders/10',
         '/admin/violations', '/admin/reports', '/admin/browse', '/admin/announcements']
for p in pages:
    try:
        st, body, _ = get(op, p)
        log('%-22s %s len=%d err=%s' % (p, st, len(body), '系统开小差' in body or '页面走丢了' in body))
    except Exception as e:
        log('%-22s EXCEPTION %s' % (p, e))

# 审核 student03 的待认证
st, body, _ = get(op, '/admin/auths?status=PENDING')
ids = re.findall(r'/admin/auths/(\d+)/approve', body)
log('pending auth ids=%s' % ids)
if ids:
    st, body, url = post(op, '/admin/auths/%s/approve' % ids[0], {})
    log('approve auth %s -> %s %s' % (ids[0], st, url))

# 发布公告
st, body, url = post(op, '/admin/announcements', {'title': 'E2E测试公告-平台试运行', 'content': '这是一条自动化测试发布的公告。', 'top': 'true'})
log('create announcement -> %s' % st)
st, body, _ = get(op, '/admin/announcements')
log('announcement visible=%s' % ('E2E测试公告' in body))

# 处理举报
st, body, _ = get(op, '/admin/reports?status=PENDING')
rids = re.findall(r'/admin/reports/(\d+)/handle', body)
log('pending report ids=%s' % rids)
if rids:
    st, body, url = post(op, '/admin/reports/%s/handle' % rids[0], {'status': 'HANDLED', 'remark': '已联系双方并协商解决'})
    log('handle report -> %s' % st)

# 信用调整（student04 扣 5 再加回 5，保持演示数据不变）
st, body, _ = get(op, '/admin/users')
log('users page len=%d' % len(body))
st, _, _ = post(op, '/admin/users/5/credit', {'delta': '-5', 'reason': 'E2E测试扣分'})
st, _, _ = post(op, '/admin/users/5/credit', {'delta': '5', 'reason': 'E2E测试恢复'})
log('credit adjust test done')

# 封禁 / 解封
st, _, _ = post(op, '/admin/users/5/ban', {})
st, _, _ = post(op, '/admin/users/5/ban', {})
log('ban/unban test done')

st, body, _ = get(op, '/admin/dashboard')
log('dashboard final len=%d kpi=%s' % (len(body), '累计浏览' in body))

io.open(r'C:\Users\23148\Doubao\chats\2026-11-05\new-chat\campus-order-platform\logs\flow-admin.txt', 'w', encoding='utf-8').write('\n'.join(LOG))
