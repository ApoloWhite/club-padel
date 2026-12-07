# 7. Planes, pases y cobros

Este es el corazón del negocio: **gestión de pases**. Cuando lo diseñamos separamos dos lógicas que suelen mezclarse:

- **Pases** (módulo `planes`): cuántas clases puede tomar el socio y hasta cuándo.
- **Plata** (módulo `cobros`): cuánto pagó, en cuántas cuotas y con qué medio.

`cobros` usa a `planes`, pero `planes` no sabe nada de cobros. Por eso existe el plan regalado: un `PlanActual` sin `Cobro`.

## 7.1 Módulo `planes`

### `internal/Plan.java`: el catálogo
```java
@Column(nullable = false, precision = 12, scale = 2)
private BigDecimal precio;            // BigDecimal para la plata (nunca double)

@Column(nullable = false)
private boolean activo = true;        // un plan recién creado se vende

public Plan(LocalDateTime fechaCreacion) { this.fechaCreacion = fechaCreacion; }

public void actualizar(String nombre, String descripcion, int cantidadPases, int diasVigencia,
                       int horasLimiteCancelacion, BigDecimal precio) { ... }
```
`horasLimiteCancelacion` lo define el admin en cada plan. Si un socio cancela con al menos esas horas de anticipación, recupera el pase.

### `internal/PlanActual.java`: los pases de un socio
```java
@ManyToOne(fetch = FetchType.LAZY, optional = false)
@JoinColumn(name = "codigo_plan")
private Plan plan;                    // mismo módulo → relación JPA

public PlanActual(Long idSocio, Plan plan, LocalDate fechaInicio) {
    this.idSocio = idSocio;
    this.plan = plan;
    this.pasesTotales = plan.getCantidadPases();                  // COPIA: no cambia si editan el plan
    this.pasesUsados = 0;
    this.fechaInicio = fechaInicio;
    this.fechaVencimiento = fechaInicio.plusDays(plan.getDiasVigencia());   // inicio + vigencia
    this.anulado = false;
}
```

```java
public boolean esVigenteEn(LocalDate fecha) {
    return !anulado
            && !fecha.isBefore(fechaInicio)        // fecha >= inicio
            && !fecha.isAfter(fechaVencimiento)    // fecha <= vencimiento
            && getPasesRestantes() > 0;
}
```
Esta es la **definición de "plan vigente"** del modelo, escrita en Java: no anulado, dentro de las fechas y con pases.

```java
public void usarPase() {
    if (anulado) { throw new ReglaNegocioException("El plan está anulado."); }
    if (getPasesRestantes() <= 0) { throw new ReglaNegocioException("No te quedan pases en tu plan."); }
    pasesUsados++;
}

public void devolverPases(int cantidad) {
    if (cantidad <= 0 || cantidad > pasesUsados) {
        throw new ReglaNegocioException("Se pueden devolver entre 1 y " + pasesUsados + " pases.");
    }
    pasesUsados -= cantidad;
}
```
**Las reglas viven en la entidad.** Ningún servicio puede dejar `pasesUsados` en -1 o en 9 de 8, porque la única forma de cambiarlo es con estos métodos. Si además fallara el programa, el `CHECK` de la base es la última barrera.

### `internal/PlanActualRepository.java`
```java
@Query("""
        select p from PlanActual p
        where p.idSocio = :idSocio and p.anulado = false
          and p.fechaInicio <= :fecha and p.fechaVencimiento >= :fecha
          and p.pasesUsados < p.pasesTotales
        order by p.fechaVencimiento asc
        """)
List<PlanActual> vigentes(@Param("idSocio") Long idSocio, @Param("fecha") LocalDate fecha);
```
Es la misma definición de "vigente", pero como consulta: la base filtra, en lugar de traer todo a Java.

```java
@Lock(LockModeType.PESSIMISTIC_WRITE)
@Query("... igual ...")
List<PlanActual> vigentesParaDescontar(...);
```
`PESSIMISTIC_WRITE` agrega `FOR UPDATE` al SQL. La fila queda bloqueada hasta que termina la transacción, y cualquier otra transacción que quiera la misma fila **espera**. Imaginá que el socio toca "Reservar" en dos clases casi al mismo tiempo, con 1 pase:

