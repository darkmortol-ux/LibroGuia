# LibroGuia

Plugin para Paper 1.21.11 (Java 21). Da un libro guía in-game con la explicación de los plugins del servidor.

## Comandos
- `/guia` abre el libro (alias: `/libro`, `/guide`)
- `/guia libro` te da una copia física del libro
- `/guia reload` recarga el config (permiso `libroguia.admin`)

## Agregar un plugin nuevo al libro
Copia un bloque de `secciones` en `plugins/LibroGuia/config.yml`, cámbiale el id, el `titulo` y las `paginas`, y usa `/guia reload`.

## Compilar
Cada subida a GitHub compila sola en la pestaña Actions (artefacto `LibroGuia-jar`).
Local: `mvn clean package` -> `target/LibroGuia.jar`.
