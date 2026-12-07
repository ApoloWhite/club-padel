# 11. Hacerlo vos solo

Este capítulo es la receta. Si mañana tuvieras que construir este sistema, u otro parecido como un gimnasio o un consultorio, desde una carpeta vacía, este es el orden. Cada paso deja algo que funciona y se puede probar antes de seguir.

## 11.1 El orden de construcción

### Paso 0 · Entender el negocio (sin código)
1. Escribí las reglas en castellano, como hicimos en `docs/modelo-er.md` ("sin plan vigente no puede reservar").
2. Dibujá el modelo entidad-relación: entidades, atributos, claves y cardinalidades.
3. Agrupá las entidades por tema: esos grupos son tus **módulos**.
4. Decidí quién usa a quién y verificá que no haya ciclos. Si aparece uno, uno de los dos se comunica con eventos.

> Lo más difícil del proyecto no fue el código: fue decidir que pases y cobros iban separados, que la reserva descuenta al reservar, etc. Cuanto más claro esté el papel, más fácil el código.

### Paso 1 · Esqueleto que arranca
1. Generá el proyecto en start.spring.io (capítulo 1.2).
2. Escribí `compose.yaml`, `.env.example`, `.env` y `.gitignore`.
3. Escribí `application.properties`.
4. Creá `V1__esquema_inicial.sql` con **una sola tabla**: `usuario`.
5. `docker compose up -d` y `./mvnw spring-boot:run`. Tiene que arrancar. Spring Security muestra un login genérico.

### Paso 2 · Usuarios y seguridad
1. `compartido/ReglaNegocioException`, `ConfiguracionReloj`.
2. `usuarios`: `Rol`, la entidad `Usuario`, `UsuarioRepository`, `UsuarioService`.
3. `ConfiguracionSeguridad`, `UsuarioDetailsService`, `AdministradorInicial`.
4. `LoginController`, `UsuarioActualAdvice`, `fragmentos.html`, `login.html`, `app.css`.
5. **Probar:** entrar con el admin del `.env`.
6. Agregá `ModularidadTest` desde ahora: te cuida durante todo el resto.

### Paso 3 · Un módulo CRUD completo (socios)
Seguí este orden. Es el mismo para **cualquier** entidad nueva:
1. Migración SQL nueva, con la tabla.
2. Entidad en `internal/`.
3. Repositorio en `internal/`.
4. Records de entrada y salida en la raíz.
5. Servicio en la raíz, con las reglas y `ReglaNegocioException`.
6. Form con validaciones en `web/`.
7. Controlador en `web/`: lista, nuevo GET/POST, editar GET/POST.
8. Plantillas `lista.html` y `form.html`.
9. Enlace en el menú.
10. **Probar** en el navegador: alta, error de validación, DNI repetido, edición.

Repetilo para **profesores**. La segunda vez vas a tardar la mitad.

### Paso 4 · La lógica de negocio con pruebas primero (planes y cobros)
1. Entidades `Plan` y `PlanActual` con sus métodos de negocio (`usarPase`, `esVigenteEn`).
2. **Antes** de seguir, escribí `PlanActualTest`. Es rápido y te asegura que la base del negocio está bien.
3. `PasesService` (sin bloqueos todavía) y `PlanService`.
4. `Cobro` y `Pago`, más `CobroTest` (división de cuotas).
5. `CobroService.registrarCompra` (una transacción, dos módulos).
6. Pantallas de planes y cobros.

### Paso 5 · Agenda y reservas
1. `Agenda` con `tieneClaseEl` y `seSuperponeCon`.
2. `AgendaService.clasesEntre`, que es la fábrica de clases.
3. `Reserva` con su máquina de estados.
4. `ReservaService.reservar` y `cancelar`.
5. **Ahora sí**, `FlujoCompletoTest` con Testcontainers y `RelojDePrueba`.
6. Ingreso en la cancha, ausentes con `@Scheduled`, eventos (`PlanActualAnulado`, `AgendaFinalizada`).
7. Pantallas del socio, de clases y de la cancha.

