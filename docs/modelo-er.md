# Modelo entidad-relación · Club de pádel

Estado: **implementado** (ver `src/main/resources/db/migration/V1__esquema_inicial.sql`) · Última actualización: 6/12/2026

Diagrama: https://claude.ai/artifact/NzMYxge7mE2htBGex1jFJK

Convenciones:
- **PK** = clave primaria · **FK** = clave foránea · **UNIQUE** = no se puede repetir.
- Los datos que se calculan (por ejemplo, los pases que le quedan a un socio) no se guardan.

---

## Entidades

### Usuario
Cuenta para iniciar sesión. Se guarda en nuestra base (PostgreSQL); Spring Security la consulta al iniciar sesión.

| Atributo | Clave / restricción | Nota |
|---|---|---|
| idUsuario | PK | |
| email | UNIQUE | Se usa para iniciar sesión |
| contraseña | | Siempre cifrada (hash BCrypt), nunca el texto |
| rol | | ADMIN, PROFESOR o SOCIO |
| fechaCreacion | | |
| fechaBaja | | Vacía = activo. Con fecha = no puede iniciar sesión |

El administrador no tiene tabla propia: es un Usuario con rol ADMIN.

### Categoria
Nivel de juego del socio: Primera, Segunda, Tercera, Cuarta, Quinta, Sexta, Séptima, Octava, Novena y Principiante.

| Atributo | Clave / restricción | Nota |
|---|---|---|
| idCategoria | PK | |
| nombre | UNIQUE | |
| orden | UNIQUE | 1 = Primera … 10 = Principiante. Sirve para ordenar y comparar |

### Socio
| Atributo | Clave / restricción | Nota |
|---|---|---|
| idSocio | PK | |
| tipoDni | UNIQUE (tipoDni, dni) | |
| dni | UNIQUE (tipoDni, dni) | |
| nombre | | |
| apellido | | |
| telefono | | |
| idUsuario | FK → Usuario, UNIQUE | El email y la contraseña están en Usuario |
| idCategoria | FK → Categoria | Obligatorio |

### Profesor
| Atributo | Clave / restricción | Nota |
|---|---|---|
| idProfesor | PK | |
| tipoDni | UNIQUE (tipoDni, dni) | |
| dni | UNIQUE (tipoDni, dni) | |
| nombre | | |
| apellido | | |
| direccion | | |
| telefono | | |
| idUsuario | FK → Usuario, UNIQUE | |

Opcional: `codigoProfesor` UNIQUE si se quiere mostrar un código (por ejemplo "P-001"). No es la PK.

### DisponibilidadProfesor
Días y horarios en que trabaja cada profesor. Una fila por bloque: lunes 08:00–12:00 y lunes 17:00–21:00 son dos filas.

| Atributo | Clave / restricción | Nota |
|---|---|---|
| idProfesor | PK, FK → Profesor | |
| diaSemana | PK | |
| horaDesde | PK | |
| horaHasta | | Debe ser mayor que horaDesde |

### Plan
Lo que se vende (el catálogo). Lo compran muchos socios.

| Atributo | Clave / restricción | Nota |
|---|---|---|
| codigoPlan | PK | |
| nombre | | |
| descripcion | | |
| cantidadPases | | |
| diasVigencia | | Días que dura desde que se compra |
| horasLimiteCancelacion | | Lo define el admin. Cancelando con al menos estas horas de anticipación, se devuelve el pase |
| precio | | |
| fechaCreacion | | |
| activo | | Para dejar de venderlo sin borrarlo |

### PlanActual
El plan que compró (o recibió de regalo) un socio, con sus pases. El socio tiene **un solo plan vigente** a la vez.

| Atributo | Clave / restricción | Nota |
|---|---|---|
| idPlanActual | PK | |
| idSocio | FK → Socio | |
| codigoPlan | FK → Plan | |
| pasesTotales | | Copia de cantidadPases del plan |
| pasesUsados | | Entre 0 y pasesTotales |
| fechaInicio | | |
| fechaVencimiento | | fechaInicio + diasVigencia del plan |
| anulado | | Si se anula el cobro, se anula también |

