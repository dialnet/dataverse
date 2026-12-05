# Configuración de Dataverse por entorno (PLATICA)

Opciones propias de PLATICA y las de Dataverse que PLATICA necesita, con su valor en cada entorno. Los entornos y sus
nombres están en la [ADR 0001](adr/0001-entornos.md): **Local**, **DEV** (`*-pre.rediris.es`, pese al nombre),
**PRE** (`stage.platica.gob.es`) y **PRO** (`platica.gob.es`).

Se ponen en el contenedor de Dataverse como variables de entorno (`DATAVERSE_…`) o como opciones `-D…` de la JVM; las
que empiezan por `:` son ajustes de base de datos y se cambian por la API.

**Valores por defecto** ([ADR 0002](adr/0002-valores-por-defecto.md)): las opciones de PLATICA ya traen el
comportamiento de PLATICA, con las direcciones de DEV. "(por defecto)" en una celda quiere decir que en ese entorno no
hace falta ponerla. Para volver al comportamiento estándar de Dataverse: `false` en las opciones de sí/no y valor
vacío en las de texto.

"Por confirmar" = valor que aún no conocemos; se completa aquí cuando se sepa. Las direcciones de PRE y PRO se han
deducido de las de DEV (mismas rutas en otro dominio): hay que comprobarlas antes de desplegar.

## Roles y permisos

Detalles: `doc/platica/roles.md`.

| Opción (variable de entorno) | Por defecto | Local y DEV | PRE | PRO |
|---|---|---|---|---|
| `DATAVERSE_UI_PLATICA_HIDE_BUILTIN_ROLES` | `true` | (por defecto) | (por defecto) | (por defecto) |
| `DATAVERSE_UI_PLATICA_HIDE_GLOBAL_GROUPS` | `true` | (por defecto) | (por defecto) | (por defecto) |
| `DATAVERSE_UI_PLATICA_LOCK_DEFAULT_CONTRIBUTOR_ROLE` | `true` | (por defecto) | (por defecto) | (por defecto) |
| `DATAVERSE_UI_PLATICA_MANAGE_USERS_URL` | `https://platica-web-pre.rediris.es/core-admon/super-admin` | (por defecto) | **`https://stage.platica.gob.es/core-admon/super-admin`** (por confirmar la ruta) | **`https://platica.gob.es/core-admon/super-admin`** (por confirmar la ruta) |
| `DATAVERSE_UI_PLATICA_CREATOR_ROLE_ALIAS` | `Admin_PLATICA` | (por defecto) | (por defecto) | (por defecto) |

Qué hace cada una:
- `HIDE_BUILTIN_ROLES`: el panel "Roles" y el diálogo "Asignar roles" muestran solo los roles personalizados (PLATICA).
- `HIDE_GLOBAL_GROUPS`: el campo "Usuarios/grupos" de "Asignar roles" no ofrece `:authenticated-users`, `:AllUsers`
  ni grupos de IP o de dominio de correo.
- `LOCK_DEFAULT_CONTRIBUTOR_ROLE`: se oculta la pregunta del rol de quien crea un dataset; siempre `contributor`.
- `MANAGE_USERS_URL`: "Gestionar usuarios" del Dashboard enlaza con Core-Admon, se bloquea `/dashboard-users.xhtml`
  y se oculta "Grupos" en el menú Editar de las colecciones. Vacía = página de usuarios de Dataverse.
- `CREATOR_ROLE_ALIAS`: quien crea una colección recibe ese rol en lugar de `admin`. Si el rol no existe, se usa
  `admin` y se avisa en el log. Vacía = `admin`.

Después de desplegar, el equipo de cada entorno ejecuta la migración de `admin` a Admin PLATICA
(`scripts/platica/roles-migration/README.md`). Antes, comprobar que el rol `Admin_PLATICA` existe en ese entorno.

## Cabecera común (widget de PLATICA)

En `develop-dialnet` desde el PR #5. Detalles: `doc/platica/common-header.md`. Estas opciones aún no siguen la
ADR 0002: sin configurar, Dataverse muestra su cabecera original.

