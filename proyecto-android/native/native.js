// Solo se incluye en el APK: botón Atrás, exportar y copiar con las funciones de Android.
import { App } from '@capacitor/app';
import { Capacitor, registerPlugin } from '@capacitor/core';
import { Clipboard } from '@capacitor/clipboard';
import { Directory, Encoding, Filesystem } from '@capacitor/filesystem';
import { Share } from '@capacitor/share';

if (Capacitor.isNativePlatform()) {
  const base64 = blob => new Promise((ok, no) => {
    const r = new FileReader();
    r.onload = () => ok(r.result.slice(r.result.indexOf(',') + 1));
    r.onerror = () => no(r.error);
    r.readAsDataURL(blob);
  });

  // Documentos/Inker/<proyecto>/<archivo>. Si falla, abre el menú Compartir.
  window.download = async (filename, data, folder = filename.replace(/\.(zip|ink)$/i, '')) => {
    const body = typeof data === 'string'
      ? { data, encoding: Encoding.UTF8 }
      : { data: await base64(data) };
    try {
      await Filesystem.writeFile({
        path: `Inker/${folder}/${filename}`, directory: Directory.Documents, recursive: true, ...body,
      });
      return L('En Documentos');
    } catch (e) {
      const { uri } = await Filesystem.writeFile({ path: filename, directory: Directory.Cache, ...body });
      try { await Share.share({ title: filename, files: [uri] }); } catch (err) { throw { code: 'declined' }; }
      return L('Compartido');
    }
  };

  // Cada proyecto es una carpeta real dentro de Documentos/Inker (plugin CarpetaPlugin.java)
  const Carpeta = registerPlugin('Carpeta');
  const toBase64 = bytes => {
    let s = '';
    for (let i = 0; i < bytes.length; i += 0x8000) s += String.fromCharCode.apply(null, bytes.subarray(i, i + 0x8000));
    return btoa(s);
  };
  window.disk = {
    status: () => Carpeta.estado(),
    request: () => Carpeta.pedir(),
    list: async () => (await Carpeta.listar()).proyectos,
    read: async ruta => Uint8Array.from(atob((await Carpeta.leer({ ruta })).datos), c => c.charCodeAt(0)),
    write: (ruta, bytes) => Carpeta.escribir({ ruta, datos: toBase64(bytes) }),
    rename: (ruta, nombre) => Carpeta.renombrar({ ruta, nombre }),
    remove: ruta => Carpeta.borrar({ ruta }),
    share: async (nombre, texto) => {
      const { uri } = await Filesystem.writeFile({ path: nombre, directory: Directory.Cache, data: texto, encoding: Encoding.UTF8 });
      try { await Share.share({ title: nombre, files: [uri] }); } catch (err) { throw { code: 'declined' }; }
      return L('Compartido');
    },
  };

  window.copy = async text => {
    try { await Clipboard.write({ string: text }); return true; } catch (e) { return false; }
  };

  // Atrás: cierra menú o teclado, vuelve a Escribir, luego a Proyectos, y recién ahí sale.
  App.addListener('backButton', () => {
    const dialog = document.querySelector('dialog[open]');
    if (dialog) dialog.close();
    else if (!menu.hidden) openMenu(false);
    else if (document.activeElement && /^(TEXTAREA|INPUT)$/.test(document.activeElement.tagName)) document.activeElement.blur();
    else if (!document.body.classList.contains('home')) {
      if ($('write').hidden) tab('write'); else goHome();
    } else if (!$('form').hidden) showForm(false);
    else App.minimizeApp();
  });

  // Tema: Android dice si el sistema está en oscuro (el WebView antiguo no siempre lo sabe)
  // y se pintan las barras del sistema con el color de la app.
  const Tema = registerPlugin('Tema');
  window.systemDark = async () => (await Tema.sistema()).oscuro;
  window.paintBars = dark => { Tema.fondo({ color: dark ? '#12141b' : '#f4f2ee', oscuro: dark }); };
  applyTheme();
  App.addListener('appStateChange', state => { if (state.isActive) applyTheme(); });

  // La versión que muestra "Información" es la que Android tiene instalada.
  App.getInfo().then(info => { $('aboutver').textContent = info.version; });

  // En horizontal la app usa toda la pantalla; al escribir vuelven las barras del sistema.
  const typing = el => !!el && (el.tagName === 'TEXTAREA' || (el.tagName === 'INPUT' && !/^(checkbox|file)$/.test(el.type)));
  document.addEventListener('focusin', e => { if (typing(e.target)) Tema.escribiendo({ activo: true }); });
  document.addEventListener('focusout', e => {
    if (typing(e.target)) setTimeout(() => { if (!typing(document.activeElement)) Tema.escribiendo({ activo: false }); }, 100);
  });

  // El selector de Android no reconoce la extensión .ink si se filtra por tipo.
  for (const id of ['file', 'import']) $(id).removeAttribute('accept');
}
