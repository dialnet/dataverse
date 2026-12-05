# 0001. Nombres de los entornos

- Estado: Aceptada
- Fecha: 2026-12-02

## Contexto

Los servidores de desarrollo tienen "pre" en el nombre (`platica-web-pre.rediris.es`, `platica-repo-pre.rediris.es`,
`platica-auth-pre.rediris.es`), aunque no son la preproducción. Hasta ahora la documentación los llamaba "PRE", y eso
se confunde con el entorno de preproducción real (`stage.platica.gob.es`).

## Decisión

Hay cuatro entornos y se nombran siempre así:

| Entorno | Qué es | Web de PLATICA | Dataverse | Keycloak |
|---|---|---|---|---|
| **Local** | Máquina de cada desarrollador, con los servicios de DEV a través de la VPN (BD, Solr por túnel SSH, Keycloak) | — | `http://localhost:8080` | el de DEV |
| **DEV** (Desarrollo) | Servidores compartidos de desarrollo | `https://platica-web-pre.rediris.es` | `https://platica-repo-pre.rediris.es` | `https://platica-auth-pre.rediris.es/realms/platica` |
| **PRE** (Stage) | Preproducción | `https://stage.platica.gob.es` | — | — |
| **PRO** | Producción | `https://platica.gob.es` | — | — |

- "PRE" y "Stage" significan lo mismo: `stage.platica.gob.es`. Nunca se usan para los servidores `*-pre.rediris.es`,
  aunque su nombre lo sugiera.
- En la documentación y en las tablas de configuración, las columnas van en este orden: Local, DEV, PRE, PRO.
- Las direcciones que faltan se completan aquí cuando se conozcan.

## Consecuencias

- La documentación de `doc/platica/` se ha revisado para llamar DEV a lo que antes llamaba "PRE" o "pre". Los diarios
  de desarrollo anteriores al 2026-12-02 conservan el nombre antiguo.
- Los datos consultados durante el desarrollo (BD, logs, Keycloak) son de DEV salvo que se diga otra cosa.
- Cada opción con un valor que depende del entorno se documenta con los cuatro valores en `doc/platica/configuracion.md`.
