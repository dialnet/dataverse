# Roles, permisos y grupos en Dataverse (PLATICA)

## Modelo

```
  QUIÉN (asignatario)                 QUÉ (rol = conjunto de permisos)          DÓNDE (punto de definición)
  ───────────────────                 ────────────────────────────────          ───────────────────────────
  @usuario      (authenticateduser)   dataverserole                             árbol de dvobject:
  &explicit/…   (explicitgroup:       ├─ alias, nombre                            raíz (colección)
                usuarios y grupos,    ├─ owner_id → colección donde se define      └─ ur (colección)
                de una colección)     │   (null = rol integrado)                       ├─ dataset
  :authenticated-users (integrado)    └─ permissionbits (16 permisos)                  │   └─ ficheros
  :AllUsers, IP, dominio de correo                                                     └─ subcolección …

                    ┌───────────────────────── roleassignment ─────────────────────────┐
                    │ assigneeidentifier (quién) │ role_id (qué) │ definitionpoint_id (dónde) │
                    └───────────────────────────────────────────────────────────────────┘
```

Los permisos de un usuario sobre un objeto son la **unión** de los roles asignados a él **o a cualquier grupo que lo
contenga**, en ese objeto **o en cualquiera de sus antecesores** (se heredan hacia abajo). Un rol definido en una
colección se puede asignar en ella y en todo lo que cuelga de ella; los roles PLATICA están definidos en la raíz.

Los 16 permisos (por orden de bit): AddDataverse · AddDataset · ViewUnpublishedDataverse · ViewUnpublishedDataset ·
DownloadFile · EditDataverse · EditDataset · ManageDataversePermissions · ManageDatasetPermissions ·
ManageFilePermissions · PublishDataverse · PublishDataset · LinkDataverse · LinkDataset · DeleteDataverse ·
DeleteDatasetDraft.

## Asignaciones automáticas

| Acción | Asignación | Código |
|---|---|---|
| Crear una colección | su creador recibe `admin` sobre ella; el rol por defecto de los creadores de datasets de la colección es `contributor` | `CreateDataverseCommand` |
| Crear un dataset | su creador recibe el rol por defecto de la colección sobre el dataset | `CreateNewDatasetCommand` |

En esta rama, el rol del creador de una colección es configurable:

| Opción | Variable de entorno | Por defecto |
|---|---|---|
| `dataverse.ui.platica.creator-role-alias` | `DATAVERSE_UI_PLATICA_CREATOR_ROLE_ALIAS` | `Admin_PLATICA` (vacía = `admin`, comportamiento de Dataverse) |

Esta y las demás opciones de roles traen por defecto el comportamiento de PLATICA
([ADR 0002](adr/0002-valores-por-defecto.md)); sus valores por entorno están en `doc/platica/configuracion.md`.

Si el alias configurado no existe, se usa `admin` y se avisa en el log. El rol del creador de un dataset sigue siendo
`contributor` (opción D del paso 2), fijado en todas las colecciones por `dataverse.ui.platica.lock-default-contributor-role`.

## Roles PLATICA

Roles personalizados de Dataverse (tabla `dataverserole`), definidos en la colección raíz. No son roles de Keycloak
ni de core-admon, y no se sincronizan con ellos (p. ej., `InstitutionAdmin` en core-admon no da "Admin PLATICA").

| Alias | Nombre | Permisos | Equivale a |
|---|---|---|---|
| `Admin_PLATICA` | Admin PLATICA | los 16 | `admin` integrado; gestión de la institución (≈ `InstitutionAdmin`) |
| `Curador_PLATICA` | Curador PLATICA | 12: todos salvo gestionar permisos y borrar colecciones | más amplio que `curator` |
| `Usuario_PLATICA` | Investigador PLATICA | AddDataset | quien puede crear datasets en la colección de su institución |

Migración de las asignaciones existentes: `scripts/platica/roles-migration/README.md`.

## Paso 2: permisos de edición de los datasets (decidido: opción D)

### Punto de partida

Las directrices piden migrar:
- **77 asignaciones de `contributor`**: añadir los 4 permisos de `contributor` a "Investigador PLATICA" (que pasaría a
  tener 5) y cambiar a esos usuarios a "Investigador PLATICA".
- **20 asignaciones de `admin`**: pasarlas a "Admin PLATICA".

La parte de `admin` no tiene problema. La de `contributor` sí, por la regla de herencia del [modelo](#modelo) (un rol
da sus permisos en el objeto donde se asigna y en todo lo que cuelga de él) y por la sincronización con Keycloak.

