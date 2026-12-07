# 8. Agenda y reservas

## 8.1 Módulo `agenda`: horarios que se repiten

Una **Agenda** es un horario semanal: "lunes de 18:00 a 19:30 con Lucía, cupo 4, desde el 7/12". Cada lunes en que se repite es una **clase**. Las clases **no se guardan** en ninguna tabla: se calculan.

¿Por qué? Una agenda sin fecha de fin tiene infinitas clases. Guardar cada una obligaría a crear filas por adelantado y a borrarlas si cambia el horario. Calcularlas es más simple y no se desincroniza nunca.

### `internal/Agenda.java`
```java
public boolean tieneClaseEl(LocalDate fecha) {
    return fecha.getDayOfWeek() == diaSemana                       // mismo día de la semana
            && !fecha.isBefore(fechaDesde)                         // desde que empieza
            && (fechaHasta == null || !fecha.isAfter(fechaHasta)); // hasta que termina (si termina)
}
```
Es la regla 3 del modelo ("la fechaClase tiene que ser el mismo día de la semana que la agenda y estar entre fechaDesde y fechaHasta") en una sola función.

```java
public boolean seSuperponeCon(Agenda otra) {
    boolean horasCruzadas = horaInicio.isBefore(otra.horaFin) && otra.horaInicio.isBefore(horaFin);
    boolean fechasCruzadas = (otra.fechaHasta == null || !fechaDesde.isAfter(otra.fechaHasta))
            && (fechaHasta == null || !otra.fechaDesde.isAfter(fechaHasta));
    return diaSemana == otra.diaSemana && horasCruzadas && fechasCruzadas;
}
```
Usa la misma fórmula de superposición del capítulo 6, dos veces:
- para las **horas**;
- para los **períodos de fechas**. Un `null` significa "sin fin", así que se cruza con todo lo posterior.

Ejemplo: una agenda de lunes de diciembre y otra de lunes de marzo a la misma hora **no** se pisan.

### `AgendaService.java`
```java
public Long crear(DatosAgenda d) {
    validar(d);                                        // datos completos, fin > inicio, cupo > 0
    Agenda nueva = new Agenda(d.idProfesor(), ...);    // idProfesor puede venir null
    if (nueva.tieneProfesor()) {
        controlarProfesor(d.idProfesor(), nueva);      // solo si eligió profesor
    }
    return agendas.save(nueva).getIdAgenda();
}

/** Le asigna un profesor a una clase que todavía no tiene. Mismas reglas que al crear. */
public void asignarProfesor(Long idAgenda, Long idProfesor) {
    Agenda agenda = buscar(idAgenda);
    if (agenda.tieneProfesor()) { throw new ReglaNegocioException("Esa clase ya tiene profesor."); }
    controlarProfesor(idProfesor, agenda);
    agenda.asignarProfesor(idProfesor);                // JPA guarda el cambio al terminar la transacción
}

private void controlarProfesor(Long idProfesor, Agenda agenda) {
    var profesor = profesorService.porId(idProfesor).orElseThrow(...);
    if (!profesor.activo()) { throw ... }
    if (!profesorService.trabajaEn(idProfesor, agenda.getDiaSemana(), agenda.getHoraInicio(), agenda.getHoraFin())) {
        throw new ReglaNegocioException("Ese horario no está dentro de la disponibilidad de " + ...);
    }
    boolean seSuperpone = agendas.findByIdProfesor(idProfesor).stream().anyMatch(agenda::seSuperponeCon);
    if (seSuperpone) { throw new ReglaNegocioException(... + " ya tiene una clase que se superpone."); }
}
```
Para el formulario hay además `crearVarios(List<DatosAgenda>)`: crea el mismo horario en varios días. Como toda la clase es `@Transactional`, si un día falla se deshacen también los que ya se habían guardado (**todo o nada**). El mensaje dice qué día falló, por ejemplo "Domingo: Ese horario no está dentro de la disponibilidad de Lucía Gómez.".

```java
for (DatosAgenda d : horarios) {
    try {
        ids.add(crear(d));
    } catch (ReglaNegocioException e) {           // se vuelve a lanzar con el día adelante:
        throw new ReglaNegocioException(nombreDia(d.diaSemana()) + ": " + e.getMessage());
    }                                             // al salir con excepción, Spring hace rollback
}
```

