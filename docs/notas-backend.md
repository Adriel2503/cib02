# Backend de Soundboxd: estado, arquitectura y cómo continuar

Responsable: Frias Rojas, Ariel Amado. Versión final del 4 de diciembre de 2026.

Documento para las personas del equipo y para quien retome el trabajo. Diagrama que lo acompaña: `docs/diagramas/Arquitectura_Backend.drawio` (página 1: capas; página 2: secuencia de crear una lista).

## 1. Resumen

| Punto | Estado |
|---|---|
| Proyecto | Plataforma de escritorio para reseñar y listar música (curso CIB02, Grupo 3) |
| Tecnología | Java 21, JavaFX, SQL Server, JDBC, Maven |
| Backend de los módulos M2 a M6 | Escrito, compilado y probado: 91 pruebas del proyecto, 0 fallos, 0 errores, 0 omitidas |
| Dónde está | Rama `main`, congelada en la etiqueta `v1.0-congelado` (commit `f8195ea`) |
| Pantallas | Las 8 hechas, con los servicios reales contra SQL Server |
| Entrega final | 10 de diciembre de 2026 |

## 2. Reglas para quien continúe

- Todo el acceso a datos es con `PreparedStatement`. Nunca se une texto del usuario al SQL.
- La vista solo llama a servicios; los DAO y servicios no usan JavaFX.
- Las interfaces de servicio son un contrato con las pantallas: no renombrar ni quitar métodos. Lo nuevo se agrega como `default`.
- `main` está protegida: pull request con 1 aprobación, sin `push --force`.
- Commits con la cuenta del responsable (`Adriel2503`).
- Mensajes explicativos: título `tipo(ámbito): qué hiciste` y cuerpo con qué pasaba, qué cambia y por qué.
- Antes de operar en GitHub: `gh auth switch --user Adriel2503`.
- No subir `db.properties`, `*.bak`, `target/` ni `.idea/`.
- Pedir confirmación al responsable antes de hacer `push` o abrir el pull request.

## 3. Cómo compilar y probar

La PC de trabajo no tiene Java ni SQL Server instalados en Windows; se usa Docker.

1. Base de datos: contenedor `soundboxd-sql` (SQL Server 2022, puerto local 1433), con `db-scripts/00` a `03` ya ejecutados. Si está detenido: `docker start soundboxd-sql`.
2. Conexión: `src/main/resources/db.properties` (ignorado por Git). En otra PC se copia de `db.properties.example` y se pone la clave de `soundboxd_app`.
3. Pruebas, desde PowerShell en la raíz del repositorio:

```powershell
docker run --rm --network container:soundboxd-sql -v "${PWD}:/app" -v soundboxd-m2:/root/.m2 -w /app maven:3.9-eclipse-temurin-21 mvn -B -ntp clean test
```

Si no hay base o `db.properties`, las pruebas de base de datos **se omiten en silencio**: revisar que `Skipped` sea 0.

## 4. Arquitectura

```mermaid
flowchart TD
    C["controller"] --> V["view"]
    V --> SI["service: interfaces"]
    SI -.implementa.-> SV["service: *ServiceImpl"]
    SV --> SEC["security: ControlAcceso"]
    V --> AU["security: AuthService"]
    AU --> DI
    AU -->|view.Sesion| V
    SV --> DI["dao: interfaces"]
    DI -.implementa.-> DA["dao: *DAOImpl"]
    SV --> TX["util: Transaccion"]
    DA --> CX["util: ConexionBD"]
    TX --> CX
    CX --> DB[("SQL Server: SoundboxdDB")]
```

| Paquete | Contenido | Depende de | Responsable |
|---|---|---|---|
| `model` | `Usuario`, `Artista`, `Album`, `Cancion`, `Resena`, `Lista`, `ListaAlbum`, `Seguimiento`, `Rol`, `EstadoResena` | nada | Frias Rojas, Ariel Amado |
| `util` | `ConexionBD`, `Transaccion`, `ReglaNegocioException`, `Validador` | `db.properties` | Frias Rojas, Ariel Amado; Tapia Taype, Bryan Michael |
| `dao` | 7 interfaces y sus `*Impl`; apoyo: `ErroresSql`, `PatronLike` | `model`, `util` | Frias Rojas, Ariel Amado |
| `service` | Catálogo, reseñas, listas, social (interfaz e `Impl`) y `ModeracionService` | `dao`, `model`, `security`, `util` | Frias Rojas, Ariel Amado; moderación: Tapia Taype, Bryan Michael |
| `security` | `ControlAcceso`, `AuthService`, `PasswordHasher` | `model`, `util`, `dao`; `AuthService` usa además `view.Sesion` | Tapia Taype, Bryan Michael |
| `view`, `controller` | Navegación, sesión, tareas en segundo plano, formato y 8 controladores | `controller`: `view`, `model`; `view`: `service`, `security`, `model`, `util` | Oscco Silva, Johan Benjamin |

