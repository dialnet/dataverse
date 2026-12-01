# Migración de roles a los roles PLATICA

Sustituye el rol integrado `admin` por "Admin PLATICA" (definido en la colección raíz):

| Rol actual | Rol nuevo | Asignaciones en pre (2026-12-01) | Dónde |
|---|---|---|---|
| `admin` (Admin) | `Admin_PLATICA` (Admin PLATICA) | 20 | colecciones (creadores de colecciones) |

**`contributor` no se migra** (opción D, decidida el 2026-12-01): sigue siendo el rol que recibe quien crea un dataset,
solo sobre ese dataset, e "Investigador PLATICA" se queda con `AddDataset`. Darle los permisos de `contributor` a
"Investigador PLATICA" los extendería a todos los datasets de la colección, porque la sincronización de Keycloak lo
asigna al grupo `<id>-kc-users` sobre la colección entera. Detalles: `doc/platica/roles.md`.

## Requisitos

- Acceso de lectura a la BD de Dataverse (paso 01) y un **token API de superusuario** (paso 04).
  El token va en una variable de entorno; nunca en ficheros ni en el repositorio.
- Python 3 (solo biblioteca estándar) y `psql`.
- Dataverse desplegado con el código que lee `dataverse.ui.platica.creator-role-alias`
  (rama `feature/platica-roles-migration`), para que las colecciones nuevas no vuelvan a crear asignaciones de `admin`.

## Orden

1. Copia de seguridad (solo lectura): `psql … -f 01-backup.sql` → `assignments-backup.csv`, `default-roles-backup.csv`,
   `roles-backup.csv`. Guardarlos.
2. Revisar el plan sin escribir nada:
   ```bash
   ./04-migrate-assignments.py assignments-backup.csv --only admin                 # sin conexión
   SERVER_URL=… API_TOKEN=… ./04-migrate-assignments.py assignments-backup.csv --only admin --check
   ```
3. Ejecutar: `… --only admin --execute`. Revisa el informe `report-admin-*.csv`.
4. Desplegar con `DATAVERSE_UI_PLATICA_CREATOR_ROLE_ALIAS=Admin_PLATICA`.

## Comprobación

```sql
-- Debe dar 0
SELECT count(ra.id) FROM dataverserole r JOIN roleassignment ra ON ra.role_id = r.id WHERE r.alias = 'admin';
```
Y en la interfaz: quien creó una colección sigue pudiendo administrarla (ahora como "Admin PLATICA"), y una colección
nueva da "Admin PLATICA" a su creador.

## Vuelta atrás

- Asignaciones: `./04-migrate-assignments.py assignments-backup.csv --only admin --rollback --execute`.
  Devuelve `admin` y retira "Admin PLATICA", a partir de la copia de seguridad.
- Código: dejar vacía `dataverse.ui.platica.creator-role-alias` → vuelve el comportamiento de Dataverse.
