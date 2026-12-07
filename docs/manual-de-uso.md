# Manual de uso · Sistema del club de pádel

Este manual explica **cómo usar** el sistema día a día. Para saber cómo está programado, mirá [la guía](guia/README.md).

## 1. Prender y apagar el sistema

> Explicado paso a paso, con qué hacer si algo falla: [levantar-y-apagar.md](levantar-y-apagar.md).

### Con Docker (recomendado: no necesitás Java instalado)

La primera vez:

```bash
cp .env.example .env     # creá tu archivo de claves
nano .env                # poné claves largas en DB_PASSWORD y ADMIN_PASSWORD
                         # DATOS_DEMO=true si querés datos de ejemplo para probar
docker compose up --build -d
```

| Para… | Comando |
|---|---|
| Prender todo (base + sistema) | `docker compose up -d` |
| Prender después de cambiar el código | `docker compose up --build -d` |
| Ver qué está pasando (registros) | `docker compose logs -f app` (salís con `Ctrl + C`) |
| Apagar sin perder datos | `docker compose stop` |
| **Borrar todo, incluidos los datos** | `docker compose down -v` |

La primera construcción tarda varios minutos, porque descarga Java y las librerías. Las siguientes son mucho más rápidas.

### Sin Docker para el sistema (modo desarrollo)

```bash
docker compose up -d db      # solo la base
./mvnw spring-boot:run       # el sistema, con Java 25
```

### Entrar

Abrí **<http://localhost:8080>** en el navegador.

- Desde un celular o tablet **en la misma red Wi-Fi**, usá la IP de la computadora, por ejemplo `http://192.168.0.10:8080`. Así se usa la pantalla de la cancha en una tablet.
- La IP la ves con `hostname -I`.

Ingresá con el email y la contraseña de `ADMIN_EMAIL` y `ADMIN_PASSWORD` de tu `.env`. Al entrar, cada persona va directo a su pantalla según su rol.

**Por seguridad, después de 5 contraseñas equivocadas seguidas, esa cuenta queda bloqueada 15 minutos** (aunque después se escriba la correcta). Pasado ese tiempo se desbloquea sola. Si alguien se olvidó la clave, el admin le pone una nueva desde **Editar → Cambiar contraseña**. Si no se usa, la sesión se cierra sola a los 30 minutos.

## 2. Puesta en marcha del club (administrador)

Hacelo **en este orden**, porque cada paso necesita el anterior:

### Paso 1 · Cargar los profesores
**Menú → Profesores → Nuevo profesor**
1. Completá nombre, apellido, documento, email y una contraseña inicial de 8 caracteres o más. Con ese email y esa clave entra el profesor.
2. Al guardar, se abre su ficha. En **"Días y horarios de trabajo"** ves su semana como un almanaque: una columna por día, con los bloques en que trabaja.
   - Para agregar: marcá uno o varios días, elegí **de** y **a** (cada media hora) y tocá **Agregar**. Ejemplo: Lun a Vie, de 08:00 a 12:00. Si trabaja mañana y tarde, cargá los dos bloques por separado.
   - Para quitar un bloque, tocá la **×** al lado de él.
   - Sin horarios cargados no se le pueden asignar clases.

### Paso 2 · Crear los planes que vende el club
**Menú → Planes → Nuevo plan**

| Campo | Qué significa | Ejemplo |
|---|---|---|
| Nombre | Cómo se llama | Pack 8 |
| Cantidad de pases | Cuántas clases incluye | 8 |
| Días de vigencia | Cuánto dura desde que se compra | 45 |
| Horas para cancelar | Si el socio cancela con al menos esta anticipación, recupera el pase | 1 |
| Precio | Precio total | 56000 |

- Si después cambiás un plan, **no afecta a los que ya se vendieron**.
- Para dejar de venderlo usá **"Dejar de vender"**. Los planes no se borran.

### Paso 3 · Armar la agenda semanal de clases
**Menú → Agenda → Nuevo horario**
Se completa en pasos, tocando opciones en vez de escribir:
1. **¿Qué días?** Marcá uno o varios: Lun, Mié y Vie crea los tres horarios de una vez.
2. **¿A qué hora empieza?** Tocá la hora (7 a 22) y los minutos (:00, :15, :30 o :45).
3. **¿Cuánto dura?** 45 minutos, 1 hora, 1 h 30 o 2 horas. La hora de fin se calcula sola, y arriba ves el resumen, por ejemplo "Lun, Mié, Vie · 18:00 a 19:30".
4. Cupo (cuántos alumnos) y desde qué fecha.
5. **Profesor:** al elegirlo aparece **su semana**, con sus horarios de trabajo, las clases que ya tiene y la clase nueva marcada. Si no entra, te avisa antes de guardar, por ejemplo: "Lucía Gómez no trabaja el domingo de 10:00 a 11:30".
- El **profesor es opcional**. Si todavía no sabés quién la da, dejá "Sin profesor por ahora". Los socios pueden reservarla igual y ven "Profesor a confirmar".
- Para asignarlo después: en **Agenda**, la clase aparece con la etiqueta "Sin profesor". Elegí el profesor en el desplegable de esa fila y tocá **Asignar**. Con el filtro "Sin profesor" ves todas las que faltan.
- "Hasta" es opcional. Si lo dejás vacío, el horario se repite todas las semanas sin fin.
- Si elegís profesor (al crear o al asignar), el sistema no te deja:
  - poner una clase fuera del horario de trabajo del profesor;
  - pisar otra clase del mismo profesor.