| Capa | Hace | No hace |
|---|---|---|
| Servicio | Permisos, validación, reglas, transacciones | SQL, JavaFX |
| DAO | SQL y mapeo; traduce `SQLException` a `ReglaNegocioException` | Reglas, permisos |
| Modelo | Datos | Acceso a datos |

Orden dentro de un método de servicio que modifica datos: permiso, validación, regla, DAO. Cuando hace falta saber quién es el dueño (reseñas, listas), primero se lee el registro y luego se comprueba el permiso.

### Decisiones

| Decisión | Motivo | Descartado |
|---|---|---|
| Tres capas | Lo pide el curso | Hexagonal: más código sin beneficio para 8 tablas |
| JDBC directo | Regla del curso | Spring, Hibernate |
| Inyección por constructor | Permite sustituir los DAO | Contenedor de inyección, singletons |
| Una conexión por operación | Aplicación de escritorio | Pool de conexiones |

Cada `*ServiceImpl` tiene un constructor sin argumentos (producción) y otro que recibe sus dependencias.

Patrones: DAO, Service Layer, inyección por constructor, Execute Around (`Transaccion`). SOLID: una responsabilidad por clase y servicios que dependen de interfaces de DAO. Concesiones: el constructor sin argumentos nombra clases concretas; `ListaDAO` expone `Connection`; `AuthService` y `ModeracionService` son clases, no interfaces.

## 5. Contrato de los servicios

`Usuario actor` es quien actúa; `null` es un visitante. Todos los errores salen como `ReglaNegocioException`, con mensaje en español listo para mostrar.

| Servicio | Métodos | Permiso |
|---|---|---|
| `CatalogoService` | `buscarAlbumes(texto)`, `obtenerAlbum(id)`, `listarCanciones(id)`, `promedioAlbum(id)` | Libre |
| | `crearAlbum(actor, album)`, `actualizarAlbum(actor, album)`, `eliminarAlbum(actor, id)` | Moderador |
| `ResenaService` | `listarPorAlbum(idAlbum)` | Libre |
| | `guardarBorrador(actor, idAlbum, calificacion, texto)`, `listarMias(actor)` | Con sesión |
| | `publicar(actor, id)` | Autor |
| | `editar(actor, id, calificacion, texto)`, `eliminar(actor, id)` | Autor, si no está en moderación |
| `ListaService` | `crearListaConAlbumes(actor, nombre, descripcion, esPublica, ids)`, `listarMisListas(actor)` | Con sesión |
| | `agregarAlbum`, `quitarAlbum`, `reordenar`, `eliminarLista` | Dueño |
| | `obtenerLista(actor, id)`, `listarAlbumes(actor, id)` (nuevos) | Pública, o dueño |
| | `obtenerLista(id)` | Libre, solo listas públicas |
| `SocialService` | `seguir`, `dejarDeSeguir`, `listarSeguidos`, `actividadReciente(actor, limite)`, `buscarUsuarios(actor, texto)` (nuevo) | Con sesión |

Los métodos nuevos son `default` en la interfaz: las implementaciones reales los sobrescriben y otra que no lo haga lanza `UnsupportedOperationException`.

## 6. Reglas de negocio

| Regla | Dónde |
|---|---|
| Calificación entera de 1 a 5; texto máximo 2000 | `ResenaServiceImpl` y `CHECK` |
| Una reseña por usuario y álbum | `ResenaServiceImpl` y `UNIQUE` |
| Guardar borrador actualiza el borrador existente; solo se publica un borrador | `ResenaServiceImpl` |
| Solo las reseñas `PUBLICADA` se ven en el álbum y cuentan en el promedio | `ResenaDAOImpl`, `vw_promedio_album` |
| Promedio 0 si no hay reseñas publicadas | `CatalogoServiceImpl` |
| Álbum: título máximo 200, año 1900 a 2100 | `CatalogoServiceImpl` |
| La búsqueda cubre título, artista y género | `AlbumDAOImpl` |
| Lista: nombre máximo 100, descripción máximo 500, sin álbumes repetidos | `ListaServiceImpl` |
| Solo el dueño modifica su lista | `ListaServiceImpl` |
| Una reseña `REPORTADA` u `OCULTA` no se edita ni se elimina; al restituirla vuelve a poder hacerse | `ResenaServiceImpl`, `ResenaDAOImpl` |
| Sin usuario solo se obtienen listas públicas; una privada responde "La lista no existe." | `ListaServiceImpl` |
| No seguirse a sí mismo ni dos veces | `SocialServiceImpl`, `CHECK`, clave primaria |
| Una cuenta desactivada no aparece en búsquedas, seguidos ni feed, y no se puede seguir | `SocialServiceImpl`, `UsuarioDAOImpl`, `SeguimientoDAOImpl`, `ResenaDAOImpl` |
| La baja es lógica: se conservan el seguimiento y las reseñas publicadas | `USUARIO.activo` |