| Opción | Por defecto | Local y DEV | PRE | PRO |
|---|---|---|---|---|
| `DATAVERSE_UI_PLATICA_NAVBAR_SCRIPT_URL` | vacía (cabecera original) | `https://platica-web-pre.rediris.es/sas/core-navbar/v1.0.0/shared-navbar.esm.js` | `https://stage.platica.gob.es/sas/core-navbar/v1.0.0/shared-navbar.esm.js` (por confirmar) | `https://platica.gob.es/sas/core-navbar/v1.0.0/shared-navbar.esm.js` (por confirmar) |
| `DATAVERSE_UI_PLATICA_KEYCLOAK_CLIENT_ID` | vacía (el widget queda como invitado) | `dataverse-client-public` | cliente público de PRE (por confirmar) | cliente público de PRO (por confirmar) |
| `DATAVERSE_UI_PLATICA_PROFILE_URL` | `https://platica-web-pre.rediris.es/es/mi-cuenta` | (por defecto) | **`https://stage.platica.gob.es/es/mi-cuenta`** | **`https://platica.gob.es/es/mi-cuenta`** |
| `DATAVERSE_UI_LOCALE_COOKIE_NAME` | `ui_locale` | `PLATICA_lang` | `PLATICA_lang` | `PLATICA_lang` |
| `DATAVERSE_UI_LOCALE_COOKIE_DOMAIN` | vacía (solo el host de Dataverse) | `rediris.es` | `platica.gob.es` (por confirmar) | `platica.gob.es` (por confirmar) |
| `:NavbarGuidesUrl` (BD) | enlace original de Dataverse | `https://platica-web-pre.rediris.es/es/documentacion/` | `https://stage.platica.gob.es/es/documentacion/` | `https://platica.gob.es/es/documentacion/` |
| `:NavbarSupportUrl` (BD) | enlace original de Dataverse | `https://platica-web-pre.rediris.es/es/contacto/` | `https://stage.platica.gob.es/es/contacto/` | `https://platica.gob.es/es/contacto/` |

Los ajustes de base de datos se cambian así (con un token de superusuario si la API de administración está
protegida):

```bash
curl -X PUT -d 'https://…/es/documentacion/' http://localhost:8080/api/admin/settings/:NavbarGuidesUrl
curl -X PUT -d 'https://…/es/contacto/'      http://localhost:8080/api/admin/settings/:NavbarSupportUrl
```

En Local los ajustes de base de datos son los de DEV, porque Local usa la base de datos de DEV.

## Sincronización de grupos de Keycloak

Activa en DEV (valores tomados del contenedor el 2026-12-01); PRE y PRO necesitan lo mismo, con su propio cliente.
En Local está desactivada (por defecto).

| Opción | Por defecto | DEV | PRE y PRO |
|---|---|---|---|
| `dataverse.auth.oidc.sync.enabled` | `false` | `true` | `true` |
| `dataverse.auth.oidc.sync.client-id` / `client-secret` | vacías (sin barrido periódico) | `dataverse-sync` / secreto del cliente | cliente de cada entorno |
| `dataverse.auth.oidc.sync.role-admin` | `admin` (rol integrado) | `Admin_PLATICA` | `Admin_PLATICA` |
| `dataverse.auth.oidc.sync.role-curator` | `curator` (rol integrado) | `Curador_PLATICA` | `Curador_PLATICA` |
| `dataverse.auth.oidc.sync.role-user` | `member` (rol integrado) | `Usuario_PLATICA` | `Usuario_PLATICA` |
| `dataverse.auth.oidc.sync.interval-minutes` | `15` | (por defecto) | (por defecto) |

El secreto del cliente nunca va en el repositorio. Si se activa la sincronización sin las tres opciones `role-*`, los
usuarios de Keycloak reciben los roles **integrados** (`admin`, `curator`, `member`), no los de PLATICA.

Opciones que no hace falta tocar (sus valores por defecto ya encajan con el Keycloak de PLATICA): `server-url` y
`realm` (se deducen de `dataverse.auth.oidc.auth-server-url`), `provider-id` (se detecta), `parent-group`
(`platica`), `tenants-group` (`tenant-users`), `superuser-group` (`admins`), `alias-attribute` (`dataverse-alias`),
`role-attribute` (`tenant_role_dataverse`), `group-prefix` (`kc`), `cache-max-age` (`300` s), `min-removals` (`5`),
`max-removal-ratio` (`0.2`) y `protected-users` (`dataverseAdmin`).

En Keycloak, cada institución que deba sincronizarse necesita el atributo `dataverse-alias` (alias de su colección)
y sus grupos de rol (`admins`, `curators`, `users`), el atributo `tenant_role_dataverse`. En DEV, a 2026-12-01, solo
`tenant-1` (`ur`) los tiene.

## País del editor en los metadatos

En `develop-dialnet` desde el PR #7. Detalles: `doc/platica/metadata-exports.md`.

| Opción | Por defecto | Local, DEV, PRE y PRO |
|---|---|---|
| `dataverse.platica.publisher-country` | `ES` | (por defecto) |

Vacía = no se emite el país. Tras desplegar, regenerar las exportaciones en caché: `/api/admin/metadata/reExportAll`.
