# Soundboxd

Plataforma social de escritorio para reseñar y listar música (análogo musical de Letterboxd).
Proyecto final del curso **Ingeniería de Software (CIB02)** – FIEE UNI.
Grupo 3 – Sección O. Docente: Ing. M.I.A. Homar Dávila Padilla.

## Integrantes

| Integrante | Código | Rol |
|---|---|---|
| Frias Rojas, Ariel Amado | 20214026E | Backend |
| Oscco Silva, Johan Benjamin | 20231410D | Frontend y despliegue |
| Quispe Quiroz, David Orlando | 20234025D | Diseño y gestión |
| Solis Cordova, Valeria Mercedes | 20231245C | Base de datos |
| Tapia Taype, Bryan Michael | 20231406G | Seguridad, cuentas y pruebas |

## Módulos

| Módulo | Contenido | Estado |
|---|---|---|
| M1 Cuentas | Registro, inicio de sesión y roles | Implementado |
| M2 Catálogo | Búsqueda de álbumes, canciones y promedio | Implementado |
| M3 Reseñas | Borrador, publicación, edición y calificación de 1 a 5 | Implementado |
| M4 Listas | Listas de álbumes públicas o privadas | Implementado |
| M5 Red social | Seguir usuarios y ver su actividad | Implementado |
| M6 Moderación | Reportar, ocultar y restituir reseñas | Implementado |

La interfaz tiene 8 pantallas y trabaja con los servicios reales contra SQL Server. La versión entregada es la etiqueta `v1.0-congelado`.

## Tecnologías

- Java, JDK 21
- JavaFX (aplicación de escritorio)
- Patrón MVC
- Microsoft SQL Server vía JDBC (`mssql-jdbc`) con `PreparedStatement`
- Maven, JUnit 5 y jBCrypt
- IDE: IntelliJ IDEA 2025.3
- Visual Paradigm (diagramas UML)

## Arquitectura

![Arquitectura del backend de Soundboxd por capas](docs/diagramas/Arquitectura_Backend.drawio.png)

La vista usa los servicios, los servicios usan los DAO y solo los DAO consultan la base:

| Paquete (`com.soundboxd`) | Responsabilidad |
|---|---|
| `view`, `controller` | Pantallas JavaFX; solo llaman a servicios |
| `service` | Permisos, reglas de negocio y transacciones |
| `dao` | Consultas SQL con `PreparedStatement` |
| `model` | Clases del dominio |
| `security` | Control de acceso y hash de contraseñas |
| `util` | Conexión, transacciones, validación y errores |

### Ejemplo: crear una lista con sus álbumes

La operación es atómica: si falla un álbum, no queda ni la lista ni ningún álbum.

![Secuencia de creación de una lista dentro de una transacción](docs/diagramas/Secuencia_Crear_Lista.png)

El archivo editable de ambos diagramas es [`Arquitectura_Backend.drawio`](docs/diagramas/Arquitectura_Backend.drawio).

### Diagramas UML

Los 7 diagramas están en [`docs/Soundboxd.vpp`](docs/Soundboxd.vpp) (Visual Paradigm) y exportados como imagen en `docs/diagramas/img/`:

| Diagrama | Imagen |
|---|---|
| Paquetes | [`Diagrama_01_Paquetes.png`](docs/diagramas/img/Diagrama_01_Paquetes.png) |
| Casos de uso de negocio | [`Diagrama_02_Casos_de_Uso_Negocio.png`](docs/diagramas/img/Diagrama_02_Casos_de_Uso_Negocio.png) |
| Casos de uso del sistema | [`Diagrama_03_Casos_de_Uso_Sistema.png`](docs/diagramas/img/Diagrama_03_Casos_de_Uso_Sistema.png) |
| Secuencia: crear lista | [`Diagrama_04_Secuencia_Crear_Lista.png`](docs/diagramas/img/Diagrama_04_Secuencia_Crear_Lista.png) |
| Actividades: escribir y publicar reseña | [`Diagrama_05_Actividades_Escribir_Publicar_Resena.png`](docs/diagramas/img/Diagrama_05_Actividades_Escribir_Publicar_Resena.png) |
| Estados: reseña | [`Diagrama_06_Estados_Resena.png`](docs/diagramas/img/Diagrama_06_Estados_Resena.png) |
| Componentes | [`Diagrama_07_Componentes.png`](docs/diagramas/img/Diagrama_07_Componentes.png) |

Las fichas de los 21 casos de uso están en [`docs/fichas-casos-uso.docx`](docs/fichas-casos-uso.docx).

