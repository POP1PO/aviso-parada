# Aviso Parada

App Android que avisa con **vibración, alarma y voz** cuando el autobús se acerca a la parada donde hay que bajarse. Pensada para el trayecto Almassora ⇄ Castellón.

## Qué hace

- Dos botones grandes: **Voy a entrenar** (se baja en Castellón) y **Vuelvo a casa** (se baja en Almassora).
- **1.er aviso** (por defecto a 1000 m): «Prepárate».
- **2.º aviso** (por defecto a 300 m): «Pulsa el botón de parada». Se repite cada 20 s hasta que pulse **ENTENDIDO**.
- **En la parada**: «¡Bájate ahora!».
- **Si se pasa de parada**: le avisa de que se baje en la siguiente y pulse AYUDA, y manda un SMS a todos los contactos.
- **SMS automáticos** con su ubicación (enlace de Google Maps) a varios teléfonos: al empezar, al llegar, si se pasa y si pulsa AYUDA.
- **Botón AYUDA**: manda la ubicación por SMS a todos y llama al primer teléfono.
- Funciona con la **pantalla apagada** y suena aunque el móvil esté en **silencio** (usa el canal de alarma).
- La configuración está protegida: se entra **manteniendo pulsado** «Configuración».

## Cómo conseguir el APK

1. Crea un repositorio **privado** en GitHub (por ejemplo `aviso-parada`).
2. Sube todo el contenido de esta carpeta (incluida la carpeta oculta `.github`).
3. GitHub lo compila solo (pestaña **Actions**, unos 5 minutos).
4. El APK aparece en **Releases** → `AvisoParada.apk`. Descárgalo en su móvil e instálalo
   (Android pedirá permitir «instalar apps de origen desconocido»).

Cada vez que se suba un cambio se genera una versión nueva que se instala **encima** de la anterior, sin perder la configuración.

## Primera configuración (en su móvil)

1. Abre la app y **acepta todos los permisos** (ubicación «mientras se usa la app», SMS, llamadas, notificaciones).
2. Mantén pulsado **Configuración**:
   - Nombre del chaval y teléfonos (uno por línea; el primero es al que llama AYUDA).
   - Para cada viaje, marca la parada donde se baja: **Elegir en el mapa** o, estando en la parada, **Guardar mi posición actual**.
   - Pulsa **Quitar ahorro de batería** y, en Android 14 o superior, **Permitir avisos a pantalla completa**.
   - Prueba **Probar aviso** y **Enviar SMS de prueba**.
3. Haced el trayecto juntos la primera vez para ajustar las distancias si hace falta.

### Móviles Xiaomi / Redmi / POCO
Además: Ajustes → Apps → Aviso Parada → **Inicio automático: activado** y **Ahorro de batería: sin restricciones**. Si no, el sistema puede cerrar la app con la pantalla apagada.

## Avisos importantes

- Es una **ayuda**, no sustituye la supervisión. El GPS puede tener errores de decenas de metros, sobre todo entre edificios.
- Los SMS pueden tener coste según la tarifa del móvil.
- Para seguirle en directo en el mapa, se puede activar además «Compartir ubicación» de Google Maps.

---
© Roberto Ferrando. Todos los derechos reservados.