**El formulario (`AgendaForm`) ya no pide dos horas escritas.** Recibe `dias` (una lista), `hora`, `minutos` y `duracion` (en minutos), y calcula el fin:
```java
public LocalTime horaInicio() { return LocalTime.of(hora, minutos); }
public LocalTime horaFin()    { return horaInicio().plusMinutes(duracion); }
public boolean terminaAntesDeMedianoche() { return hora * 60 + minutos + duracion < 24 * 60; }
```
Hace falta `terminaAntesDeMedianoche`, porque `LocalTime` "da la vuelta": 23:00 + 90 minutos da 00:30, que sería *anterior* al inicio.

En la pantalla, la semana de cada profesor se dibuja con el fragmento `semana` (capítulo 9) y `static/js/agenda-form.js` marca la clase nueva y avisa si no entra. Es solo una ayuda: el servidor vuelve a controlar todo.

Esta es la regla 1 del modelo: **el profesor es opcional**, pero si hay uno, el horario tiene que caer dentro de su disponibilidad y no pisarse con otra agenda suya. `anyMatch` responde "¿alguno cumple?".

- Las reglas del profesor están en **un solo método**, `controlarProfesor`, que usan tanto `crear` como `asignarProfesor`. Así no pueden quedar distintas.
- Cuando no hay profesor, las pantallas muestran `AgendaService.SIN_PROFESOR` ("Profesor a confirmar"). `nombresDeProfesores` saltea los `null`, porque buscar un id `null` en la base da error.
- Los records `AgendaDatos` y `ClaseDatos` tienen `tieneProfesor()`, para que las plantillas pregunten eso en lugar de comparar con `null`.
- En `ReservaService`, el filtro por profesor se escribe `idProfesor.equals(c.idProfesor())` y no al revés: si la clase no tiene profesor, `c.idProfesor()` es `null` y `null.equals(...)` haría fallar el programa (`NullPointerException`).
- En la lista de la agenda, las clases sin profesor muestran "Sin profesor" y un desplegable con **Asignar** (`POST /admin/agenda/{id}/profesor`).

```java
public List<ClaseDatos> clasesEntre(LocalDate desde, LocalDate hasta) {
    List<Agenda> activas = agendas.activasEntre(desde, hasta);        // solo las que tocan el período
    Map<Long, String> profesores = nombresDeProfesores(activas);      // nombres: 1 consulta
    List<ClaseDatos> clases = new ArrayList<>();
    for (LocalDate fecha = desde; !fecha.isAfter(hasta); fecha = fecha.plusDays(1)) {  // día por día
        for (Agenda a : activas) {
            if (a.tieneClaseEl(fecha)) {
                clases.add(aClase(a, fecha, profesores.get(a.getIdProfesor())));
            }
        }
    }
    clases.sort(Comparator.comparing(ClaseDatos::inicio));            // por fecha y hora
    return clases;
}
```
Esta es la "fábrica de clases": recorre cada día del período y pregunta a cada agenda si tiene clase ese día. `Comparator.comparing(ClaseDatos::inicio)` ordena usando el método `inicio()` del record, que junta fecha y hora:

```java
public record ClaseDatos(Long idAgenda, LocalDate fecha, LocalTime horaInicio, ...) {
    public LocalDateTime inicio() { return LocalDateTime.of(fecha, horaInicio); }
}
```

```java
public void finalizar(Long idAgenda, LocalDate ultimaFecha) {
    ...
    agenda.finalizar(ultimaFecha);                                     // pone fechaHasta
    eventos.publishEvent(new AgendaFinalizada(idAgenda, ultimaFecha)); // reservas devuelve los pases
}
```
Las agendas no se borran, porque tienen reservas en su historial. Se **finalizan**.

### Editar un horario sin romper las reservas

`AgendaService.editar(idAgenda, datos)` cambia una agenda que ya existe. El problema: la agenda **no puede preguntarle al módulo reservas** cuántos socios hay anotados, porque `reservas` ya usa `agenda` y se formaría un ciclo (Spring Modulith lo detecta y `ModularidadTest` falla).

