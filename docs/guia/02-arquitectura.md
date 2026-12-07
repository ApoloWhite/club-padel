# 2. La arquitectura: monolito modular

## 2.1 El problema que resuelve

Hay dos formas típicas de organizar un sistema:

- **Monolito clásico.** Todo en un solo programa, organizado por capas técnicas: una carpeta `controllers/`, otra `services/`, otra `repositories/`. Es simple de arrancar. Pero con el tiempo cualquier clase usa cualquier otra. Cambiar cómo se cobra termina rompiendo las reservas, y nadie sabe por qué.
- **Microservicios.** Cada parte es un programa separado, con su propia base y comunicación por la red. Los límites quedan muy claros, pero hay que desplegar, monitorear y versionar diez programas. Para un club es muchísimo trabajo.

El **monolito modular** toma lo mejor de cada uno:
- es **un solo programa**, con una sola base y un solo despliegue;
- está dividido en **módulos por tema del negocio** (socios, planes, cobros, reservas…), con reglas estrictas sobre qué puede ver cada módulo de los otros.

Si algún día un módulo necesita ser un servicio aparte, ya está separado.

## 2.2 Qué es un módulo en este proyecto

Cada paquete que está al lado de `PadelApplication` es un módulo:

```
com.clubpadel.padel
├── PadelApplication.java
├── compartido/   ├── usuarios/   ├── socios/   ├── profesores/
├── planes/       ├── cobros/     ├── agenda/   ├── reservas/
├── panel/        └── demo/
```

`panel` es el inicio del administrador: **solo lee** de `socios`, `cobros`, `agenda` y `reservas` para mostrar los números del día, y no tiene tablas propias. Está arriba de todo en el mapa de dependencias. Por eso la página `/admin` no vive en `usuarios`: si estuviera ahí, `usuarios` dependería de `cobros` y `reservas`, que a su vez dependen de `usuarios`, y se formaría un ciclo.

Dentro de cada módulo hay tres zonas. Tomemos el módulo `planes` como ejemplo:

```
planes/
├── package-info.java          descripción del módulo
├── PlanService.java           ┐
├── PasesService.java          │ API PÚBLICA: lo único que los demás
├── PlanDatos.java ...         │ módulos pueden usar (servicios,
├── PlanActualAnulado.java     ┘ records y eventos)
├── internal/                  ┐
│   ├── Plan.java              │ INTERNO: entidades y repositorios.
│   ├── PlanActual.java        │ Nadie de afuera puede tocarlos
│   └── PlanRepository.java …  ┘
└── web/                       ┐
    ├── PlanesAdminController  │ PANTALLAS del módulo
    └── PlanForm.java          ┘
```

Esto **no es solo una convención**. **Spring Modulith** considera API pública solo la raíz del paquete; los subpaquetes, como `internal` y `web`, quedan ocultos para los demás módulos. La prueba `ModularidadTest` llama a `ApplicationModules.verify()`, que analiza el código compilado. Falla si se cumple alguna de estas condiciones:

- un módulo usa una clase interna de otro. Por ejemplo, si `reservas` importara `planes.internal.PlanActual`;
- hay un ciclo, por ejemplo `planes → cobros → planes`.

Así la regla se cumple sola: si alguien la rompe, la compilación con pruebas (`./mvnw verify`) falla.

## 2.3 Reglas de oro

1. **Entre módulos se usan servicios públicos y records, nunca entidades.** `reservas` no recibe un `PlanActual` (la entidad), recibe un `PlanActualDatos` (un record de solo lectura). Así nadie de afuera puede hacer `planActual.setPasesUsados(-5)`.
2. **Entre módulos se guardan números de id, no objetos JPA.** La entidad `Reserva` tiene `Long idSocio`, no `@ManyToOne Socio socio`.
   - En la base **sí** hay clave foránea (`REFERENCES socio`), así que la integridad está garantizada.
   - En Java, cada módulo es dueño de sus tablas.
   - Dentro de un mismo módulo sí se pueden usar relaciones JPA (`@ManyToOne`). Por ejemplo, `Socio` tenía `@ManyToOne Categoria` porque las dos eran del módulo `socios` (las categorías se quitaron después, ver capítulo 4.4).
3. **Las dependencias van en una sola dirección.** No puede haber ciclos.
4. **Cuando un módulo de abajo necesita avisar algo a uno de arriba, publica un evento.** Lo explicamos en 2.5.

## 2.4 El mapa de dependencias

Una flecha `A → B` significa "A usa la API de B".

