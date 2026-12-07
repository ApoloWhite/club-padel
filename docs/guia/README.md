# Guía: cómo está hecho el sistema del club y cómo hacerlo vos solo

Esta guía explica el proyecto completo, archivo por archivo. La idea es que al terminarla puedas:

1. entender qué hace cada línea y **por qué** está ahí;
2. cambiar o agregar cosas sin romper lo demás;
3. volver a construir un sistema parecido desde cero, sin ayuda.

## Cómo leerla

Seguí los capítulos en orden. Cada uno se apoya en el anterior.

Con el código abierto al lado:
- Cuando la guía dice `socios/SocioService.java:35`, buscá esa línea en el archivo.
- Las rutas Java son relativas a `src/main/java/com/clubpadel/padel/`.
- Las demás rutas son relativas a la carpeta del proyecto.

Hay patrones que se repiten en muchos archivos, como getters, constructores vacíos o controladores con el mismo esqueleto. Esos se explican en detalle **la primera vez** que aparecen. Después la guía solo dice "igual que en…" y se concentra en lo nuevo. Así no leés diez veces lo mismo y no se pierde nada.

## Capítulos

| # | Capítulo | Qué aprendés |
|---|---|---|
| 1 | [Preparar la computadora](01-preparar-el-entorno.md) | Java, Docker, Maven y cómo arrancar el proyecto |
| 2 | [La arquitectura: monolito modular](02-arquitectura.md) | Qué es un módulo, cómo se hablan entre ellos y por qué |
| 3 | [Configuración del proyecto](03-configuracion.md) | `pom.xml`, `compose.yaml`, `.env`, `application.properties` |
| 4 | [La base de datos](04-base-de-datos.md) | Flyway, cada tabla en SQL y cómo JPA la conecta con Java |
| 5 | [Compartido, usuarios y seguridad](05-usuarios-y-seguridad.md) | Login, roles, contraseñas cifradas, CSRF |
| 6 | [Socios y profesores](06-socios-y-profesores.md) | Entidades, repositorios, servicios, formularios y controladores |
| 7 | [Planes, pases y cobros](07-planes-y-cobros.md) | La lógica de los pases, las cuotas, bloqueos y eventos |
| 8 | [Agenda y reservas](08-agenda-y-reservas.md) | Clases semanales, reservar, cancelar, la cancha y los ausentes |
| 9 | [Las pantallas](09-pantallas.md) | Thymeleaf línea por línea, el CSS, el filtro instantáneo y el panel del admin |
| 10 | [Las pruebas](10-pruebas.md) | Pruebas unitarias, de arquitectura y contra PostgreSQL real |
| 11 | [Hacerlo vos solo](11-hacerlo-solo.md) | El orden exacto para construirlo desde cero y ejercicios |

## Vocabulario mínimo

Si alguna palabra te frena, volvé acá.

| Palabra | Qué es |
|---|---|
| **Clase** (Java) | Un molde para crear objetos. Ojo: en esta guía "clase" también significa una clase de pádel; por el contexto se entiende cuál |
| **Anotación** | Lo que empieza con `@` (`@Service`, `@Entity`). Es una etiqueta que le da instrucciones a Spring o a otra herramienta |
| **Spring** | El framework: crea los objetos por vos, los conecta entre sí y les da superpoderes (transacciones, seguridad, web) |
| **Bean** | Un objeto que creó y administra Spring |
| **Inyección de dependencias** | En lugar de hacer `new UsuarioService()`, la clase lo pide en el constructor y Spring se lo pasa |
| **Entidad** | Una clase Java que representa una fila de una tabla (`@Entity`) |
| **Repositorio** | Una interfaz que lee y guarda entidades en la base, sin escribir SQL a mano |
| **Servicio** | Una clase con las reglas del negocio ("no puede reservar sin plan") |
| **Controlador** | Una clase que recibe lo que pide el navegador y decide qué pantalla mostrar |
| **Record** | Una clase corta e inmutable para transportar datos: `record SocioDatos(Long idSocio, String nombre)` |
| **Transacción** | Un grupo de cambios en la base que se guardan todos juntos o ninguno |
| **DTO** | "Objeto de transferencia de datos". Acá son los records que cruzan de un módulo a otro |
| **Migración** | Un archivo SQL numerado que cambia la estructura de la base. Flyway lo aplica una sola vez |