**Para cambiar un horario**, tocá **Editar** en su fila de la agenda. Es la misma pantalla que para crearlo, con todo ya cargado: cambiás la hora, la duración, el cupo, las fechas o el profesor, y **Guardar cambios**.
- **Si la clase no tiene socios anotados** de hoy en adelante, podés cambiar todo, hasta el día.
- **Si tiene socios anotados**, arriba aparece un aviso amarillo con cuántos son:
  - mantienen su lugar con el horario nuevo, así que **avisales del cambio**;
  - **el día no se puede cambiar** (los otros días aparecen tachados): sus reservas quedarían en un día sin clase. Para eso, finalizá la clase y creá otra;
  - el cupo no puede quedar por debajo de los que ya están anotados en una clase;
  - las fechas no pueden dejar afuera una clase con anotados.
- Al editar se cambia **un** horario. Para sumar días, creá un horario nuevo (ahí sí podés marcar varios).

Para dejar de dar un horario, usá **Finalizar** con la fecha de la última clase. Las reservas posteriores se cancelan solas y a los socios **se les devuelve el pase**.

### Paso 4 · Dar de alta a los socios
**Menú → Socios → Nuevo socio**
- Nombre, apellido, documento, teléfono, email y contraseña inicial.
- Pasale al socio su email y esa clave. Después puede cambiarla él mismo desde **Mi cuenta**.

## 3. El día a día del administrador

### La pantalla de inicio
Al entrar, el administrador ve **"Hoy en el club"**:
- cuatro números: socios activos, clases de hoy (con anotados y presentes), lo cobrado este mes y las cuotas vencidas. Si hay cuotas vencidas, ese número aparece en rojo;
- las clases de hoy, con una barra que muestra qué tan llenas están;
- las cuotas vencidas, cada una con un botón **Cobrar**;
- un buscador de socios y accesos rápidos a lo más usado.

### Buscar y filtrar
- **Socios:** buscá por nombre, apellido o DNI, y filtrá por estado (activos, de baja o todos). Los filtros quedan en la dirección: podés guardarla en favoritos.
- **Cobros:** buscá por socio, plan o número de cobro, y filtrá: **Con saldo** (deben algo), **Vencidas**, **Pagados** o **Anulados**.
- **Agenda:** filtrá al instante por día, profesor y turno.
- **Clases:** elegí el día con las flechas o el calendario, y el profesor con el desplegable.

### Vender un plan
**Menú → Cobros → Vender un plan**. También desde la lista de socios, con el botón **"Vender plan"**.

1. Elegí el socio y el plan.
2. **Cuotas:**
   - **Contado**: se paga todo ahora.
   - **2 a 6 cuotas**: las financia el club. La primera se cobra ahora y las siguientes vencen cada 30 días.
   - **Tarjeta de crédito en cuotas**: elegí **Contado** con medio **Crédito**, porque las cuotas las cobra el banco y no el club.
3. Elegí el medio de pago de lo que paga hoy y tocá **Cobrar**.

En ese momento el socio ya tiene sus pases y puede reservar.

**No se puede vender** un plan a un socio que todavía tiene uno vigente con pases. Puede comprar otro cuando se le terminen los pases o se le venza.

### Cobrar una cuota pendiente
**Cobros →** abrí el cobro con **Ver** **→** en la cuota, elegí el medio de pago y tocá **"Cobrar cuota"**.

Si una cuota se vence sin pagar, **el socio no puede reservar** hasta que la pague. En el detalle aparece en rojo como "Vencida".

### Anular un cobro
**Cobros → Ver → Anular cobro**. Pide confirmación. Al anular:
- se anula el plan del socio, que pierde los pases;
- se cancelan sus reservas pendientes.

Usalo si un cobro se cargó mal.

### Devolver pases a mano
Por ejemplo, si llovió y se suspendió la clase.

**Socios → Pases** (en la fila del socio) **→** en su plan, indicá cuántos pases devolver y el **motivo** (obligatorio) **→ Devolver pases**.

Queda registrado quién lo hizo, cuándo y por qué.

### Ver las clases del día
**Menú → Clases**
- Muestra cada clase con sus anotados y el estado de cada uno: Reservada, Presente o Ausente.
- Con las flechas, **Hoy** o el calendario navegás entre días. Con el desplegable ves las de un solo profesor.
- El buscador encuentra a un alumno al instante.

### Gestionar socios y profesores
Desde **Editar**:
- **Cambiar datos.**
- **Cambiar contraseña**: si alguien se la olvidó, le ponés una nueva y se la pasás.
- **Dar de baja**: ya no puede iniciar sesión, pero se conserva todo su historial. Con **Reactivar** vuelve.

