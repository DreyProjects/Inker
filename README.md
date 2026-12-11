# Inker

**Inker** is an editor for the [ink](https://www.inklestudios.com/ink/) scripting language on Android, made for writing visual novels. It works offline, keeps your projects as real folders in `Documents/Inker`, and is available in English and Spanish.

Developed by **Drey Projects**.

## Install

1. Go to [Releases](../../releases) and download the latest `Inker-x.xx.apk`.
2. Open it on your phone. Android may ask you to allow installs from your browser the first time.
3. Updates: the app checks this repository's Releases and shows a notice when a newer version exists.

## Main features

- ink editor with highlighting, autocomplete, Focus mode, find and replace, and undo history
- Live story preview and visual novel preview
- Projects with several `.ink` files, `INCLUDE`, import and export (zip)
- Export your story as a single-file web page
- English and Spanish (button in the app)
- Dark, light and automatic themes

## Repository layout

| Folder | What it is |
|---|---|
| `codigo-app/` | The app itself: `index.html` and the single-file offline build `Inker offline.html` |
| `proyecto-android/` | Capacitor Android project that wraps the app into an APK |

## Build the APK

You need Node.js, Python 3, Android Studio (or the Android SDK) and JDK 17+.

```
cd codigo-app
npm install
python build.py            # creates "Inker offline.html"

cd ../proyecto-android
npm install
python tools/www.py        # creates www/index.html for the APK
npx cap sync android
cd android
./gradlew assembleRelease  # use gradlew.bat on Windows
```

### Signing

The signing key is **not** in this repository and must never be uploaded. To sign your own build, copy `proyecto-android/keystore.properties.example` to `proyecto-android/firma/keystore.properties` and fill in your own key data. Without it, the release APK is built unsigned.

Note: the internal app id is still `com.andreyvigo.tintero` on purpose, so new versions install over the previous ones.

## Credits

Built with [inkjs](https://github.com/y-lohse/inkjs) (MIT), [JSZip](https://github.com/Stuk/jszip) (MIT) and [Capacitor](https://capacitorjs.com/) (MIT). ink is by inkle.

---

## Resumen en espanol

**Inker** es un editor de ink para Android pensado para escribir novelas visuales. Funciona sin internet y guarda tus proyectos en `Documentos/Inker`. Descarga el APK desde [Releases](../../releases). Para compilarlo sigue los pasos de arriba y crea tu propia llave de firma con `keystore.properties.example`. Desarrollado por Drey Projects.
