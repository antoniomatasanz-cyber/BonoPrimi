# PrimiSimple Pro (BonoPrimi)

Aplicación Android para Bonoloto y La Primitiva. Permite generar y copiar apuestas equilibradas, calientes, frías o aleatorias; incluir complementario y reintegro; guardar y borrar combinaciones localmente; consultar resultados en una pestaña independiente; y ver estadísticas de los últimos 3 o 6 meses, con apariciones y sorteos en los que cada número no salió.

## Compilar

Abre el proyecto con Android Studio o ejecuta desde Windows:

```powershell
.\gradlew.bat assembleDebug
```

El APK de depuración se genera en `app\build\outputs\apk\debug\app-debug.apk`.

La app crea un PIN en el primer inicio. Los resultados históricos se descargan del servicio público de SELAE y se guardan en el dispositivo. Si SELAE no responde, la app muestra el error y conserva los datos ya guardados. Las estadísticas muestran los números más frecuentes, los más fríos y los reintegros más repetidos; describen el pasado y no predicen sorteos futuros.