## 4. El socio (pensado para el celular)

El socio entra con su email y clave y ve **una sola pantalla** con todo:

1. **Su plan**: cuántos pases le quedan, cuándo vence y hasta cuántas horas antes puede cancelar sin perder el pase.
   - Si no tiene plan, ve un aviso para comprar uno en el club.
   - Si debe una cuota vencida, ve un aviso en rojo.
2. **Sus clases, en tres grupos:**
   - **Mis clases de hoy**: destacadas con una línea verde. Si no tiene, dice "Hoy no tenés clases".
   - **Mis próximas clases**: de mañana en adelante.
   - **Clases canceladas**: cerradas, con la cantidad entre paréntesis. Se abren tocándolas, y se ven tachadas.

   En hoy y próximas está el botón para cancelar:
   - **"Cancelar"**: está a tiempo y **recupera el pase**.
   - **"Cancelar (pierde el pase)"**: ya pasó el límite. Se libera el lugar, pero el pase se pierde.
3. **Reservar una clase**: las clases de los próximos 7 días, agrupadas por día ("Hoy", "Mañana", …), con una barra y los lugares libres.
   - Arriba hay filtros para encontrar rápido una clase: **día**, **turno** (mañana, tarde o noche), **profesor** y **"Solo con lugar"**, que viene marcado. Responden al instante, sin recargar.
   - Al tocar **Reservar** se **descuenta 1 pase en el momento**.
   - Si la clase está completa, o ya la reservó, no aparece el botón.
4. **Clases anteriores**, con su estado: Presente, Ausente o Cancelada.

**Muy importante para el socio:** al llegar al club tiene que **escribir su DNI en la pantalla de la cancha antes de que empiece la clase**. Si no lo hace, al empezar la clase queda **Ausente** y el pase se pierde.

## 5. El profesor

- **Mis clases**: sus clases del día con la lista de anotados y quién ya llegó (Presente).
  - Arriba ve tres números: cuántas clases tiene, cuántos anotados y cuántos presentes.
  - Cada clase muestra una barra con cuántos lugares están ocupados.
  - Puede ver otros días con las flechas o el calendario, y buscar un alumno por nombre.
  - Solo ve **sus** clases, no las de otros profesores.
- **Cancha**: puede abrir la pantalla de ingreso en su celular o tablet.

## 6. La pantalla de la cancha

Es una tablet o celular que queda en la cancha con la sesión de un profesor o del admin, en **Menú → Cancha**.

1. El socio escribe su DNI con el teclado grande de la pantalla y toca **OK**.
2. La pantalla responde:
   - **en verde**: "¡Hola, Ana! Clase de 18:00 con Lucía Gómez. Te quedan 6 pases." Queda **Presente**;
   - **en rojo**: "DNI no encontrado", o "no tenés una clase por empezar hoy".
3. A los 8 segundos la pantalla se limpia sola para el siguiente.

Consejos:
- Dejá la tablet enchufada y con la pantalla siempre encendida.
- La sesión de quien abrió la pantalla queda iniciada. No la dejes en una pantalla de administrador: entrá directo a `/cancha`.

## 7. Qué pasa automáticamente

| Cuándo | Qué hace el sistema |
|---|---|
| Cada minuto | Las reservas de clases que ya empezaron y siguen en "Reservada" pasan a **Ausente** |
| Al vencer una cuota | El socio no puede reservar hasta pagarla |
| Al vencer el plan o terminarse los pases | El socio no puede reservar, y ya se le puede vender un plan nuevo |
| Al anular un cobro | Se anula el plan y se cancelan sus reservas pendientes |
| Al finalizar una agenda | Se cancelan las reservas posteriores y se devuelven los pases |

## 8. Probar con datos de ejemplo

Con `DATOS_DEMO=true` en el `.env` **y la base vacía**, al arrancar se cargan:

| Usuario (clave `demo12345`) | Para probar… |
|---|---|
| ana@club.com | Socia con Pack 8 y una reserva: cancelar, reservar |
| juan@club.com | Socio con cuotas pendientes |
| sofia@club.com | Socia sin plan: ver cómo se bloquea la reserva |
| lucia@club.com | Profesora: "Mis clases" y la cancha |
| martin@club.com | Profesor de la noche |

DNI para probar la cancha: Ana `30111222`, Juan `31222333`, Sofía `32333444`.

Para volver a empezar de cero: `docker compose down -v` y después `docker compose up -d`.
**Ojo: esto borra todos los datos.**

Antes de usar el sistema de verdad, poné `DATOS_DEMO=false`, borrá la base y empezá limpio.

## 9. Respaldo de los datos

Para hacer una copia de la base, que conviene hacer a diario:

```bash
docker exec padel-db pg_dump -U padel padel | gzip > respaldo-$(date +%F).sql.gz
```

Para restaurarla en una base vacía:

```bash
gunzip -c respaldo-2026-12-06.sql.gz | docker exec -i padel-db psql -U padel padel
```

Los respaldos tienen datos personales de los socios: guardalos en un lugar seguro y **nunca en Git** (el `.gitignore` ya los excluye).
