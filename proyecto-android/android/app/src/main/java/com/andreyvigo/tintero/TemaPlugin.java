package com.andreyvigo.tintero;

import android.content.res.Configuration;
import android.content.res.Resources;
import android.graphics.Color;
import android.os.Build;
import android.view.View;
import android.view.Window;
import android.view.WindowManager;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.core.view.WindowInsetsControllerCompat;
import com.getcapacitor.JSObject;
import com.getcapacitor.Plugin;
import com.getcapacitor.PluginCall;
import com.getcapacitor.PluginMethod;
import com.getcapacitor.annotation.CapacitorPlugin;
import java.util.Locale;

/**
 * Colores y bordes de la pantalla. En horizontal oculta las barras del sistema y usa toda la
 * pantalla; mientras se escribe las muestra, para que el teclado acomode bien la app.
 * Necesita SystemBars.insetsHandling = "disable" en capacitor.config.json.
 */
@CapacitorPlugin(name = "Tema")
public class TemaPlugin extends Plugin {

    private int color = Color.parseColor("#f4f2ee");
    private boolean oscuro = false;
    private boolean escribiendo = false;

    @Override
    public void load() {
        View decor = getActivity().getWindow().getDecorView();
        ViewCompat.setOnApplyWindowInsetsListener(decor, (view, insets) -> {
            Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            Insets cutout = insets.getInsets(WindowInsetsCompat.Type.displayCutout());
            boolean keyboard = insets.isVisible(WindowInsetsCompat.Type.ime());
            int ime = keyboard ? insets.getInsets(WindowInsetsCompat.Type.ime()).bottom : 0;
            int cutLeft = 0;
            int cutRight = 0;

            if (!horizontal()) {
                view.setPadding(
                    Math.max(bars.left, cutout.left),
                    Math.max(bars.top, cutout.top),
                    Math.max(bars.right, cutout.right),
                    keyboard ? ime : bars.bottom
                );
            } else {
                // El fondo llega hasta el borde; la página aparta sus botones del hueco de la cámara
                Insets used = escribiendo ? bars : Insets.NONE;
                view.setPadding(used.left, used.top, used.right, keyboard ? ime : used.bottom);
                cutLeft = Math.max(0, cutout.left - used.left);
                cutRight = Math.max(0, cutout.right - used.right);
            }
            recorte(cutLeft, cutRight);
            return insets;
        });
        decor.post(this::aplicar);
    }

    @Override
    protected void handleOnConfigurationChanged(Configuration newConfig) {
        super.handleOnConfigurationChanged(newConfig);
        // Después de los demás plugins, que al girar vuelven a pintar el fondo
        getActivity().getWindow().getDecorView().post(this::aplicar);
    }

    @Override
    protected void handleOnResume() {
        super.handleOnResume();
        getActivity().getWindow().getDecorView().post(this::aplicar);
    }

    /** ¿El teléfono está en modo oscuro? */
    @PluginMethod
    public void sistema(PluginCall call) {
        int night = Resources.getSystem().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK;
        JSObject result = new JSObject();
        result.put("oscuro", night == Configuration.UI_MODE_NIGHT_YES);
        call.resolve(result);
    }

    /** Color de fondo de la app, para los bordes de la pantalla y los iconos de las barras. */
    @PluginMethod
    public void fondo(PluginCall call) {
        color = Color.parseColor(call.getString("color", "#f4f2ee"));
        oscuro = Boolean.TRUE.equals(call.getBoolean("oscuro", false));
        getActivity().runOnUiThread(() -> {
            aplicar();
            call.resolve();
        });
    }

    /** Se está escribiendo (hay teclado). */
    @PluginMethod
    public void escribiendo(PluginCall call) {
        escribiendo = Boolean.TRUE.equals(call.getBoolean("activo", false));
        getActivity().runOnUiThread(() -> {
            aplicar();
            call.resolve();
        });
    }

    private boolean horizontal() {
        return getActivity().getResources().getConfiguration().orientation == Configuration.ORIENTATION_LANDSCAPE;
    }

    private void aplicar() {
        Window window = getActivity().getWindow();
        View decor = window.getDecorView();
        View webView = getBridge().getWebView();

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            WindowManager.LayoutParams params = window.getAttributes();
            params.layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES;
            window.setAttributes(params);
        }

        decor.setBackgroundColor(color);
        ((View) webView.getParent()).setBackgroundColor(color);
        webView.setBackgroundColor(color);
        window.setStatusBarColor(color);
        window.setNavigationBarColor(color);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            window.setNavigationBarContrastEnforced(false);
        }

        WindowInsetsControllerCompat controller = WindowCompat.getInsetsController(window, decor);
        controller.setAppearanceLightStatusBars(!oscuro);
        controller.setAppearanceLightNavigationBars(!oscuro);
        if (horizontal() && !escribiendo) {
            controller.setSystemBarsBehavior(WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE);
            controller.hide(WindowInsetsCompat.Type.systemBars());
        } else {
            controller.show(WindowInsetsCompat.Type.systemBars());
        }
        ViewCompat.requestApplyInsets(decor);
    }

    private void recorte(int left, int right) {
        float density = getActivity().getResources().getDisplayMetrics().density;
        String script = String.format(
            Locale.US,
            "document.documentElement.style.setProperty('--cut-l','%dpx');" +
            "document.documentElement.style.setProperty('--cut-r','%dpx');",
            Math.round(left / density),
            Math.round(right / density)
        );
        getBridge().getWebView().evaluateJavascript(script, null);
    }
}
