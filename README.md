# PrimiSimple Pro (BonoPrimi)

Aplicación Android para Bonoloto y La Primitiva. Permite generar y copiar apuestas equilibradas, calientes, frías o aleatorias; incluir complementario y reintegro; guardar y borrar combinaciones localmente; consultar resultados en una pestaña independiente; y ver estadísticas por total histórico, año anterior y año en curso, con apariciones, ausencias totales y ausencias consecutivas desde la última aparición. Al generar apuestas, también indica para cada número si es caliente (top 12), frío (los 6 menos frecuentes) o intermedio, con su frecuencia y ausencias.

## Compilar

Abre el proyecto con Android Studio o ejecuta desde Windows:

```powershell
.\gradlew.bat assembleDebug
```

El APK de depuración se genera en `app\build\outputs\apk\debug\app-debug.apk`.

La app crea un PIN en el primer inicio. El botón de actualizar consulta los sorteos celebrados de Bonoloto y La Primitiva y los guarda en el dispositivo. Si SELAE no responde para uno de los juegos, se informa cuál falló y se conservan los resultados ya guardados. Las estadísticas describen el pasado y no predicen sorteos futuros.
