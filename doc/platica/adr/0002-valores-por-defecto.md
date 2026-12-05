# 0002. Valores por defecto de las opciones de PLATICA

- Estado: Aceptada
- Fecha: 2026-12-02

## Contexto

Las opciones que añade PLATICA (`dataverse.ui.platica.*`, `dataverse.platica.*`) estaban, en su mayoría, desactivadas
por defecto: sin configurarlas, Dataverse se comportaba como el original. Eso obligaba a ponerlas en todos los
entornos, y un olvido dejaba un entorno de PLATICA con el comportamiento de Dataverse sin que nadie lo notara.

## Decisión

- **Por defecto, el comportamiento de PLATICA.** Las opciones de PLATICA tienen como valor por defecto el que
  necesita PLATICA. Se declaran en `src/main/resources/META-INF/microprofile-config.properties`, con un comentario.
- **Las direcciones por defecto son las de DEV** (ver [0001](0001-entornos.md)). Local y DEV no necesitan
  configurarlas; PRE y PRO tienen que poner las suyas.
- **Una opción vacía vuelve al comportamiento estándar de Dataverse.** En las opciones de sí/no, el valor `false`.
  En las opciones de texto, el valor vacío (`DATAVERSE_UI_PLATICA_…=""`), que anula el valor por defecto.

Se aplica a las cinco opciones de roles (`hide-builtin-roles`, `hide-global-groups`, `lock-default-contributor-role`,
`manage-users-url` y `creator-role-alias`), además de `dataverse.platica.publisher-country`, que ya seguía esta regla.

## Consecuencias

- Una instalación de Dataverse construida desde esta rama se comporta como PLATICA aunque no se configure nada.
- PRE y PRO deben revisar las opciones con direcciones (`manage-users-url`, `profile-url`, etc.): si se olvidan,
  enlazarán con DEV. La lista está en `doc/platica/configuracion.md`.
- Los tests de Dataverse que esperan el comportamiento original siguen pasando: el rol por defecto (`Admin_PLATICA`)
  no existe en sus datos de prueba y el código vuelve a `admin`.
- La cabecera común (`navbar-script-url`, `keycloak-client-id`) no cambia todavía: sin configurar sigue mostrando la
  cabecera original. Aplicarle esta regla queda pendiente de decidir.