La solución es la **inversión de dependencias**: la agenda declara **qué necesita** con una interfaz en su API…
```java
// agenda/ReservasDeLaAgenda.java
public interface ReservasDeLaAgenda {
    Map<LocalDate, Long> anotadosPorFecha(Long idAgenda, LocalDate desde);
}
```
…y el módulo reservas la **implementa** (`reservas/internal/AnotadosDeLaAgenda.java`). Spring encuentra esa clase y se la pasa a `AgendaService` en el constructor. La dependencia sigue yendo de reservas hacia agenda: no hay ciclo.

Con eso, `editar` aplica tres reglas solo si hay anotados de hoy en adelante:
```java
if (d.diaSemana() != agenda.getDiaSemana())  → "no se puede cambiar el día"
if (d.cupo() < maximo)                       → "el cupo no puede ser menor que …"
if (alguna fecha con anotados queda fuera)   → "usá Finalizar"
```
Después cambia la entidad y, si hay profesor, controla su disponibilidad y que no se superponga. Al controlar la superposición **se excluye la propia agenda**, porque si no, chocaría consigo misma:
```java
.filter(otra -> !Objects.equals(otra.getIdAgenda(), agenda.getIdAgenda()))
```
Si el control del profesor falla **después** de haber cambiado la entidad, no queda nada a medias: la excepción deshace la transacción entera. La prueba `editarUnHorarioCuidaALosAnotados` lo comprueba.

**Un límite a conocer:** las clases ya pasadas no guardan su hora propia: se calculan desde la agenda. Si cambiás la hora, el historial de los socios muestra la hora nueva también en las clases viejas.

En la web, el mismo `agenda/form.html` sirve para crear y editar (como el de socios). La variable `idEditando` decide el título, la dirección del formulario y si los días son casillas (varios) o botones de opción (uno solo).

`porIds(...)` devuelve agendas aunque estén finalizadas. El historial de un socio necesita la hora de clases viejas.

`AgendaForm` usa `@DateTimeFormat(iso = DateTimeFormat.ISO.DATE)`, porque `<input type="date">` envía `2026-12-07`. La hora no se escribe: llegan tres números (`hora`, `minutos` y `duracion`) y `horaInicio()` / `horaFin()` arman las `LocalTime`. `AgendaForm.desde(agenda)` hace el camino inverso para cargar el formulario al editar.

## 8.2 Módulo `reservas`: donde todo se junta

### `EstadoReserva` y la entidad `Reserva`
```
                ┌──────────── cancelar() ───────────▶ CANCELADA
RESERVADA ──────┼──── marcarPresente() (DNI) ───────▶ PRESENTE
                └──── marcarAusente() (automático) ─▶ AUSENTE
```
Es una **máquina de estados**: una reserva solo sale de `RESERVADA`, y nunca vuelve.

```java
public void cancelar() {
    exigirReservada("cancelar");
    estado = EstadoReserva.CANCELADA;
}

private void exigirReservada(String accion) {
    if (!estaReservada()) {
        throw new ReglaNegocioException("No se puede " + accion + " una reserva en estado "
                + estado.getEtiqueta().toLowerCase() + ".");   // "...en estado presente."
    }
}
```
Así es imposible cancelar una reserva ya `PRESENTE`, o marcar ausente a alguien que llegó.

### `internal/ReservaRepository.java`
```java
long countByIdAgendaAndFechaClaseAndEstadoNot(Long idAgenda, LocalDate fechaClase, EstadoReserva estado);
```
"¿Cuántas reservas de esta clase **no** están en tal estado?". Se llama con `CANCELADA`, y responde **cuántos lugares están ocupados**. Las canceladas liberan el lugar; las `AUSENTE` no lo liberan, porque la clase ya empezó.

```java
@Query(value = "select 1 from pg_advisory_xact_lock(cast(:idAgenda as integer), cast(:dia as integer))",
        nativeQuery = true)
Integer bloquearClase(@Param("idAgenda") Long idAgenda, @Param("dia") long dia);
```
Es el candado **por clase**: `(agenda, día)`. Como `dia` hay que pasar un número, y se usa `fecha.toEpochDay()`, que es la cantidad de días desde el 1/1/1970. Dos reservas para **clases distintas** no se esperan entre sí; dos para **la misma clase** sí.

