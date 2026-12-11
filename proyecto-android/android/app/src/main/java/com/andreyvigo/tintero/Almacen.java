package com.andreyvigo.tintero;

import android.content.ContentResolver;
import androidx.documentfile.provider.DocumentFile;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.List;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

/**
 * Operaciones sobre la carpeta de proyectos (Documentos/Inker). La raíz es un DocumentFile, así sirve igual para el
 * acceso directo (Android 10 o menor) y para la carpeta elegida por la persona (Android 11+).
 * Las rutas son relativas: "proyecto/sub/archivo.ink".
 */
class Almacen {

    static final String NOMBRE = "Inker";
    /** Así se llamaba la app antes: sus proyectos se pasan a la carpeta nueva. */
    static final String ANTERIOR = "Tintero";

    /**
     * Documentos/Inker en acceso directo. Si existe la carpeta anterior, se renombra; si ya existen
     * las dos, se mueven los proyectos que no choquen. Nunca se sobrescribe ni se borra contenido.
     * Si no se puede renombrar, se sigue usando la anterior.
     */
    static File carpetaPrincipal(File documentos, List<String> movidos) {
        File nueva = new File(documentos, NOMBRE);
        File antigua = new File(documentos, ANTERIOR);
        if (!antigua.isDirectory()) return nueva;
        if (!nueva.exists()) {
            if (!antigua.renameTo(nueva)) return antigua;
            anotar(nueva, movidos);
            return nueva;
        }
        File[] hijos = antigua.listFiles();
        if (hijos != null) {
            for (File hijo : hijos) {
                File destino = new File(nueva, hijo.getName());
                if (!destino.exists() && hijo.renameTo(destino)) anotar(destino, movidos);
            }
        }
        antigua.delete(); // solo funciona si quedó vacía
        return nueva;
    }

    private static void anotar(File archivo, List<String> salida) {
        File[] hijos = archivo.listFiles();
        if (hijos == null) salida.add(archivo.getPath());
        else for (File hijo : hijos) anotar(hijo, salida);
    }

    /** Dentro de la carpeta que eligió la persona (Android 11 o mayor). */
    static DocumentFile dentroDe(DocumentFile elegida) {
        if (NOMBRE.equalsIgnoreCase(elegida.getName()) || ANTERIOR.equalsIgnoreCase(elegida.getName())) return elegida;
        DocumentFile dentro = buscar(elegida, NOMBRE);
        if (dentro != null) return dentro;
        DocumentFile antigua = buscar(elegida, ANTERIOR);
        if (antigua != null && antigua.isDirectory()) {
            antigua.renameTo(NOMBRE); // si falla, se sigue usando con su nombre anterior
            return antigua;
        }
        return elegida.createDirectory(NOMBRE);
    }

    /** Tipo sin extensión asociada, para que Android no añada ".bin" ni cambie el nombre. */
    private static final String TIPO = "application/x-tintero";

    private final ContentResolver resolver;
    private final DocumentFile raiz;

    Almacen(ContentResolver resolver, DocumentFile raiz) {
        this.resolver = resolver;
        this.raiz = raiz;
    }

    /** Una entrada por carpeta de proyecto, con todos sus archivos. */
    JSONArray listar() throws JSONException {
        JSONArray proyectos = new JSONArray();
        for (DocumentFile carpeta : raiz.listFiles()) {
            String nombre = carpeta.getName();
            if (!carpeta.isDirectory() || nombre == null || nombre.startsWith(".")) continue;
            JSONArray archivos = new JSONArray();
            recorrer(carpeta, "", archivos);
            proyectos.put(new JSONObject().put("name", nombre).put("files", archivos));
        }
        return proyectos;
    }

    private void recorrer(DocumentFile carpeta, String prefijo, JSONArray salida) throws JSONException {
        for (DocumentFile hijo : carpeta.listFiles()) {
            String nombre = hijo.getName();
            if (nombre == null || nombre.startsWith(".")) continue;
            if (hijo.isDirectory()) recorrer(hijo, prefijo + nombre + "/", salida);
            else salida.put(new JSONObject().put("path", prefijo + nombre).put("mtime", hijo.lastModified()));
        }
    }

    byte[] leer(String ruta) throws IOException {
        DocumentFile archivo = existente(ruta);
        try (InputStream in = resolver.openInputStream(archivo.getUri())) {
            if (in == null) throw new IOException("No se pudo abrir " + ruta);
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] bloque = new byte[16384];
            for (int n; (n = in.read(bloque)) > 0; ) out.write(bloque, 0, n);
            return out.toByteArray();
        }
    }

    /** Crea las carpetas que falten y reemplaza el contenido del archivo. */
    DocumentFile escribir(String ruta, byte[] datos) throws IOException {
        String[] partes = partes(ruta);
        DocumentFile carpeta = raiz;
        for (int i = 0; i < partes.length - 1; i++) {
            DocumentFile siguiente = buscar(carpeta, partes[i]);
            if (siguiente == null) siguiente = carpeta.createDirectory(partes[i]);
            if (siguiente == null || !siguiente.isDirectory()) throw new IOException("No se pudo crear la carpeta " + partes[i]);
            carpeta = siguiente;
        }
        String nombre = partes[partes.length - 1];
        DocumentFile archivo = buscar(carpeta, nombre);
        if (archivo == null) {
            archivo = carpeta.createFile(TIPO, nombre);
            if (archivo == null) throw new IOException("No se pudo crear " + ruta);
        }
        try (OutputStream out = resolver.openOutputStream(archivo.getUri(), "wt")) {
            if (out == null) throw new IOException("No se pudo escribir " + ruta);
            out.write(datos);
        }
        return archivo;
    }

    void renombrar(String ruta, String nombre) throws IOException {
        if (partes(nombre).length != 1) throw new IOException("Nombre no válido");
        if (!existente(ruta).renameTo(nombre)) throw new IOException("No se pudo renombrar " + ruta);
    }

    /** Borra un archivo o una carpeta con todo lo que tenga. Si ya no está, no hace nada. */
    void borrar(String ruta) throws IOException {
        DocumentFile destino = encontrar(ruta);
        if (destino != null && !destino.delete()) throw new IOException("No se pudo borrar " + ruta);
    }

    private DocumentFile existente(String ruta) throws IOException {
        DocumentFile destino = encontrar(ruta);
        if (destino == null) throw new IOException("No existe " + ruta);
        return destino;
    }

    private DocumentFile encontrar(String ruta) throws IOException {
        DocumentFile actual = raiz;
        for (String parte : partes(ruta)) {
            actual = buscar(actual, parte);
            if (actual == null) return null;
        }
        return actual;
    }

    /** El almacenamiento del teléfono no distingue mayúsculas, así que la búsqueda tampoco. */
    static DocumentFile buscar(DocumentFile carpeta, String nombre) {
        DocumentFile parecido = null;
        for (DocumentFile hijo : carpeta.listFiles()) {
            if (nombre.equals(hijo.getName())) return hijo;
            if (nombre.equalsIgnoreCase(hijo.getName())) parecido = hijo;
        }
        return parecido;
    }

    private static String[] partes(String ruta) throws IOException {
        if (ruta == null) throw new IOException("Falta la ruta");
        String[] partes = ruta.split("/", -1);
        for (String parte : partes) {
            if (parte.isEmpty() || parte.equals(".") || parte.equals("..")) throw new IOException("Ruta no válida: " + ruta);
        }
        return partes;
    }
}
