-- 01-backup.sql: copia de seguridad (SOLO LECTURA) antes de migrar los roles.
--
-- Uso (desde esta carpeta; crea los CSV en el directorio actual del cliente):
--   PGPASSWORD=... psql -h <host> -p <puerto> -U dataverse -d dataverse -f 01-backup.sql
--
-- assignments-backup.csv   asignaciones de 'contributor' y 'admin' (entrada de 04-migrate-assignments.py)
-- default-roles-backup.csv rol por defecto de los creadores de datasets en cada colección
-- roles-backup.csv         todos los roles con sus permisos (permissionbits)

\copy (SELECT ra.id AS assignment_id, ra.assigneeidentifier AS assignee, r.alias AS role_alias, ra.definitionpoint_id, o.dtype AS definitionpoint_type, ra.privateurltoken FROM roleassignment ra JOIN dataverserole r ON r.id = ra.role_id JOIN dvobject o ON o.id = ra.definitionpoint_id WHERE r.alias IN ('contributor', 'admin') ORDER BY r.alias, ra.id) TO 'assignments-backup.csv' WITH CSV HEADER

\copy (SELECT d.id AS dataverse_id, d.alias, r.alias AS default_contributor_role FROM dataverse d LEFT JOIN dataverserole r ON r.id = d.defaultcontributorrole_id ORDER BY d.id) TO 'default-roles-backup.csv' WITH CSV HEADER

\copy (SELECT id, alias, name, owner_id, permissionbits FROM dataverserole ORDER BY id) TO 'roles-backup.csv' WITH CSV HEADER
