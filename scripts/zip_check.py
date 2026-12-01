# -*- coding: utf-8 -*-
import zipfile, io
p = r'C:\Users\23148\Doubao\chats\2026-11-05\new-chat\校园接单平台-交付包.zip'
z = zipfile.ZipFile(p)
names = z.namelist()
out = []
out.append('entries=%d' % len(names))
for n in names[:14]:
    out.append('  ' + n)
out.append('javaFiles=%d' % sum(1 for n in names if n.endswith('.java')))
out.append('templates=%d' % sum(1 for n in names if n.endswith('.html')))
out.append('hasReadme=%s hasDoc=%s hasJar=%s hasSql=%s hasEcharts=%s' % (
    any(n.endswith('README.md') for n in names),
    any(n.endswith('项目说明.md') for n in names),
    any(n.endswith('campus-order-platform.jar') for n in names),
    any(n.endswith('init.sql') for n in names),
    any(n.endswith('echarts.min.js') for n in names)))
jar = [i for i in z.infolist() if i.filename.endswith('campus-order-platform.jar')][0]
out.append('jarBytes=%d' % jar.file_size)
out.append('badCrc=%s' % z.testzip())
io.open(r'C:\Users\23148\Doubao\chats\2026-11-05\new-chat\campus-order-platform\logs\zip-check.txt', 'w', encoding='utf-8').write('\n'.join(out))
print('\n'.join(out))
