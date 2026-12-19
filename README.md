# PrimiSimple Pro (BonoPrimi)

Aplicación Android para Bonoloto y La Primitiva. Permite generar y copiar apuestas equilibradas, calientes, frías o aleatorias; incluir complementario y reintegro; guardar y borrar combinaciones localmente; y consultar resultados en una pestaña independiente.

La aplicación tiene las pestañas Generador, Boleto, Histórico, Guardadas y Verificar. Boleto permite rellenar una combinación y muestra las apariciones de cada número en el periodo seleccionado. Verificar compara las apuestas guardadas con los sorteos almacenados desde su fecha de guardado e indica el mejor número de coincidencias, la distribución por cantidades de aciertos y las coincidencias de complementario o reintegro cuando están disponibles.

## Compilar

Abre el proyecto con Android Studio o ejecuta desde Windows:

```powershell
.\gradlew.bat assembleDebug
```

El APK de depuración se genera en `app\build\outputs\apk\debug\app-debug.apk`.

La app solicita la huella digital del dispositivo para desbloquearse mediante una clave Android Keystore con `CryptoObject`, y no utiliza un PIN. Si el dispositivo no tiene una huella configurada o compatible, muestra un aviso y no permite entrar. El botón de actualizar consulta los sorteos celebrados de Bonoloto y La Primitiva y los guarda en el dispositivo. Si SELAE no responde, intenta como respaldo Combinación Ganadora: sus páginas ofrecen resultados recientes y estadísticas de los últimos 50 sorteos, no un histórico completo. La app identifica esa fuente y conserva los resultados ya guardados; las estadísticas pueden ser parciales si no se dispone de más sorteos. Las estadísticas describen el pasado y no predicen sorteos futuros.