### Paso 5½ · Pantallas lindas y fáciles de buscar
Primero que **funcione**; después, que se vea bien. En este orden:
1. Variables de color en `app.css` y el encabezado con menú (`fragmentos.html`, `RutaActualAdvice`, `iconos.svg`).
2. Filtros en el servidor para las listas largas (socios, cobros): un `<form method="get">` y `@RequestParam` opcionales.
3. `filtros.js` para lo que ya está en pantalla (clases del socio, alumnos, agenda), con atributos `data-*`.
4. El módulo `panel`, con `/admin` y los números del día. Corré `ModularidadTest`: tiene que seguir en verde.
5. **Probar** con el celular, o con la vista móvil del navegador (`Ctrl + Shift + M` en Firefox).

### Paso 6 · Robustez
1. Bloqueos de concurrencia: `@Lock`, `pg_advisory_xact_lock`.
2. `ManejadorDeErrores` y `error.html`.
3. Revisión de seguridad: controles de pertenencia, todos los POST con `th:action`, sin secretos en el código.
4. `DatosDemo` y `README.md`.

## 11.2 Lista de control antes de dar algo por terminado

- [ ] `./mvnw verify` en verde, incluida `ModularidadTest`.
- [ ] Ningún módulo importa nada de `otro.internal`.
- [ ] Las entidades no tienen setters "libres" para datos con reglas.
- [ ] Todo cambio de datos va por POST, con `th:action` (CSRF).
- [ ] Todo controlador toma el usuario de `Principal`, nunca de un campo del formulario.
- [ ] Toda acción sobre algo "de alguien" verifica que sea suyo.
- [ ] La plata está en `BigDecimal` y `numeric(12,2)`.
- [ ] Las fechas se piden con `LocalDate.now(reloj)`, nunca con `LocalDate.now()` a secas.
- [ ] Los cambios de base van en una migración nueva, sin tocar las viejas.
- [ ] Los secretos están en `.env`, y `.env` está en `.gitignore`.
- [ ] Probaste en el celular (o con el navegador angosto).

## 11.3 Ejercicios para practicar

Están ordenados de menor a mayor dificultad. Cada uno toca las mismas piezas que ya viste.

1. **Teléfono de emergencia del socio.**
   - Migración `V3__...` con `ALTER TABLE`.
   - Campo en `Socio`, `DatosSocio`, `SocioDatos` y `SocioForm`.
   - Campo en `form.html`.
   - *Practicás:* el recorrido completo de un dato.
2. **Mostrar el total cobrado del mes** en la pantalla de cobros.
   - Una consulta `@Query` con `sum(...)` en `PagoRepository`, que sume los pagos con `fechaPago` del mes.
   - Un método en `CobroService`.
   - Mostrarlo en `lista.html` con `@formato.plata`.
3. **El profesor marca presente a mano** desde `/clases`, por si a un socio le falló el DNI.
   - Botón POST en `clases.html`.
   - Método en `ClasesController`.
   - Método `ReservaService.marcarPresentePorProfesor(idReserva, idProfesor)`, que verifique que la clase sea **de ese profesor**.
   - Agregalo a `FlujoCompletoTest`.
4. **Regalar un plan** sin cobro. El modelo ya lo permite: un `PlanActual` sin `Cobro`.
   - Botón en `pases-socio.html` que llame a `pasesService.crearPlanActual(...)`.
   - Pensá: ¿hace falta registrar quién lo regaló? ¿Dónde?
5. **Clases por nivel** (las categorías se quitaron en V4; si algún día el club las quiere de nuevo).
   - Una migración nueva que cree la tabla `nivel` y agregue `id_nivel` opcional a `socio` y a `agenda`.
   - Al reservar, controlar que el nivel del socio esté cerca del de la clase.
   - Pensá: ¿qué módulo tiene que preguntarle a cuál? ¿Aparece un ciclo?

## 11.4 Dónde seguir aprendiendo

- Documentación oficial de Spring Boot: <https://docs.spring.io/spring-boot/>. Mirá los apartados "Data", "Web" y "Security".
- Spring Modulith: <https://docs.spring.io/spring-modulith/reference/>.
- Thymeleaf + Spring: <https://www.thymeleaf.org/doc/tutorials/3.1/thymeleafspring.html>.
- Guías cortas y prácticas: <https://spring.io/guides>. Probá "Accessing data with JPA", "Securing a Web Application" y "Validating Form Input".
- SQL de PostgreSQL: <https://www.postgresql.org/docs/current/tutorial.html>.

Un consejo para aprender de verdad: **escribí el código vos**, aunque sea copiándolo mirando este proyecto, en una carpeta nueva y en el orden de 11.1. Leer código se siente como entender; escribirlo te muestra lo que te faltaba.
