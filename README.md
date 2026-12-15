# Music Wallpaper

Fondo de pantalla animado para Android. Muestra la imagen que elijas y, cuando suena música, cambia a la portada con los datos de la canción.

## Funciones

* Imagen fija para la pantalla de inicio y otra opcional para la de bloqueo
* Portada, título, artista y álbum de lo que está sonando
* Transiciones suaves; al pausar, vuelve a tu imagen
* Editor para mover y cambiar el tamaño de la portada y las letras, por separado en inicio y bloqueo
* Portada centrada con fondo difuminado o a pantalla completa
* Elección de dónde mostrar la portada: inicio, bloqueo o ambos

Funciona con Spotify y otros reproductores que muestran sus controles multimedia en Android.

## Requisitos

Android 7.0 o superior. El comportamiento puede variar según la marca y la capa del teléfono.

El teléfono debe admitir fondos de pantalla animados; algunos modelos de entrada no los incluyen.

## Instalación

1. Descarga el APK desde **Releases** e instálalo.
2. Abre la app y pulsa **Dar acceso** para activar el acceso a notificaciones. Si aparece bloqueado: Ajustes > Aplicaciones > Music Wallpaper > **Permitir ajustes restringidos**.
3. Elige tu imagen y, si quieres, ajusta el diseño en **Personalizar diseño**.
4. Pulsa **Activar fondo de pantalla**.

### Aviso de Play Protect

Google Play Protect puede bloquear la instalación porque la app no viene de Play Store y pide acceso a notificaciones.
si quieres descargarla tienes que ir a play store>tu perfil (arriba derecha usualmente)>play protect>configuración (arriba derecha) >pausar "Analizar las apps con play protect", después de la instalación lo puedes volver a instalar.
El código es Open source para que cualquiera pueda revisar su contenido y verificar qué no tiene intenciones dañinas 

## Compilar desde el código
si quieres compilar la app por tus propios medios usa estos pasos:
1. Clona este repositorio y ábrelo en Android Studio.
2. Espera a que termine la sincronización de Gradle.
3. Conecta tu teléfono con la depuración USB activada y pulsa **Run**.

## Privacidad

El acceso a notificaciones se usa para detectar la música que está sonando. La app no pide permiso de Internet. Tus imágenes se copian al almacenamiento interno de la app.

## Tecnologías

Kotlin, WallpaperService, NotificationListenerService y MediaSession.

## Autor

Creada por **Marvin Castro**. Puedes contactarme a través de mi perfil de GitHub.

Este proyecto no está afiliado a Spotify.