## Cómo ejecutarlo

### Requisitos

- JDK 21
- Maven (IntelliJ IDEA ya lo incluye)
- Microsoft SQL Server con TCP/IP en el puerto 1433 y autenticación de SQL Server

### 1. Crear la base de datos

En una copia local de `db-scripts/00_crear_bd_y_usuario.sql`, reemplaza `CAMBIAR_CLAVE` por una clave propia. Luego ejecuta, en este orden:

1. `00_crear_bd_y_usuario.sql`
2. `01_esquema.sql`
3. `02_datos_ejemplo.sql`
4. `03_vistas_consultas.sql`

No subas al repositorio el script con tu clave.

### 2. Configurar la conexión

Copia `src/main/resources/db.properties.example` como `db.properties` en la misma carpeta y escribe la clave que usaste. Git ignora ese archivo.

### 3. Ejecutar

```bash
mvn javafx:run
```

### Pruebas

```bash
mvn clean test
```

El proyecto tiene 91 pruebas automatizadas. Las pruebas de base de datos se omiten si no hay conexión; revisa que el contador `Skipped` sea 0.

### Generar el ejecutable

```bash
mvn clean package
java -jar target/Soundboxd.jar
```

El `.jar` no incluye la clave: coloca tu `db.properties` en la misma carpeta que el `.jar`.

### Cuentas de ejemplo

La base trae 5 cuentas de ejemplo: `usuario1` a `usuario4` (rol USUARIO) y `moderador1` (rol MODERADOR, con acceso al panel de moderación; clave de demostración `Moder1234`). También se puede crear una cuenta propia desde «Registrarse».

## Estructura del repositorio

| Carpeta | Contenido |
|---|---|
| `src/` | Código fuente y pruebas |
| `db-scripts/` | Scripts SQL de la base de datos |
| `db-backup/` | Respaldo de la base de datos (`SoundboxdDB.bak`) y `RUTA.txt` |
| `docs/` | Archivo `.vpp`, diagramas, fichas de casos de uso, diccionario de datos, documento de sustentación e insumos (`docs/insumos/`: requerimientos, roles y permisos, seguridad, plan y reporte de pruebas, Gantt) |

## Base de datos

![Diagrama entidad-relación de Soundboxd](docs/diagramas/img/ER_Soundboxd.png)

Detalle de tablas y columnas: [diccionario de datos](docs/diccionario-datos.docx).

## Backup de la base de datos

Ubicación: [`/db-backup`](db-backup/). La carpeta contiene el respaldo `SoundboxdDB.bak` (SQL Server, unos 5 MB) y el archivo [`RUTA.txt`](db-backup/RUTA.txt) con el nombre exacto, la huella SHA-256 y los pasos de restauración. El respaldo incluye el esquema, los índices, las vistas y los datos de ejemplo (10 artistas, 25 álbumes, unas 100 canciones, 5 usuarios, 15 reseñas, 4 listas y 6 seguimientos).

Restaurarlo en otro equipo (SSMS, conectado con un usuario administrador):

1. Copia `SoundboxdDB.bak` a una carpeta del equipo, por ejemplo `C:\temp`.
2. Consulta los nombres lógicos de los archivos:

   ```sql
   RESTORE FILELISTONLY FROM DISK = N'C:\temp\SoundboxdDB.bak';
   ```

3. Restaura la base, cambiando la carpeta de datos por la de tu instancia:

   ```sql
   RESTORE DATABASE SoundboxdDB
   FROM DISK = N'C:\temp\SoundboxdDB.bak'
   WITH MOVE N'SoundboxdDB'     TO N'<carpeta de datos>\SoundboxdDB.mdf',
        MOVE N'SoundboxdDB_log' TO N'<carpeta de datos>\SoundboxdDB_log.ldf',
        REPLACE;
   ```

4. Los inicios de sesión no viajan en el respaldo. Crea el de la aplicación con una clave propia y vincúlalo al usuario de la base:

   ```sql
   USE master;
   CREATE LOGIN soundboxd_app WITH PASSWORD = N'<tu clave>', DEFAULT_DATABASE = SoundboxdDB,
         CHECK_POLICY = ON, CHECK_EXPIRATION = OFF;
   USE SoundboxdDB;
   ALTER USER soundboxd_app WITH LOGIN = soundboxd_app;
   ```

5. Escribe esa misma clave en `db.properties` (paso 2 de «Cómo ejecutarlo») y ejecuta la aplicación.

## Cómo contribuir

Cada integrante trabaja en su rama y une sus cambios a `main` mediante pull request con una aprobación.
