# Configuración de Dataverse en PRE y PRO (PLATICA)

Opciones propias de PLATICA y las de Dataverse que PLATICA necesita. Se ponen en el contenedor de Dataverse como
variables de entorno (`DATAVERSE_…`) o como opciones `-D…` de la JVM; las que empiezan por `:` son ajustes de base de
datos y se cambian por la API. Una opción vacía o sin poner deja el comportamiento estándar de Dataverse.

`<PRO>` = dirección de la web de PLATICA en producción (en PRE, `https://platica-web-pre.rediris.es`).

## Roles y permisos

Rama `feature/platica-roles-migration`. Detalles: `doc/platica/roles.md`.

| Variable de entorno | PRE | PRO | Qué hace |
|---|---|---|---|
| `DATAVERSE_UI_PLATICA_HIDE_BUILTIN_ROLES` | `true` | `true` | El panel "Roles" y el diálogo "Asignar roles" muestran solo los roles personalizados (PLATICA) |
| `DATAVERSE_UI_PLATICA_HIDE_GLOBAL_GROUPS` | `true` | `true` | El campo "Usuarios/grupos" de "Asignar roles" no ofrece `:authenticated-users`, `:AllUsers` ni grupos de IP o de dominio de correo |
| `DATAVERSE_UI_PLATICA_LOCK_DEFAULT_CONTRIBUTOR_ROLE` | `true` | `true` | Se oculta la pregunta del rol de quien crea un dataset; siempre `contributor` |
| `DATAVERSE_UI_PLATICA_MANAGE_USERS_URL` | `https://platica-web-pre.rediris.es/core-admon/super-admin` | `<PRO>/core-admon/super-admin` | "Gestionar usuarios" del Dashboard enlaza con Core-Admon; se bloquea `/dashboard-users.xhtml` y se oculta "Grupos" en el menú Editar de las colecciones |
| `DATAVERSE_UI_PLATICA_CREATOR_ROLE_ALIAS` | `Admin_PLATICA` | `Admin_PLATICA` | Quien crea una colección recibe Admin PLATICA en lugar de `admin` |

Después de desplegar, el equipo ejecuta la migración de `admin` a Admin PLATICA
(`scripts/platica/roles-migration/README.md`). En PRO, comprobar antes que existe el rol `Admin_PLATICA`: si no,
Dataverse usa `admin` y lo avisa en el log.

## Cabecera común (widget de PLATICA)

En `develop-dialnet` desde el PR #5. Detalles: `doc/platica/common-header.md`.

| Opción | PRE | PRO | Qué hace |
|---|---|---|---|
| `DATAVERSE_UI_PLATICA_NAVBAR_SCRIPT_URL` | `https://platica-web-pre.rediris.es/sas/core-navbar/v1.0.0/shared-navbar.esm.js` | `<PRO>/sas/core-navbar/v1.0.0/shared-navbar.esm.js` | Script del widget; vacía = cabecera original de Dataverse |
| `DATAVERSE_UI_PLATICA_KEYCLOAK_CLIENT_ID` | `dataverse-client-public` | cliente público del realm de PRO | Cliente de Keycloak con el que el widget obtiene su token |
| `DATAVERSE_UI_PLATICA_PROFILE_URL` | (sin poner: por defecto `https://platica-web-pre.rediris.es/es/mi-cuenta`) | **obligatoria:** `<PRO>/es/mi-cuenta` | Enlace "Ver perfil" del menú de usuario |
| `DATAVERSE_UI_LOCALE_COOKIE_NAME` | `PLATICA_lang` | `PLATICA_lang` | Cookie de idioma compartida con el resto de PLATICA |
| `DATAVERSE_UI_LOCALE_COOKIE_DOMAIN` | `rediris.es` | `rediris.es` (o el dominio de PRO) | Dominio de esa cookie |
| `:NavbarGuidesUrl` (BD) | `https://platica-web-pre.rediris.es/es/documentacion/` | `<PRO>/es/documentacion/` | Enlace "Guía de usuario" |
| `:NavbarSupportUrl` (BD) | `https://platica-web-pre.rediris.es/es/contacto/` | `<PRO>/es/contacto/` | Enlace "Soporte" |

Los ajustes de base de datos se cambian así (con un token de superusuario si la API de administración está
protegida):

```bash
curl -X PUT -d 'https://…/es/documentacion/' http://localhost:8080/api/admin/settings/:NavbarGuidesUrl
curl -X PUT -d 'https://…/es/contacto/'      http://localhost:8080/api/admin/settings/:NavbarSupportUrl
```

## Sincronización de grupos de Keycloak

Ya activa en PRE (valores tomados del contenedor el 2026-12-01). PRO necesita lo mismo, con su propio cliente:

```properties
dataverse.auth.oidc.sync.enabled=true
dataverse.auth.oidc.sync.client-id=dataverse-sync
dataverse.auth.oidc.sync.client-secret=***          # secreto del cliente; nunca en el repositorio
dataverse.auth.oidc.sync.role-admin=Admin_PLATICA
dataverse.auth.oidc.sync.role-curator=Curador_PLATICA
dataverse.auth.oidc.sync.role-user=Usuario_PLATICA
dataverse.auth.oidc.sync.interval-minutes=15
```

En Keycloak, cada institución que deba sincronizarse necesita el atributo `dataverse-alias` (alias de su colección)
y sus grupos de rol (`admins`, `curators`, `users`), el atributo `tenant_role_dataverse`. En PRE, a 2026-12-01, solo
`tenant-1` (`ur`) los tiene. Los atributos se guardan en caché 5 minutos (`dataverse.auth.oidc.sync.cache-max-age`).

## País del editor en los metadatos

En `develop-dialnet` desde el PR #7. Detalles: `doc/platica/metadata-exports.md`.

| Opción | PRE | PRO | Qué hace |
|---|---|---|---|
| `dataverse.platica.publisher-country` | (sin poner: por defecto `ES`) | (sin poner: por defecto `ES`) | País del editor en Schema.org y Croissant; vacía = no se emite |

Tras desplegar, regenerar las exportaciones en caché: `/api/admin/metadata/reExportAll`.