### `ReservaService.reservar`: el método más importante
```java
public Long reservar(Long idSocio, Long idAgenda, LocalDate fecha) {
    ClaseDatos clase = agendaService.clase(idAgenda, fecha)
            .orElseThrow(() -> new ReglaNegocioException("Esa clase no existe."));
```
**1. ¿Existe la clase?** Si alguien manda a mano un lunes para una agenda de martes, no existe. **Nunca hay que confiar en lo que manda el navegador.**

```java
    LocalDateTime ahora = LocalDateTime.now(reloj);
    if (!clase.inicio().isAfter(ahora)) {
        throw new ReglaNegocioException("Esa clase ya empezó.");
    }
```
**2. ¿Todavía no empezó?**

```java
    if (cobroService.tieneCuotaVencida(idSocio)) {
        throw new ReglaNegocioException("Tenés una cuota vencida sin pagar. ...");
    }
```
**3. ¿Debe cuotas?** Es una regla del club que decidiste vos.

```java
    reservas.bloquearClase(idAgenda, fecha.toEpochDay());
```
**4. Candado de la clase.** Desde acá hasta el fin de la transacción, nadie más reserva **esta** clase. Fijate el orden: primero los controles baratos que no dependen de otros, después el candado. Así se tiene el candado el menor tiempo posible.

```java
    if (reservas.existsByIdSocioAndIdAgendaAndFechaClaseAndEstadoNot(idSocio, idAgenda, fecha,
            EstadoReserva.CANCELADA)) {
        throw new ReglaNegocioException("Ya estás anotado en esa clase.");
    }
    long ocupados = reservas.countByIdAgendaAndFechaClaseAndEstadoNot(idAgenda, fecha, EstadoReserva.CANCELADA);
    if (ocupados >= clase.cupo()) {
        throw new ReglaNegocioException("La clase está completa.");
    }
```
**5 y 6. ¿Ya anotado? ¿Hay cupo?** Estos controles van **después** del candado. Si fueran antes, dos socios podrían ver "queda 1 lugar" a la vez.

```java
    Long idPlanActual = pasesService.descontarPase(idSocio, fecha);
    return reservas.save(new Reserva(idSocio, idAgenda, fecha, idPlanActual, ahora)).getIdReserva();
}
```
**7. Descontar el pase** (con su propio bloqueo `FOR UPDATE`) y **8. guardar**. Si `descontarPase` lanza "No tenés plan vigente", **nada** se guarda: no hay reserva sin pase ni pase sin reserva.

### `ReservaService.cancelar`
```java
public boolean cancelar(Long idSocio, Long idReserva) {
    Reserva reserva = reservas.findById(idReserva).orElseThrow(...);
    if (!reserva.getIdSocio().equals(idSocio)) {
        throw new ReglaNegocioException("Esa reserva no es tuya.");
    }
```
**Control de pertenencia.** El formulario manda `idReserva=12`. Sin esta línea, un socio podría cambiar el número y cancelarle la clase a otro. A este error se lo llama **IDOR** (*Insecure Direct Object Reference*), y es de los más comunes en sistemas web.

Hay un detalle: los `Long` se comparan con `.equals()`, **no** con `==`. Con `==`, dos `Long` iguales mayores que 127 pueden dar `false`, porque `==` compara si son el mismo objeto y no si tienen el mismo valor.

```java
    LocalDateTime inicio = inicioDe(reserva);
    LocalDateTime ahora = LocalDateTime.now(reloj);
    if (!inicio.isAfter(ahora)) { throw new ReglaNegocioException("No se puede cancelar una clase que ya empezó."); }
    reserva.cancelar();
    boolean devuelve = devuelvePase(reserva, inicio, ahora);
    if (devuelve) { pasesService.devolverPase(reserva.getIdPlanActual()); }
    return devuelve;
}

private boolean devuelvePase(Reserva reserva, LocalDateTime inicio, LocalDateTime ahora) {
    int horas = pasesService.horasLimiteCancelacion(reserva.getIdPlanActual());
    return !ahora.isAfter(inicio.minusHours(horas));    // ahora <= inicio − horas
}
```
Esta es la regla 5 del modelo. Con clase a las 18:00 y límite de 1 hora:

