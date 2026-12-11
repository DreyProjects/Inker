import re
s=open('index.html',encoding='utf-8').read()
for pat,path,note in [(r'<script src="https://cdn\.jsdelivr\.net/npm/inkjs[^"]+"></script>','node_modules/inkjs/dist/ink-full.js','inkjs 2.4.0, licencia MIT: https://github.com/y-lohse/inkjs'),
                      (r'<script src="https://cdnjs[^"]+jszip[^"]+"></script>','node_modules/jszip/dist/jszip.min.js','JSZip 3.10.1, licencia MIT: https://github.com/Stuk/jszip')]:
    js=open(path,encoding='utf-8').read().replace('</script','<\\/script')
    js=re.sub(r'\n//# sourceMappingURL=.*','',js)
    tag=re.search(pat,s).group(0)
    head='<script id="inklib">' if 'inkjs' in path else '<script>'
    s=s.replace(tag,head+'\n/* '+note+' */\n'+js+'\n</script>')
open('Inker offline.html','w',encoding='utf-8').write(s)