Un PlanActual sin ningún Cobro que lo apunte es un plan regalado.

### Cobro
La descripción de lo que pagó el socio.

| Atributo | Clave / restricción | Nota |
|---|---|---|
| codigoCobro | PK | |
| idSocio | FK → Socio | |
| idPlanActual | FK → PlanActual, UNIQUE | Obligatorio: el plan actual que generó este cobro |
| codigoPlan | FK → Plan | Repetido (se conoce por el PlanActual). Pendiente decidir si se saca |
| idUsuarioCajero | FK → Usuario | Quién cobró |
| fechaHoraCobro | | |
| descripcion | | |
| montoTotal | | Copia del precio al momento de cobrar |
| cantidadCuotas | | 1 = contado |
| anulado | | |

### Pago
Cada cuota de un cobro.

| Atributo | Clave / restricción | Nota |
|---|---|---|
| idPago | PK | |
| codigoCobro | FK → Cobro | |
| numeroCuota | UNIQUE (codigoCobro, numeroCuota) | |
| monto | | |
| fechaVencimientoCuota | | |
| fechaPago | | Vacía = cuota sin pagar |
| medioPago | | Va acá porque cada cuota puede pagarse distinto |
| idUsuarioCajero | FK → Usuario | Quién cobró la cuota |

Casos: contado = 1 pago · cuotas del club = un Pago por cuota · tarjeta de crédito en cuotas = 1 pago con medioPago CREDITO (las cuotas las maneja el banco).

### Agenda
Horarios de clase que define el administrador. El socio solo puede reservar en estos.

| Atributo | Clave / restricción | Nota |
|---|---|---|
| idAgenda | PK | |
| idProfesor | FK → Profesor, **opcional** | Vacío = clase todavía sin profesor; se asigna después |
| diaSemana | | |
| horaInicio | | |
| horaFin | | Debe ser mayor que horaInicio |
| cupo | | Mayor que 0 |
| fechaDesde | | Desde cuándo vale este horario |
| fechaHasta | | Vacía = sin fecha de fin |

### Reserva
Un socio anotado en una clase de la agenda, en una fecha concreta.

| Atributo | Clave / restricción | Nota |
|---|---|---|
| idReserva | PK | |
| idSocio | FK → Socio | |
| idAgenda | FK → Agenda | |
| fechaClase | | Fecha concreta de la clase |
| estado | | RESERVADA, PRESENTE, AUSENTE o CANCELADA |
| fechaHoraReserva | | |
| idPlanActual | FK → PlanActual | Obligatorio: el plan del que se descontó el pase al reservar |

UNIQUE (idSocio, idAgenda, fechaClase): no se anota dos veces en la misma clase. Se aplica solo a las reservas **no canceladas** (índice único parcial en PostgreSQL), así el socio puede volver a anotarse si canceló.

### AjustePases
Devolución manual de pases, por ejemplo si el club suspende una clase.

| Atributo | Clave / restricción | Nota |
|---|---|---|
| idAjuste | PK | |
| idPlanActual | FK → PlanActual | |
| cantidad | | Pases que se devuelven (resta de pasesUsados) |
| motivo | | Obligatorio |
| idUsuario | FK → Usuario | Quién lo hizo |
| fechaHora | | |
| idReserva | FK → Reserva, opcional | De qué clase se devolvió |

---

## Relaciones

| Relación | Cardinalidad |
|---|---|
| Usuario – Socio | 1 a 0..1 |
| Usuario – Profesor | 1 a 0..1 |
| Categoria – Socio | 1 a 0..N |
| Profesor – DisponibilidadProfesor | 1 a 0..N |
| Profesor – Agenda | 0..1 a 0..N (una agenda puede no tener profesor todavía) |
| Socio – Cobro | 1 a 0..N |
| Socio – PlanActual | 1 a 0..N |
| Socio – Reserva | 1 a 0..N |
| Plan – PlanActual | 1 a 0..N |
| Plan – Cobro | 1 a 0..N |
| Cobro – PlanActual | 1 a 1 (cada cobro genera 1 plan actual; un plan actual tiene 0..1 cobro) |
| Cobro – Pago | 1 a 1..N |
| PlanActual – Reserva | 1 a 0..N |
| PlanActual – AjustePases | 1 a 0..N |
| Reserva – AjustePases | 0..1 a 0..N |
| Agenda – Reserva | 1 a 0..N (por fecha, como máximo `cupo`) |
| Usuario – Cobro, Pago, AjustePases | 1 a 0..N (quién cobró o ajustó) |

