# Claude Session Manager

## Estado
Fases 1 (estructura), 2 (sesiones), 3 (proyectos), 4 (indicadores), 5 (horarios), 6 (notificaciones) y 7 (búsqueda): código escrito, **sin probar en un dispositivo**.
Añadido: icono propio, exportar/importar (JSON) y contador de sesiones de trabajo (base v2 con migración).
También: verde automático al llegar la hora (cambia la regla original de confirmar a mano), etiqueta Google/Proton, orden natural y APK optimizado.
Último (0.11): fondo naranja, círculos brillantes, estrella de nuevo, material listo, filtro Google/Proton, vista en columnas (base v3).
Pendientes: 8 historial y notas, 9 avanzadas, 10 personalización, 11 pruebas, 12 optimización y APK.

## Arquitectura (MVVM)
Compose -> ViewModel (StateFlow) -> Repository -> Room
- `data/`: entidades, DAO, base de datos, repositorio.
- `ui/`: tema, pantalla, ViewModel.
- Dependencias creadas a mano en `SessionApp` (sin librería de inyección).
- `notifications/`: AlarmManager, aviso y receptor de arranque.
- Fase 8: tabla de historial (requerirá migración de Room, sin borrar datos).
- Fase 10: DataStore para preferencias.

## Límites de Android y decisiones
- Sin conexión con Claude ni permiso de internet: disponibilidad y hora se anotan a mano.
- Android 13+: hay que aceptar el permiso de notificaciones.
- Alarmas exactas: en Android 13+ usa USE_EXACT_ALARM (Google Play lo restringe; aquí se instala el APK).
- Tras "Forzar detención" no hay avisos hasta volver a abrir la app.
- El ahorro de batería de algunas marcas puede retrasar avisos.
- Desinstalar borra los datos: exporta antes una copia (JSON sin cifrar).
- `debug.p12` es una firma personal: usar repositorio privado.

## Errores conocidos
Ninguno detectado; aún no se ha compilado.

## Compilar
GitHub Actions -> flujo APK -> artefacto `session-manager-apk`.