### La sincronización de Keycloak y los grupos `<n>-kc-*`

Desde el PR #3 de `develop-dialnet`, Dataverse da permisos automáticamente según los grupos de Keycloak:

1. En Keycloak, cada institución ("tenant") tiene tres grupos: `/platica/tenant-users/tenant-N/admins`,
   `…/curators` y `…/users`.
2. Cada institución tiene en Keycloak el atributo `dataverse-alias`, que dice cuál es su colección (p. ej. `ur`).
   Las instituciones sin ese atributo se ignoran.
3. Al iniciar sesión, y cada cierto tiempo, Dataverse copia esos grupos a grupos de Dataverse en esa colección
   (`2-kc-admins`, `2-kc-curators`, `2-kc-users`) y añade o quita a cada usuario. El `2` es el id de la
   colección `ur` en Dataverse, no el número de la institución en Keycloak.
4. Cada grupo recibe **un rol, una sola vez, en la colección**:

   | Grupo en Dataverse | Miembros en DEV (1-dic) | Opción | Rol en DEV |
   |---|---|---|---|
   | `2-kc-admins` | 9 | `dataverse.auth.oidc.sync.role-admin` | Admin PLATICA |
   | `2-kc-curators` | 4 | `dataverse.auth.oidc.sync.role-curator` | Curador PLATICA |
   | `2-kc-users` | 0 (10 hasta finales de noviembre) | `dataverse.auth.oidc.sync.role-user` | **Investigador PLATICA** |

5. Los miembros de `/platica/admins` en Keycloak pasan a ser superusuarios de Dataverse.

Es decir, **todos los usuarios de una institución tienen "Investigador PLATICA" sobre la colección entera de su
institución**. Hoy ese rol solo tiene `AddDataset`, que es un permiso de colección: solo sirve para crear datasets, y
no da nada sobre los datasets (por eso tampoco aparece en las pantallas de permisos de un dataset).

La sincronización **solo añade** roles a los grupos, **nunca los quita**: si se cambia `role-user`, el grupo recibe el
rol nuevo y conserva el antiguo.

### La consecuencia de añadir los 4 permisos de `contributor`

No es lo mismo que el `contributor` automático: **la diferencia no está en el rol, sino en dónde se asigna.**

**Hoy: `contributor` asignado sobre cada dataset**
```
ur (colección)
 ├─ dataset A   ← Ana: contributor   (asignado SOBRE el dataset A)
 ├─ dataset B   ← Luis: contributor  (asignado SOBRE el dataset B)
 └─ dataset C
```
Ana puede editar A, pero no B ni C.

**"Investigador PLATICA" asignado al grupo sobre la colección**
```
ur (colección)  ← grupo 2-kc-users (los usuarios de la institución): Investigador PLATICA   (SOBRE la colección)
 ├─ dataset A     ┐
 ├─ dataset B     ├─ todo lo que cuelga de "ur" lo hereda
 └─ dataset C     ┘
```
Si el rol gana los 4 permisos, esa misma asignación da a todos los miembros, **sobre todos los datasets de `ur`**
(borradores de otros incluidos): ver lo no publicado (`ViewUnpublishedDataset`), descargar ficheros, también los
restringidos (`DownloadFile`), editar (`EditDataset`) y borrar borradores (`DeleteDatasetDraft`). Lo mismo en cada
institución sincronizada.

Las 77 asignaciones migradas y los datasets nuevos sí estarían bien, porque el rol iría sobre un solo dataset. El único
problema es la asignación a nivel de colección del grupo `-kc-users`, donde el mismo rol significaría "crear" en la
colección y "editar" en todos sus datasets. Dataverse lo evita con dos roles: `dsContributor` (solo `AddDataset`, para
colecciones) y `contributor` (los 4 de edición, para cada dataset).

### Las cuatro opciones

| Opción | Qué se hace | Resultado |
|---|---|---|
| **A. Un rol con 5 permisos** (lo pedido) | Añadir los 4 permisos a Investigador PLATICA | Lo más sencillo, pero cada usuario de una institución puede editar todos los datasets de su institución |
| **B. Dos roles** (recomendada) | Investigador PLATICA se queda con `AddDataset` (para la sincronización). Un rol nuevo, "Autor PLATICA", recibe los 4 de edición y se da a cada creador sobre su dataset | Mismo comportamiento que hoy, solo roles PLATICA, sin tocar la sincronización |
| **C. Dos roles, nombres cambiados** | Investigador PLATICA recibe los 5 y se usa solo en datasets. La sincronización pasa a usar un rol nuevo que solo permite crear | Mismo resultado que B, pero con un paso manual, un orden estricto y coordinación con la sincronización |
| **D. Mantener `contributor` en los datasets** | No migrar los 77; los datasets nuevos siguen dando `contributor` (ya oculto en el panel "Roles") | Como hoy, sin rol nuevo, pero sigue usándose un rol integrado |