```
                     ┌────────────┐
                     │ compartido │  ← lo usan todos; no usa a nadie
                     └────────────┘
                     ┌──────────┐
                     │ usuarios │
                     └──────────┘
                      ▲        ▲
            ┌─────────┘        └─────────┐
       ┌────────┐                  ┌────────────┐
       │ socios │                  │ profesores │
       └────────┘                  └────────────┘
         ▲    ▲                          ▲
         │  ┌─┴──────┐                   │
         │  │ planes │ (su web usa socios y usuarios)
         │  └────────┘                   │
         │    ▲                     ┌────────┐
       ┌─┴────┴─┐                   │ agenda │
       │ cobros │                   └────────┘
       └────────┘                        ▲
            ▲                            │
            └──────────┐   ┌─────────────┘
                     ┌─┴───┴────┐
                     │ reservas │  usa agenda, planes, cobros, socios,
                     └──────────┘  profesores y usuarios
                          ▲
                     ┌────┴───┐
                     │  demo  │  usa a todos (solo para cargar ejemplos)
                     └────────┘
```

Fijate que `reservas` está arriba de todo, porque es el módulo que junta todo: para reservar hace falta una clase (agenda), un pase (planes) y no deber cuotas (cobros).

## 2.5 Eventos: cuando el de abajo tiene que avisar al de arriba

Hay dos reglas del club que van "hacia arriba":

- "Si se anula un plan, se cancelan sus reservas pendientes." `planes` sabe que se anuló, pero las reservas son de `reservas`.
- "Si se termina una agenda, se cancelan las reservas posteriores." `agenda` lo sabe, pero las reservas son de `reservas`.

Si `planes` llamara a `ReservaService`, tendríamos el ciclo `reservas → planes → reservas`. La solución es un **evento**:

```java
// planes/PasesService.java — el que avisa
eventos.publishEvent(new PlanActualAnulado(idPlanActual, plan.getIdSocio()));

// reservas/ReservaService.java — el que escucha
@EventListener
void alAnularPlanActual(PlanActualAnulado evento) { ... }
```

- `planes` publica "pasó esto" y **no sabe quién escucha**.
- `reservas` conoce el evento, porque `PlanActualAnulado` es un record público de `planes`, y reacciona.
- La dependencia queda `reservas → planes`, sin ciclo.

`@EventListener` corre **en el mismo momento y en la misma transacción** que quien publicó. Si cancelar las reservas fallara, también se desharía la anulación del plan. Todo o nada.

## 2.6 Las capas dentro de un módulo

Una petición viaja así, por ejemplo cuando el socio toca "Reservar":

```
Navegador ──POST /socio/reservar──▶ SocioController            (web: lee los datos del formulario)
                                         │
                                         ▼
                                    ReservaService.reservar()   (API: reglas del negocio)
                                     │      │       │
              AgendaService.clase() ◀┘      │       └▶ PasesService.descontarPase()  (otros módulos)
                                            ▼
                                    ReservaRepository.save()    (internal: base de datos)
                                            │
                                            ▼
                                       PostgreSQL
```

Qué hace cada capa:
- **El controlador** traduce entre la web y Java. Nada de reglas del negocio.
- **El servicio** tiene las reglas. Es `@Transactional`: todo lo que hace se guarda junto o no se guarda.
- **La entidad** protege sus propios datos. Por ejemplo, `PlanActual.usarPase()` no deja usar más pases de los que hay.
- **El repositorio** solo lee y guarda.

## 2.7 Cómo se protegen los datos ante dos personas a la vez

Un sistema web atiende muchas personas al mismo tiempo. Hay tres lugares donde eso podía causar errores, y se resolvieron con **bloqueos** de PostgreSQL:

| Riesgo | Solución | Dónde |
|---|---|---|
| Dos socios toman el último lugar a la vez y la clase queda con un lugar de más | Bloqueo por clase: `pg_advisory_xact_lock(idAgenda, día)`. El segundo espera al primero y después ve la clase completa | `ReservaRepository.bloquearClase` |
| El socio reserva dos clases a la vez y se descuenta mal un pase | `SELECT ... FOR UPDATE` sobre su plan (`@Lock(PESSIMISTIC_WRITE)`) | `PlanActualRepository.vigentesParaDescontar` |
| Dos cajeros le venden un plan al mismo socio a la vez | Bloqueo por socio: `pg_advisory_xact_lock(0, idSocio)` | `PlanActualRepository.bloquearSocio` |

Los tres bloqueos duran **hasta que termina la transacción**. Después se liberan solos.

## 2.8 El reloj

Todos los servicios piden la hora con `LocalDateTime.now(reloj)`, donde `reloj` es un bean `Clock` en la zona horaria de Argentina. Hay dos motivos:

1. El servidor podría estar en otra zona horaria, y para el club "hoy" es en Argentina.
2. En las pruebas se reemplaza por un reloj que se puede mover a mano. Así se prueba qué pasa "media hora antes de la clase" sin esperar media hora (capítulo 10).
