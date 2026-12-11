package com.andreyvigo.tintero;

import android.Manifest;
import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.content.UriPermission;
import android.content.pm.PackageManager;
import android.media.MediaScannerConnection;
import android.net.Uri;
import android.os.Build;
import android.os.Environment;
import android.provider.DocumentsContract;
import android.util.Base64;
import androidx.activity.result.ActivityResult;
import androidx.core.content.ContextCompat;
import androidx.documentfile.provider.DocumentFile;
import com.getcapacitor.JSObject;
import com.getcapacitor.PermissionState;
import com.getcapacitor.Plugin;
import com.getcapacitor.PluginCall;
import com.getcapacitor.PluginMethod;
import com.getcapacitor.annotation.ActivityCallback;
import com.getcapacitor.annotation.CapacitorPlugin;
import com.getcapacitor.annotation.Permission;
import com.getcapacitor.annotation.PermissionCallback;
import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

/**
 * Guarda los proyectos como carpetas en Documentos/Inker.
 * Android 10 o menor: acceso directo, con el permiso de almacenamiento.
 * Android 11 o mayor: la persona elige la carpeta y la app solo accede a ella.
 */
@CapacitorPlugin(
    name = "Carpeta",
    permissions = @Permission(
        alias = "almacen",
        strings = { Manifest.permission.READ_EXTERNAL_STORAGE, Manifest.permission.WRITE_EXTERNAL_STORAGE }
    )
)
public class CarpetaPlugin extends Plugin {

    private static final String NOMBRE = Almacen.NOMBRE;
    private static final String CLAVE = "carpeta";

    private static boolean conSelector() {
        return Build.VERSION.SDK_INT >= Build.VERSION_CODES.R;
    }

    @PluginMethod
    public void estado(PluginCall call) {
        JSObject result = new JSObject();
        result.put("mode", conSelector() ? "carpeta" : "directo");
        boolean listo = false;
        try {
            listo = raiz() != null;
        } catch (IOException e) {
            // sin acceso: la app sigue con su copia interna
        }
        result.put("ready", listo);
        call.resolve(result);
    }

    @PluginMethod
    public void pedir(PluginCall call) {
        if (conSelector()) {
            Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT_TREE);
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                intent.putExtra(
                    DocumentsContract.EXTRA_INITIAL_URI,
                    DocumentsContract.buildDocumentUri("com.android.externalstorage.documents", "primary:Documents")
                );
            }
            startActivityForResult(call, intent, "conCarpeta");
        } else if (getPermissionState("almacen") == PermissionState.GRANTED) {
            estado(call);
        } else {
            requestPermissionForAlias("almacen", call, "conPermiso");
        }
    }

    @PermissionCallback
    private void conPermiso(PluginCall call) {
        estado(call);
    }

    @ActivityCallback
    private void conCarpeta(PluginCall call, ActivityResult result) {
        if (call == null) return;
        Intent data = result.getData();
        if (result.getResultCode() == Activity.RESULT_OK && data != null && data.getData() != null) {
            Uri uri = data.getData();
            getContext().getContentResolver()
                .takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_GRANT_WRITE_URI_PERMISSION);
            getContext().getSharedPreferences(CLAVE, Context.MODE_PRIVATE).edit().putString(CLAVE, uri.toString()).apply();
        }
        estado(call);
    }

    /** La carpeta Inker, o null si todavía no hay acceso. */
    private DocumentFile raiz() throws IOException {
        if (!conSelector()) {
            int permiso = ContextCompat.checkSelfPermission(getContext(), Manifest.permission.WRITE_EXTERNAL_STORAGE);
            if (permiso != PackageManager.PERMISSION_GRANTED) return null;
            File documentos = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOCUMENTS);
            List<String> movidos = new ArrayList<>();
            File carpeta = Almacen.carpetaPrincipal(documentos, movidos);
            if (!carpeta.isDirectory() && !carpeta.mkdirs()) throw new IOException("No se pudo crear " + carpeta);
            if (!movidos.isEmpty()) {
                // para que la PC vea los archivos en su sitio nuevo
                List<String> rutas = new ArrayList<>(movidos);
                for (String ruta : movidos) {
                    rutas.add(ruta.replace("/" + Almacen.NOMBRE + "/", "/" + Almacen.ANTERIOR + "/"));
                }
                MediaScannerConnection.scanFile(getContext(), rutas.toArray(new String[0]), null, null);
            }
            return DocumentFile.fromFile(carpeta);
        }
        String guardada = getContext().getSharedPreferences(CLAVE, Context.MODE_PRIVATE).getString(CLAVE, null);
        if (guardada == null) return null;
        for (UriPermission permiso : getContext().getContentResolver().getPersistedUriPermissions()) {
            if (!permiso.isWritePermission() || !permiso.getUri().toString().equals(guardada)) continue;
            DocumentFile elegida = DocumentFile.fromTreeUri(getContext(), permiso.getUri());
            if (elegida == null || !elegida.isDirectory()) return null;
            return Almacen.dentroDe(elegida);
        }
        return null;
    }

    private Almacen almacen() throws IOException {
        DocumentFile raiz = raiz();
        if (raiz == null) throw new IOException("Sin acceso a la carpeta");
        return new Almacen(getContext().getContentResolver(), raiz);
    }

    private interface Tarea {
        void hacer(Almacen almacen, JSObject result) throws Exception;
    }

    private void ejecutar(PluginCall call, Tarea tarea) {
        try {
            JSObject result = new JSObject();
            tarea.hacer(almacen(), result);
            call.resolve(result);
        } catch (Exception e) {
            call.reject(e.getMessage(), e);
        }
    }

    /** Para que los archivos aparezcan al conectar el teléfono a la PC. */
    private void avisar(DocumentFile archivo) {
        if (!conSelector() && archivo.getUri().getPath() != null) {
            MediaScannerConnection.scanFile(getContext(), new String[] { archivo.getUri().getPath() }, null, null);
        }
    }

    @PluginMethod
    public void listar(PluginCall call) {
        ejecutar(call, (almacen, result) -> result.put("proyectos", almacen.listar()));
    }

    @PluginMethod
    public void leer(PluginCall call) {
        ejecutar(call, (almacen, result) ->
            result.put("datos", Base64.encodeToString(almacen.leer(call.getString("ruta")), Base64.NO_WRAP)));
    }

    @PluginMethod
    public void escribir(PluginCall call) {
        ejecutar(call, (almacen, result) ->
            avisar(almacen.escribir(call.getString("ruta"), Base64.decode(call.getString("datos", ""), Base64.DEFAULT))));
    }

    @PluginMethod
    public void renombrar(PluginCall call) {
        ejecutar(call, (almacen, result) -> almacen.renombrar(call.getString("ruta"), call.getString("nombre")));
    }

    @PluginMethod
    public void borrar(PluginCall call) {
        ejecutar(call, (almacen, result) -> almacen.borrar(call.getString("ruta")));
    }
}