#### Opción B

1. Crear **"Autor PLATICA"** (`Autor_PLATICA`) en la colección raíz, con `ViewUnpublishedDataset`, `DownloadFile`,
   `EditDataset` y `DeleteDatasetDraft` (raíz → Permisos → Roles → "+ Añadir Nuevo Rol", como superusuario).
2. Investigador PLATICA no cambia.
3. Los datasets nuevos dan "Autor PLATICA" a su creador: cambiar el rol por defecto de las colecciones (por SQL, porque
   la API solo admite roles de la propia colección) y la configuración de las colecciones nuevas.
4. Las 77 asignaciones de `contributor` pasan a "Autor PLATICA" sobre los mismos datasets (mapeo del script `04`).
5. No hay efecto a nivel de institución, así que no hace falta consultarlo con el equipo.

#### Opción C

| Rol | Permisos | Dónde | Quién lo da |
|---|---|---|---|
| Investigador PLATICA | 5 (crear + los 4 de edición) | cada dataset | crear un dataset + las 77 migradas |
| rol nuevo, p. ej. `Miembro_PLATICA` | `AddDataset` | colección de la institución | la sincronización, a los grupos `-kc-users` |

Como la sincronización no quita roles, hay que seguir este orden:

1. Copia de seguridad (`01`).
2. Crear `Miembro_PLATICA` en la raíz.
3. En el entorno, `DATAVERSE_AUTH_OIDC_SYNC_ROLE_USER=Miembro_PLATICA`, reiniciar y lanzar la sincronización
   (`POST /api/admin/oidc/sync`).
4. **Quitar a mano** Investigador PLATICA de los grupos `-kc-users` (hoy solo `2-kc-users` en `ur`).
5. **Solo entonces**, `02` (Investigador PLATICA: 2 → 32858). Antes del paso 4, toda la institución podría editarlo
   todo durante ese intervalo.
6. Reindexar permisos en Solr (`POST /api/admin/index/perms`): el cambio por SQL no lo avisa.
7. `03` y `04`, tal como están.

Riesgos frente a B: también son 4 roles PLATICA; el orden 3 → 4 → 5 hay que repetirlo en DEV, PRE y PRO; si alguien asigna
"Investigador PLATICA" en una colección, da edición sobre toda ella; y hay que coordinarse con el autor de la
sincronización.

### Decisión (2026-12-01): opción D

- **Investigador PLATICA se queda solo con `AddDataset`.** Es el rol del grupo `<id>-kc-users` sobre la colección de
  su institución (fila de `roleassignment` que crea la sincronización): sirve para crear datasets en ella.
- **Quien crea un dataset sigue recibiendo `contributor` solo sobre ese dataset,** y con él los 4 permisos de
  edición. El paso 3 (`lock-default-contributor-role`) fija ese rol en todas las colecciones.
- **No se migran las asignaciones de `contributor`** (78 en DEV el 2026-12-01) ni se cambian sus permisos.
- **La migración se limita a `admin` → Admin PLATICA** (`scripts/platica/roles-migration/`).

Comprobado en DEV el 2026-12-01 con `usuariour` (miembro de `2-kc-users`): puede crear datasets en `ur` y editar los
suyos (7 de los 17 datasets de `ur`), pero no los de otros. Con la opción A podría editar los 17.

Contrapartida: como el paso 1 oculta los roles integrados en el diálogo "Asignar roles", `contributor` no se puede
dar a mano desde la interfaz (p. ej., a un coautor). En un dataset solo se ofrecen Admin PLATICA y Curador PLATICA, y
este último también permite publicar. Si hiciera falta, la opción B (un rol PLATICA de edición, "Autor PLATICA") lo
resolvería.

Nota sobre DEV: el 1-dic el rol `users` de `tenant-1` (la institución de `ur`) estuvo desactivado unas horas en
Keycloak (atributo renombrado a `tenant_role_dataverse_disabled`) y la sincronización vació `2-kc-users`; al
restaurar `tenant_role_dataverse` volvió a llenarlo (10 miembros). Desactivar un rol en Keycloak es la forma prevista
de quitarlo a toda la institución; los atributos se guardan en caché 5 minutos
(`dataverse.auth.oidc.sync.cache-max-age`).
