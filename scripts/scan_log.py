import io, re
p = r'C:\Users\23148\Doubao\chats\2026-11-05\new-chat\campus-order-platform\logs\app.log'
txt = io.open(p, encoding='utf-8', errors='ignore').read()
idxs = [m.start() for m in re.finditer(r'\n\d{4}-\d\d-\d\dT[^\n]*ERROR', txt)]
out = []
out.append('ERROR blocks=%d' % len(idxs))
for i in idxs[-2:]:
    out.append('----')
    out.append(txt[i:i+2600])
io.open(r'C:\Users\23148\Doubao\chats\2026-11-05\new-chat\campus-order-platform\logs\err.txt','w',encoding='utf-8').write('\n'.join(out))