| Sin bloqueo | Con bloqueo |
|---|---|
| Las dos leen "1 pase restante", las dos descuentan, y queda -1 (o falla el CHECK con un error feo) | La segunda espera; cuando lee, ve 0 pases y recibe "No tenés un plan vigente" |

```java
@Query(value = "select 1 from pg_advisory_xact_lock(0, cast(:idSocio as integer))", nativeQuery = true)
Integer bloquearSocio(@Param("idSocio") Long idSocio);
```
Un **advisory lock** es un candado de PostgreSQL identificado por números que elegimos nosotros. Usamos el par `(0, idSocio)`:
- el `xact` del nombre indica que se suelta solo al terminar la transacción;
- `cast(... as integer)` hace falta porque la versión de dos números recibe enteros de 32 bits.

¿Por qué no alcanza con `FOR UPDATE`? Al **comprar**, el socio todavía no tiene plan vigente, así que no hay fila que bloquear. Bloqueamos "al socio" en abstracto.

### `PasesService.java`: la API de los pases
```java
public Long crearPlanActual(Long idSocio, Long codigoPlan, LocalDate fechaInicio) {
    planesActuales.bloquearSocio(idSocio);                             // 1. candado por socio
    if (!planesActuales.vigentes(idSocio, fechaInicio).isEmpty()) {    // 2. regla: un solo plan vigente
        throw new ReglaNegocioException("El socio ya tiene un plan vigente con pases. ...");
    }
    Plan plan = planes.findById(codigoPlan).orElseThrow(...);
    if (!plan.isActivo()) { throw new ReglaNegocioException("El plan " + ... + " ya no se vende."); }
    return planesActuales.save(new PlanActual(idSocio, plan, fechaInicio)).getIdPlanActual();
}
```

```java
public Long descontarPase(Long idSocio, LocalDate fechaClase) {
    PlanActual plan = planesActuales.vigentesParaDescontar(idSocio, fechaClase).stream().findFirst()
            .orElseThrow(() -> new ReglaNegocioException("No tenés un plan vigente con pases para esa fecha. ..."));
    plan.usarPase();                   // la entidad aplica la regla; no hace falta save (dirty checking)
    return plan.getIdPlanActual();     // la reserva guarda de qué plan salió el pase
}
```
Se busca el plan vigente **en la fecha de la clase**, no hoy. Así no se puede reservar una clase posterior al vencimiento del plan.

```java
public void anular(Long idPlanActual) {
    PlanActual plan = buscar(idPlanActual);
    plan.anular();
    eventos.publishEvent(new PlanActualAnulado(idPlanActual, plan.getIdSocio()));   // avisa (capítulo 2.5)
}
```
`ApplicationEventPublisher eventos` es un bean que trae Spring: se pide en el constructor como cualquier otro.

```java
public void ajustar(Long idPlanActual, int cantidad, String motivo, Long idUsuario, Long idReserva) {
    if (motivo == null || motivo.isBlank()) { throw new ReglaNegocioException("El motivo es obligatorio."); }
    ...
    plan.devolverPases(cantidad);
    ajustes.save(new AjustePases(idPlanActual, cantidad, motivo.trim(), idUsuario, LocalDateTime.now(reloj), idReserva));
}
```
Una devolución manual **siempre deja registro**: quién, cuánto, cuándo y por qué. Esto es auditoría. Si un socio reclama, se puede ver qué pasó.

### `PlanActualAnulado.java`: un evento es solo un record
```java
public record PlanActualAnulado(Long idPlanActual, Long idSocio) { }
```

### `PlanService.java`
Es el CRUD del catálogo: *Create, Read, Update, Delete* (crear, leer, actualizar, borrar). Dos detalles:
- `actualizar` **no afecta** lo ya vendido, porque `PlanActual` y `Cobro` copiaron los datos.
- No hay "borrar": un plan con ventas no se puede borrar, por las claves foráneas. Se usa `cambiarActivo(codigo, false)` y deja de venderse.

### `web/PlanForm.java` y los controladores
`PlanForm` usa `Integer` (con mayúscula) y no `int`. Si el campo llega vacío, un `int` no puede ser `null` y Spring daría un error de conversión. Con `Integer` queda `null` y `@NotNull` muestra "Indicá la cantidad de pases.".

`@DecimalMin(value = "0")` es para `BigDecimal`. `@Min` y `@Max` son para enteros.