## 7. Transacciones y errores

`util/Transaccion` abre la conexión, desactiva `autoCommit`, ejecuta, hace `commit` y ante cualquier fallo hace `rollback`. La usan `crearListaConAlbumes`, `agregarAlbum` y `reordenar`.

**Trampa a evitar:** atrapar solo `SQLException` para hacer `rollback` no sirve, porque los DAO lanzan `ReglaNegocioException`; al restaurar `autoCommit` se confirmarían datos parciales.

Los métodos de `ListaDAO` que reciben `Connection` no la cierran ni hacen `commit`.

| Código SQL Server | Significado | Tratamiento |
|---|---|---|
| 2627, 2601 | Duplicado | Mensaje específico (reseña, seguimiento, álbum en lista, usuario) |
| 547 | Clave foránea o `CHECK` | Mensaje según la operación |
| Otro | Fallo técnico | "No se pudo ...", conservando la causa |

Configuración: `ConexionBD` busca `db.properties` en la carpeta actual, luego junto al `.jar` y al final en el classpath. El `.jar` no lo incluye (filtro en `pom.xml`).

## 8. Pruebas

Los DAO y las reglas de negocio se prueban contra la base real (`src/test/java/com/soundboxd/dao/` y `service/`). `security` tiene sus propias pruebas (cuentas y control de acceso). Sobre la versión congelada pasan las 91, con SQL Server real y sin pruebas omitidas. El `.jar` generado con `mvn clean package` se instaló y ejecutó en un equipo limpio el 3 de diciembre, siguiendo la guía desde cero y sin observaciones.

`pruebas/PruebaConBase` crea los datos y los borra al terminar. El 1 de diciembre se recorrieron con los servicios reales, en una pantalla virtual en Linux, Mis reseñas, Mis listas, moderación y Perfil. En Windows se hizo un recorrido manual con moderador1 y con una cuenta nueva: catálogo, detalle, reseñas, listas y moderación.

## 9. Estado final

### Backend (Frias Rojas, Ariel Amado)

| Tarea | Estado |
|---|---|
| Correcciones de integración | Hecho (1 al 3 de diciembre) |
| Entregar la versión final de este documento | Hecho (4 de diciembre) |

### Cierre de los pendientes de otras personas

**Oscco Silva, Johan Benjamin (pantallas)**

- [x] `view/Servicios.java` usa los servicios reales, incluida la moderación.
- [x] Editar y Eliminar deshabilitados en reseñas `REPORTADA` u `OCULTA` (Mis reseñas).
- [x] Las pantallas usan `listarAlbumes(actor, id)`.
- [x] Las 8 pantallas.

**Tapia Taype, Bryan Michael (cuentas y moderación)**

- [x] `AuthService` real, con rechazo de cuentas desactivadas.
- [x] `ModeracionService`, con la prueba de que no se edita una reseña reportada.
- [x] `AuthService` entrega la cuenta sin el hash de la contraseña.

**Quispe Quiroz, David Orlando (documento)**

- [x] El README y la guía de instalación usan `db.properties` (no `config.properties`).

### Decisiones cerradas (30 de noviembre)

1. Una reseña `REPORTADA` u `OCULTA` no se puede editar ni eliminar; si se restituye, vuelve a poder hacerse.
2. `obtenerLista(id)` solo devuelve listas públicas; las pantallas usan `obtenerLista(actor, id)`.

No cambian la base de datos ni las firmas de los servicios.

### Menor, del backend

Dos álbumes agregados a la vez a una lista podrían quedar en la misma posición. Muy improbable en una aplicación de escritorio.

## 10. Historial de trabajo

1. `Transaccion`, 6 DAO que faltaban y 4 servicios.
2. `db.properties` externo y fuera del `.jar`.
3. Métodos para las pantallas: álbumes de una lista, buscar usuarios, título del álbum en las reseñas.
4. Actualizar datos de una lista en `ListaDAO`.
5. Correcciones: búsqueda por género y cuentas desactivadas.
6. Revisión de código: correo de seguidos oculto, `.jar` sin clave, rollback, ids nulos, título del borrador y edición que no deshace la moderación.
7. 30 de noviembre: reseñas en moderación congeladas y `obtenerLista(id)` limitada a listas públicas.
8. 1 de diciembre: `ModeracionService.listarParaRevision` lista las reseñas reportadas y las ocultas, para poder restituir una reseña oculta desde el panel.
9. 2 y 3 de diciembre: pull requests #21 y #22 (textos de la pantalla de moderación y pruebas nuevas de reportadas y ocultas) y congelamiento del código en la etiqueta `v1.0-congelado`.

Detalle: `git log -- src/main/java/com/soundboxd/dao src/main/java/com/soundboxd/service`.
