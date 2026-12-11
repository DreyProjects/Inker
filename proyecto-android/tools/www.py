"""Genera www/index.html para el APK a partir del prototipo offline."""
import pathlib, shutil, subprocess
root = pathlib.Path(__file__).resolve().parent.parent
subprocess.run([shutil.which(str(root/'node_modules/.bin/esbuild')), str(root/'native/native.js'), '--bundle', '--format=iife',
                '--minify-whitespace', '--outfile=' + str(root/'native/bundle.js')], check=True)
html = (root.parent/'codigo-app'/'Inker offline.html').read_text(encoding='utf-8')
js = (root/'native/bundle.js').read_text(encoding='utf-8').replace('</script', '<\\/script')
poly = '<script>if(!Element.prototype.replaceChildren)Element.prototype.replaceChildren=function(...n){this.textContent="";this.append(...n)}</script>'
html = html.replace('<head>', '<head>' + poly, 1) if '<head>' in html else html.replace('<style>', poly + '<style>', 1)
assert poly in html
head, sep, tail = html.rpartition('</body>')
(root/'www').mkdir(exist_ok=True)
(root/'www/index.html').write_text(head + '<script>\n' + js + '\n</script>\n' + sep + tail, encoding='utf-8')