`PasesAdminController.ajustar` obtiene el `idUsuario` del admin desde el `Principal`, nunca desde el formulario, para registrar quién hizo el ajuste.

## 7.2 Módulo `cobros`

### `internal/Cobro.java`: el cobro y sus cuotas
```java
public static final int DIAS_ENTRE_CUOTAS = 30;

@OneToMany(mappedBy = "cobro", cascade = CascadeType.ALL, orphanRemoval = true)
@OrderBy("numeroCuota")
private List<Pago> pagos = new ArrayList<>();
```
- `@OneToMany(mappedBy = "cobro")`: un cobro tiene muchos pagos. La columna que los une está del lado de `Pago`, en su campo `cobro`.
- `cascade = ALL`: al guardar el cobro se guardan sus pagos. Nunca se guarda un `Pago` suelto.
- `orphanRemoval = true`: si un pago se quita de la lista, se borra.
- `@OrderBy` hace que la lista venga siempre ordenada por número de cuota.

```java
public Cobro(Long idSocio, Long idPlanActual, Long codigoPlan, Long idUsuarioCajero,
             LocalDateTime fechaHoraCobro, String descripcion, BigDecimal montoTotal, int cantidadCuotas) {
    if (cantidadCuotas < 1 || cantidadCuotas > 12) {
        throw new ReglaNegocioException("Las cuotas tienen que ser entre 1 y 12.");
    }
    ... (asigna los campos) ...
    BigDecimal cuota = montoTotal.divide(BigDecimal.valueOf(cantidadCuotas), 2, RoundingMode.DOWN);
    BigDecimal ultima = montoTotal.subtract(cuota.multiply(BigDecimal.valueOf(cantidadCuotas - 1)));
    for (int numero = 1; numero <= cantidadCuotas; numero++) {
        BigDecimal monto = (numero == cantidadCuotas) ? ultima : cuota;
        var vence = fechaHoraCobro.toLocalDate().plusDays((long) DIAS_ENTRE_CUOTAS * (numero - 1));
        pagos.add(new Pago(this, numero, monto, vence));
    }
}
```
El cálculo de cuotas, paso a paso, con $100 en 3 cuotas:

1. `divide(3, 2, DOWN)` da 33.33: dos decimales, redondeando hacia abajo. Con `BigDecimal` **hay que decir cómo redondear**; si no, una división como 100/3 lanza una excepción porque el resultado no tiene fin.
2. `ultima = 100 − 33.33 × 2` da 33.34.
3. Cuotas: 33.33 + 33.33 + 33.34 = **100.00 exacto**. Los centavos sobrantes van a la última.
4. Vencimientos: cuota 1 hoy (+0 días), cuota 2 a los 30 días, cuota 3 a los 60.

Lo prueba `CobroTest.losCentavosQueSobranVanALaUltimaCuota`.

- `var` deja que Java deduzca el tipo, acá `LocalDate`.
- `(long) DIAS_ENTRE_CUOTAS * (numero - 1)` convierte a `long` antes de multiplicar.
- `condición ? a : b` es el operador ternario: "si condición, a; si no, b".

```java
public BigDecimal getSaldo() {
    BigDecimal pagado = pagos.stream().filter(Pago::estaPagado)
            .map(Pago::getMonto).reduce(BigDecimal.ZERO, BigDecimal::add);   // suma de lo pagado
    return montoTotal.subtract(pagado);
}
```
`reduce(BigDecimal.ZERO, BigDecimal::add)` arranca en 0 y va sumando cada monto. El saldo es un **dato calculado**: no se guarda, se calcula siempre (regla del modelo).

### `internal/Pago.java`
```java
Pago(Cobro cobro, int numeroCuota, BigDecimal monto, LocalDate fechaVencimientoCuota) { ... }
```
Este constructor **no es público**: no tiene modificador, o sea que es visible solo dentro del paquete. Solo `Cobro` puede crear pagos. Es otra forma de proteger las reglas.

```java
public void pagar(MedioPago medio, Long idCajero, LocalDateTime cuando) {
    if (estaPagado()) { throw new ReglaNegocioException("La cuota " + numeroCuota + " ya está pagada."); }
    if (medio == null) { throw new ReglaNegocioException("Elegí el medio de pago."); }
    this.medioPago = medio; this.idUsuarioCajero = idCajero; this.fechaPago = cuando;
}

public boolean estaVencida(LocalDate hoy) {
    return !estaPagado() && fechaVencimientoCuota.isBefore(hoy);   // vence HOY = todavía no vencida
}
```

