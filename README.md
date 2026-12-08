# PrimiSimple Pro (BonoPrimi)

Aplicación Android para Bonoloto y La Primitiva. Permite generar y copiar apuestas equilibradas, calientes, frías o aleatorias; incluir complementario y reintegro; guardar y borrar combinaciones localmente; consultar resultados en una pestaña independiente; y ver estadísticas por total histórico, año anterior y año en curso, con apariciones, ausencias totales y ausencias consecutivas desde la última aparición. Al generar apuestas, también indica para cada número si es caliente (top 12), frío (los 6 menos frecuentes) o intermedio, con su frecuencia y ausencias.

## Compilar

Abre el proyecto con Android Studio o ejecuta desde Windows:

```powershell
.\gradlew.bat assembleDebug
```

El APK de depuración se genera en `app\build\outputs\apk\debug\app-debug.apk`.

La app crea un PIN en el primer inicio. El botón de actualizar consulta los sorteos celebrados de Bonoloto y La Primitiva y los guarda en el dispositivo. Si SELAE no responde, intenta como respaldo Combinación Ganadora: sus páginas ofrecen resultados recientes y estadísticas de los últimos 50 sorteos, no un histórico completo. La app identifica esa fuente y conserva los resultados ya guardados; las estadísticas del periodo anual o del total histórico pueden ser parciales si no se dispone de más sorteos. Las estadísticas describen el pasado y no predicen sorteos futuros.