| Cancela a las | ¿Devuelve el pase? |
|---|---|
| 16:30 | Sí |
| 17:00 en punto | Sí ("al menos" 1 hora) |
| 17:30 | No, pero el lugar se libera igual |
| 18:00 | No se puede: la clase ya empezó |

El límite se lee del plan **con el que reservó** (`idPlanActual`), no del plan actual del catálogo.

### `ReservaService.registrarIngreso`: la cancha
```java
public ResultadoIngreso registrarIngreso(String dni) {
    if (dni == null || dni.isBlank()) { return ResultadoIngreso.error("Escribí tu DNI", ...); }
    List<SocioDatos> encontrados = socioService.porDni(dni);
    if (encontrados.isEmpty()) { return ResultadoIngreso.error("DNI no encontrado", ...); }
    if (encontrados.size() > 1) { return ResultadoIngreso.error("Hay más de un socio con ese número", ...); }
    SocioDatos socio = encontrados.getFirst();
```
Este método **devuelve** un resultado en vez de lanzar excepciones. Equivocarse de DNI es algo normal en la cancha, no un error.

```java
    List<Reserva> deHoy = reservas.findByIdSocioAndFechaClaseAndEstado(socio.idSocio(), hoy, EstadoReserva.RESERVADA);
    Map<Long, AgendaDatos> agendas = agendaService.porIds(deHoy.stream().map(Reserva::getIdAgenda).toList());
    Optional<Reserva> proxima = deHoy.stream()
            .filter(r -> LocalDateTime.of(hoy, agendas.get(r.getIdAgenda()).horaInicio()).isAfter(ahora))  // no empezó
            .min(Comparator.comparing(r -> agendas.get(r.getIdAgenda()).horaInicio()));                  // la más próxima
```
Busca **la próxima clase de hoy que todavía no empezó**. Si un socio tiene clase a las 9 y a las 18 y llega a las 8:50, se marca la de las 9.

```java
    reserva.marcarPresente();
    ...
    String pases = pasesService.planVigente(socio.idSocio(), hoy)
            .map(p -> " Te quedan " + p.pasesRestantes() + " pases.").orElse(" No te quedan pases.");
    return new ResultadoIngreso(true, "¡Hola, " + socio.nombre() + "!", "Clase de " + ... + pases);
}
```
`Optional.map(...).orElse(...)` se lee: "si hay plan, armá este texto; si no, este otro".

### `ReservaService.marcarAusentes` y `TareaAusentes`
```java
public int marcarAusentes() {
    LocalDateTime ahora = LocalDateTime.now(reloj);
    List<Reserva> pendientes = reservas.findByEstadoAndFechaClaseLessThanEqual(EstadoReserva.RESERVADA, ahora.toLocalDate());
    ...
    for (Reserva r : pendientes) {
        LocalDateTime inicio = LocalDateTime.of(r.getFechaClase(), agendas.get(r.getIdAgenda()).horaInicio());
        if (!inicio.isAfter(ahora)) {            // la clase ya empezó
            r.marcarAusente();
            marcadas++;
        }
    }
```
Esta es la regla 7: al empezar la clase, quien sigue en `RESERVADA` (no ingresó el DNI) queda `AUSENTE`. El pase ya estaba descontado.

```java
@Component
@ConditionalOnProperty(name = "app.tareas-automaticas", havingValue = "true", matchIfMissing = true)
class TareaAusentes {
    @Scheduled(fixedDelay = 60_000, initialDelay = 30_000)
    void marcarAusentes() { reservaService.marcarAusentes(); }
}
```
- `@Scheduled(fixedDelay = 60_000)` la ejecuta cada 60 000 ms (1 minuto) **después de que terminó la anterior**. `initialDelay` espera 30 s después de arrancar. El `_` en los números es solo para leerlos mejor.
- Funciona gracias a `@EnableScheduling` en `PadelApplication`.
- `@ConditionalOnProperty` hace que el bean **exista solo si** `app.tareas-automaticas` vale `true` (o no está definida, por `matchIfMissing`). Las pruebas la apagan.
- La tarea está en `internal` y solo llama al servicio: la regla vive en `ReservaService`, donde se puede probar.