---

## Datos calculados

- **Pases que le quedan en un plan actual:** pasesTotales − pasesUsados.
- **Plan vigente del socio:** su PlanActual con `anulado` = no, `fechaVencimiento` ≥ fecha de la clase y `pasesUsados` < `pasesTotales`. Como hay uno solo, no hace falta elegir.
- **Pases que le quedan al socio:** pasesTotales − pasesUsados de su plan vigente.
- **Cupo libre de una clase:** cupo de la Agenda − reservas no canceladas de esa agenda en esa fechaClase.
- **Saldo de un cobro:** montoTotal − la suma de los pagos con fechaPago.
- **Cuota vencida:** un pago sin fechaPago y con fechaVencimientoCuota anterior a hoy.

---

## Reglas que controla el programa

Una tabla no puede revisar filas de otra, así que estas no las garantiza la base:

1. **Agenda:** el profesor es opcional. Si tiene (al crearla o al asignarlo después), el horario tiene que caer dentro de la DisponibilidadProfesor de ese profesor y no superponerse con otra Agenda suya.
2. **Comprar un plan:** solo si el socio no tiene un plan vigente. Se crean el PlanActual y el Cobro (con sus Pagos) en el mismo paso, y el Cobro guarda el `idPlanActual`.
3. **Reservar:**
   - el socio tiene que tener un plan vigente; si no, no puede reservar;
   - no puede tener cuotas vencidas sin pagar;
   - la `fechaClase` tiene que ser el mismo día de la semana que la Agenda y estar entre fechaDesde y fechaHasta;
   - tiene que haber cupo en esa fecha.
4. **Descuento:** el pase se descuenta siempre al reservar: `pasesUsados` + 1 y la reserva guarda el `idPlanActual`.
5. **Cancelar:**
   - con al menos `horasLimiteCancelacion` (del plan) de anticipación: la reserva queda CANCELADA y se devuelve el pase (`pasesUsados` − 1);
   - con menos anticipación: la reserva queda CANCELADA, se libera el lugar y el pase no se devuelve.
6. **Ingreso en la cancha:** el socio ingresa su DNI en la cancha antes de que empiece la clase y la reserva pasa a PRESENTE.
7. **Ausente automático:** al llegar la hora de inicio, toda reserva que siga en RESERVADA pasa a AUSENTE. El pase ya estaba descontado y no se devuelve.
8. **Anular un cobro:** se anula su PlanActual, y las reservas pendientes de ese plan se cancelan solas.

---

## Pendientes

- [ ] ¿Sacar `codigoPlan` de Cobro? Está repetido. (Por ahora se mantiene.)
- [ ] ¿Cada clase de la Agenda es de una categoría? ¿Puede anotarse en categorías cercanas? (para después)
- [ ] ¿Las clases se dan en canchas concretas? Si es así, agregar la entidad Cancha. (Por ahora no.)

### Decisiones tomadas al construir el sistema
- [x] Categorías 5 a 9: "Quinta" … "Novena".
- [x] Agenda semanal que se repite entre fechaDesde y fechaHasta. Las clases no se guardan: se calculan.
- [x] La duración de cada clase sale de horaInicio y horaFin de su Agenda (no es fija).
- [x] Las cuotas del club vencen cada 30 días; la primera se paga al cobrar.
- [x] Finalizar una agenda cancela las reservas posteriores y devuelve sus pases.
- [x] (6/12/2026) El profesor de la Agenda es opcional: se puede crear el horario sin profesor y asignarlo después. Los socios pueden reservar igual; ven "Profesor a confirmar".
- [x] La pantalla de la cancha la abren el admin o un profesor (no hay rol "cancha").
