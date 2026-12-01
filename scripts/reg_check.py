# -*- coding: utf-8 -*-
import urllib.request, urllib.parse, http.cookiejar, io, uuid, struct, zlib

BASE='http://localhost:8080'
out=[]

# 1) 注册页结构检查
b=urllib.request.urlopen(BASE+'/register', timeout=20).read().decode('utf-8','ignore')
out.append('register page: studentNo=%s college=%s avatarInput=%s multipart=%s' % (
    '学号' in b, '学院' in b, 'avatarInput' in b, 'multipart/form-data' in b))

# 2) 构造一个最小合法 PNG（1x1 红点）
def png_1x1():
    sig=b'\x89PNG\r\n\x1a\n'
    def chunk(t,d):
        c=t+d
        return struct.pack('>I',len(d))+c+struct.pack('>I',zlib.crc32(c)&0xffffffff)
    ihdr=chunk(b'IHDR', struct.pack('>IIBBBBB',1,1,8,2,0,0,0))
    raw=zlib.compress(b'\x00\xff\x00\x00')
    idat=chunk(b'IDAT', raw)
    iend=chunk(b'IEND', b'')
    return sig+ihdr+idat+iend

# 3) multipart 提交注册
boundary='----probe'+uuid.uuid4().hex
fields=[('username','newbie01'),('password','123456'),('password2','123456'),
        ('nickname','新手同学'),('phone','13800001111'),('studentNo','20230999'),('college','测试学院')]
body=b''
for k,v in fields:
    body+=('--%s\r\nContent-Disposition: form-data; name="%s"\r\n\r\n%s\r\n'%(boundary,k,v)).encode()
body+=('--%s\r\nContent-Disposition: form-data; name="avatar"; filename="a.png"\r\nContent-Type: image/png\r\n\r\n'%boundary).encode()
body+=png_1x1()+('\r\n--%s--\r\n'%boundary).encode()
req=urllib.request.Request(BASE+'/register', data=body, headers={'Content-Type':'multipart/form-data; boundary='+boundary})
cj=http.cookiejar.CookieJar(); op=urllib.request.build_opener(urllib.request.HTTPCookieProcessor(cj))
try:
    r=op.open(req, timeout=30)
    page=r.read().decode('utf-8','ignore')
    out.append('register post: status=%s success=%s' % (r.status, '注册成功' in page))
except Exception as e:
    out.append('register post ERR: %s' % e)

# 4) 导航检查
o=urllib.request.urlopen(BASE+'/orders', timeout=20).read().decode('utf-8','ignore')
out.append('orders nav: adminEntry=%s' % ('后台管理' in o))

io.open(r'C:\Users\23148\Doubao\chats\2026-11-05\new-chat\campus-order-platform\logs\reg-check.txt','w',encoding='utf-8').write('\n'.join(out))
print('\n'.join(out))