### `internal/PagoRepository.java`
```java
@Query("""
        select count(p) > 0 from Pago p
        where p.cobro.idSocio = :idSocio and p.cobro.anulado = false
          and p.fechaPago is null and p.fechaVencimientoCuota < :hoy
        """)
boolean tieneCuotaVencida(@Param("idSocio") Long idSocio, @Param("hoy") LocalDate hoy);
```
- `p.cobro.idSocio` navega la relación: JPA arma el JOIN solo.
- `count(p) > 0` devuelve `true` o `false` directamente.
- Las cuotas de cobros anulados no cuentan.

`pendientesDelSocio` usa `join fetch p.cobro`, que trae el cobro en la misma consulta.

### `MedioPago.java`: un enum con datos
```java
public enum MedioPago {
    EFECTIVO("Efectivo"), DEBITO("Débito"), ...;
    private final String etiqueta;
    MedioPago(String etiqueta) { this.etiqueta = etiqueta; }
    public String getEtiqueta() { return etiqueta; }
}
```
- En la base se guarda `DEBITO`, que es seguro y sin tildes.
- En pantalla se muestra `Débito`: Thymeleaf lo lee con `${m.etiqueta}`, que llama a `getEtiqueta()`.

### `CobroService.java`
```java
public Long registrarCompra(Long idSocio, Long codigoPlan, int cantidadCuotas,
                            MedioPago medioPrimeraCuota, Long idCajero) {
    var socio = socioService.porId(idSocio).orElseThrow(...);
    if (!socio.activo()) { throw new ReglaNegocioException("El socio está dado de baja."); }
    PlanDatos plan = planService.porCodigo(codigoPlan).orElseThrow(...);
    LocalDateTime ahora = LocalDateTime.now(reloj);

    Long idPlanActual = pasesService.crearPlanActual(idSocio, codigoPlan, ahora.toLocalDate());  // planes

    String descripcion = plan.nombre() + " · " + plan.cantidadPases() + " pases · " + ...;
    Cobro cobro = new Cobro(idSocio, idPlanActual, codigoPlan, idCajero, ahora, descripcion,
            plan.precio(), cantidadCuotas);
    cobro.getPagos().getFirst().pagar(medioPrimeraCuota, idCajero, ahora);   // la 1.ª cuota se paga ya
    return cobros.save(cobro).getCodigoCobro();
}
```
**Una sola transacción para dos módulos.** `CobroService` es `@Transactional`, y cuando llama a `pasesService.crearPlanActual(...)`, ese método **se suma a la misma transacción**. Si después falla algo, por ejemplo cuotas = 13, se deshace también el plan actual. Nunca queda un socio con pases sin cobro, o con cobro sin pases.

Casos de pago del modelo:
- contado = 1 cuota;
- cuotas del club = N cuotas (`Pago`), la primera pagada al momento;
- tarjeta de crédito en cuotas = **contado** con medio `CREDITO`, porque las cuotas las cobra el banco y no el club. La pantalla lo aclara.

```java
public void anular(Long codigoCobro) {
    Cobro cobro = buscar(codigoCobro);
    cobro.anular();
    pasesService.anular(cobro.getIdPlanActual());   // → evento → reservas cancela las pendientes
}
```
Al anular un cobro pasa todo esto en cadena, en la **misma transacción**:
1. el cobro queda anulado;
2. su plan actual queda anulado;
3. se publica el evento;
4. `reservas` cancela las reservas pendientes de ese plan.

### `web/CobrosAdminController.java`
Lo nuevo:
```java
@ModelAttribute("mediosPago")
MedioPago[] mediosPago() { return MedioPago.values(); }   // forma corta de agregar al modelo
```
```java
@GetMapping("/nuevo")
String nuevo(@RequestParam(required = false) Long idSocio, Model model) {
    model.addAttribute("socios", socioService.buscar(null).stream().filter(s -> s.activo()).toList());
    ...
    model.addAttribute("idSocio", idSocio);   // si viene de "Vender plan" en la lista, el socio ya está elegido
```
Si la venta falla, redirige a `/admin/cobros/nuevo?idSocio=...` con el error. Así no hay que volver a elegir el socio.
