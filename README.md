# VEX (Android)

Aplicación nativa de Android (Kotlin + Jetpack Compose) con widgets de pantalla de inicio para consultar tasas de cambio de Venezuela (**Dólar BCV**, **Euro BCV**, **USDT Binance P2P**), brecha cambiaria, gráfico histórico interactivo tipo Binance y calculadora bidireccional offline.

## Características
- **Tasas en vivo + caché offline:** conectada al puente HTTPS en Cloudflare Workers (`tasas-bcv-bridge.jesreina23.workers.dev`) actualizado cada 30 minutos (`:00` y `:30` hora Venezuela).
- **2 Widgets de pantalla de inicio:** *VEX · Tarjeta Completa* (4×2) y *VEX · Tarjeta Compacta* (2×2) con refresco automático alineado (`:01` y `:31`) vía `WorkManager` y botón manual `⟳`.
- **Pestaña Mercado:** gráfico interactivo con *scrubbing* táctil (`24H`, `7D`, `1M`, `3M`, `1A`, `TODO`), modo *Línea / Velas OHLC* para USDT y buscador de tasas históricas por fecha desde 2023 con envío directo a la Calculadora.
- **Calculadora bidireccional instantánea:** convierte `Bs ↔ USD BCV / EUR BCV / USDT` al escribir, con copia en 1 toque y comparativa de brecha.
- **Doble tema editorial:** *Fintech Carbón Oscuro* y *Editorial Papel Claro*.
- **Auto-actualizador in-app:** detecta automáticamente nuevas versiones publicadas en **GitHub Releases**, descarga el APK con barra de progreso y abre el instalador nativo.

## Compilar una nueva versión Release
```powershell
.\gradlew.bat assembleRelease --no-daemon
```
El APK firmado se genera en `app\build\outputs\apk\release\app-release.apk` (requiere `vex-release.jks` y `keystore.properties` en la raíz, ambos excluidos de Git).
