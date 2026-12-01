# -*- coding: utf-8 -*-
"""端到端业务流验证：发布 -> 接单 -> 开始 -> 提交 -> 确认 -> 互评 -> 逃单扣分 -> 后台审核/公告/举报"""
import urllib.request, urllib.parse, http.cookiejar, re, io, sys

BASE = 'http://localhost:8080'
LOG = []
def log(s):
    LOG.append(s)
    print(s)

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

def login(u, p):
    op = opener()
    st, body, url = post(op, '/login', {'username': u, 'password': p})
    log('login %s -> %s %s' % (u, st, url))
    return op

# ---------- 学生 A：李哲（已实名）发布需求 ----------
a = login('student02', '123456')
st, body, url = post(a, '/orders/new', {
    'categoryId': '2',
    'title': 'E2E测试-代拿快递到6栋',
    'description': '取件码 8-2-1234，送到 6 栋 502，麻烦放门口',
    'pickupAddress': '菜鸟驿站',
    'deliveryAddress': '6 栋 502',
    'reward': '9.50',
    'deadline': '2026-11-07T18:30',
})
m = re.search(r'/orders/(\d+)', url)
oid = int(m.group(1)) if m else 0
log('publish by student02 -> order id=%s url=%s' % (oid, url))

# ---------- 学生 B：罗锦涛（已实名）接单全流程 ----------
b = login('student01', '123456')
st, _, url = post(b, '/orders/%d/accept' % oid, {})
log('accept by student01 -> %s %s' % (st, url))
st, body, _ = get(b, '/orders/%d' % oid)
log('detail after accept: hasAccepter=%s hasLog=%s' % ('罗锦涛' in body, '接单' in body))

st, _, url = post(b, '/orders/%d/start' % oid, {})
log('start -> %s' % st)
st, _, url = post(b, '/orders/%d/submit' % oid, {'finishProof': '已送到 6 栋 502 门口，拍照留证'})
log('submit -> %s' % st)

# ---------- 发布者确认 + 互评 ----------
st, body, _ = post(a, '/orders/%d/confirm' % oid, {})
log('confirm by student02 -> %s' % st)
st, body, _ = get(a, '/orders/%d' % oid)
log('after confirm: completed=%s canReview=%s' % ('已完成' in body, '提交评价' in body))
st, _, _ = post(a, '/orders/%d/review' % oid, {'rating': '5', 'content': '送得很快，态度很好'})
st, _, _ = post(b, '/orders/%d/review' % oid, {'rating': '5', 'content': '发布者沟通顺畅'})
log('reviews posted')

# ---------- 浏览记录 ----------
st, body, _ = get(b, '/my/history')
log('my/history: hasOrder=%s len=%d' % ('E2E测试' in body, len(body)))
st, body, _ = get(a, '/my/history')
log('publisher history len=%d' % len(body))

# ---------- 逃单扣分：student01 接单后取消 ----------
c = login('student03', '123456')  # 未实名，理论上不能接单
st, body, url = post(c, '/orders/2/accept', {})
log('unverified accept attempt -> url=%s (应回详情并提示)' % url)
st, body, _ = get(c, '/orders/2')
log('unverified sees warning=%s' % ('实名' in body))

st, _, _ = post(b, '/orders/3/accept', {})
st, _, _ = post(b, '/orders/3/cancel', {'reason': '临时有事，放弃本次跑腿'})
st, body, _ = get(b, '/orders/3')
log('abandon after accept -> statusCancelled=%s creditMention=%s' % ('已取消' in body, '违约' in body))
st, body, _ = get(b, '/my/profile')
log('profile violations len=%d hasViolation=%s' % (len(body), '逃单' in body or '放弃' in body))

io.open(r'C:\Users\23148\Doubao\chats\2026-11-05\new-chat\campus-order-platform\logs\flow-student.txt', 'w', encoding='utf-8').write('\n'.join(LOG))
io.open(r'C:\Users\23148\Doubao\chats\2026-11-05\new-chat\campus-order-platform\logs\flow-order-id.txt', 'w', encoding='utf-8').write(str(oid))