### Los escuchadores de eventos
```java
@EventListener
void alAnularPlanActual(PlanActualAnulado evento) {
    List<Reserva> pendientes = reservas.findByIdPlanActualAndEstado(evento.idPlanActual(), EstadoReserva.RESERVADA);
    pendientes.forEach(Reserva::cancelar);          // sin devolver pases: el plan entero se anuló
}

@EventListener
void alFinalizarAgenda(AgendaFinalizada evento) {
    List<Reserva> afectadas = reservas.findByIdAgendaAndFechaClaseAfterAndEstado(evento.idAgenda(), evento.ultimaFecha(), EstadoReserva.RESERVADA);
    for (Reserva r : afectadas) {
        r.cancelar();
        pasesService.devolverPase(r.getIdPlanActual());   // acá sí: el club suspendió la clase
    }
}
```
Los métodos no son `public`, porque solo los llama Spring.

### Los métodos de consulta
- `clasesDisponibles(idSocio, dias)` arma las clases de los próximos días con lugares libres y si el socio ya está anotado. Trae **todas** las reservas del período en **una** consulta y las cuenta en memoria, en lugar de hacer una consulta por clase.
- `proximas`, `historial` y `clasesConAnotados` arman records listos para la pantalla.

`aDatos` calcula para cada reserva si es `cancelable` y si `devuelvePaseSiCancela`. Así la pantalla puede mostrar "Cancelar" o "Cancelar (pierde el pase)" **antes** de que el socio toque el botón.

## 8.3 Los controladores de reservas

### `web/SocioController.java`
```java
private SocioDatos socioLogueado(Principal principal) {
    Long idUsuario = usuarioService.idPorEmail(principal.getName()).orElseThrow();
    return socioService.porUsuario(idUsuario).orElseThrow(...);
}
```
El socio **siempre** sale de la sesión. El formulario de reservar solo manda `idAgenda` y `fecha`, nunca `idSocio`.

```java
Map<LocalDate, List<ClaseParaReservar>> clasesPorDia = reservaService
        .clasesDisponibles(socio.idSocio(), DIAS_A_MOSTRAR).stream()
        .collect(Collectors.groupingBy(c -> c.clase().fecha(), TreeMap::new, Collectors.toList()));
```
`groupingBy` agrupa las clases por fecha: `{lunes → [clases], martes → [clases]}`. `TreeMap::new` usa un mapa **ordenado**, así los días salen en orden en la pantalla.

### `web/ClasesController.java`
```java
boolean esProfesor = autenticacion.getAuthorities().stream()
        .anyMatch(a -> a.getAuthority().equals("ROLE_PROFESOR"));
if (esProfesor) {
    ... idProfesor = profesorService.porUsuario(idUsuario).map(ProfesorDatos::idProfesor).orElseThrow();
}
model.addAttribute("clases", reservaService.clasesConAnotados(dia, idProfesor));   // null = todas (admin)
```
El profesor ve **solo sus** clases; el admin las ve todas.

`@RequestParam(required = false) LocalDate fecha` permite `/clases?fecha=2026-12-08`. Sin fecha, muestra hoy.

### `web/CanchaController.java`
GET muestra el teclado y POST procesa el DNI. Es la única acción que **no** redirige después del POST: el resultado se muestra en la misma respuesta y la pantalla vuelve sola al teclado a los 8 segundos (capítulo 9).

## 8.4 Módulo `demo`
`DatosDemo` es un `ApplicationRunner` con `@Order(2)`, así corre después del admin. Si `app.datos-demo=true` y no hay socios, usa **solo las APIs públicas** de los módulos, igual que la pantalla:
- crea profesores con horarios, planes y agendas;
- crea socios y cobros;
- hace una reserva.

Es una buena forma de ver los servicios en uso: leelo de arriba a abajo como si fuera una historia.
