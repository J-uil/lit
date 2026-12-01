import io, re
p = r'C:\Users\23148\Doubao\chats\2026-11-05\new-chat\campus-order-platform\logs\app2.log'
txt = io.open(p, encoding='utf-8', errors='ignore').read()
out = []
for m in re.finditer(r'(Exception|ERROR)[^\n]*', txt):
    pass
idxs = [m.start() for m in re.finditer(r'\n\d{4}-\d\d-\d\dT[^\n]*ERROR', txt)]
out.append('ERROR blocks=%d' % len(idxs))
if idxs:
    out.append(txt[idxs[0]:idxs[0] + 2200])
io.open(r'C:\Users\23148\Doubao\chats\2026-11-05\new-chat\campus-order-platform\logs\err2.txt', 'w', encoding='utf-8').write('\n'.join(out))
