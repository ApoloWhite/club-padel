# 10. Las pruebas

```bash
./mvnw verify          # todas (necesita Docker prendido)
./mvnw test -Dtest=CobroTest          # una clase
./mvnw test -Dtest=CobroTest#noSeAceptanMasDe12Cuotas   # un solo método
```

Hay 13 pruebas en 4 clases, de tres tipos:

| Tipo | Clases | Qué prueban | Velocidad |
|---|---|---|---|
| Unitarias | `PlanActualTest`, `CobroTest` | Una clase sola, sin Spring ni base | Milisegundos |
| Arquitectura | `ModularidadTest` | Que los módulos respeten sus límites | 1–2 s |
| Integración | `FlujoCompletoTest` | El sistema completo contra un PostgreSQL real | 10–30 s |

Maven solo ejecuta las clases cuyo nombre **termina en `Test`**. Si la llamás `FlujoCompletoIT`, no corre sin configuración extra.

Las pruebas se ubican en `src/test/java`, **en el mismo paquete** que lo que prueban. `CobroTest` está en `cobros.internal`, y por eso puede usar cosas que son visibles solo dentro del paquete.

## 10.1 Anatomía de una prueba unitaria: `CobroTest`

```java
class CobroTest {

    private static final LocalDateTime AHORA = LocalDateTime.of(2026, 12, 7, 10, 0);   // fecha fija

    private Cobro cobro(String total, int cuotas) {             // ayuda para no repetir el constructor
        return new Cobro(1L, 1L, 1L, 1L, AHORA, "Pack 4", new BigDecimal(total), cuotas);
    }

    @Test                                                        // esto es una prueba
    void losCentavosQueSobranVanALaUltimaCuota() {               // el nombre dice QUÉ se espera
        Cobro c = cobro("100", 3);                               // PREPARAR
        assertThat(c.getPagos()).extracting(Pago::getMonto)     // VERIFICAR
                .containsExactly(new BigDecimal("33.33"), new BigDecimal("33.33"), new BigDecimal("33.34"));
    }
```
Toda prueba sigue el esquema **Preparar → Actuar → Verificar**.

- `assertThat(...)` es de **AssertJ**. Se lee casi como una frase: "afirmo que los montos de los pagos contienen exactamente 33.33, 33.33 y 33.34".
- `new BigDecimal("33.33")` se crea desde **texto**, no desde `33.33`. Un `double` 33.33 en realidad vale 33.3299999…

```java
@Test
void elSaldoBajaAlPagarYNoSePagaDosVeces() {
    Cobro c = cobro("1000", 2);
    assertThat(c.getSaldo()).isEqualByComparingTo("1000");   // compara el VALOR (1000 == 1000.00)
    c.getPagos().getFirst().pagar(MedioPago.EFECTIVO, 1L, AHORA);
    assertThat(c.getSaldo()).isEqualByComparingTo("500");
    assertThatThrownBy(() -> c.getPagos().getFirst().pagar(MedioPago.EFECTIVO, 1L, AHORA))
            .isInstanceOf(ReglaNegocioException.class);       // pagar dos veces TIENE que fallar
}
```
- Con `BigDecimal`, `equals` considera distintos `1000` y `1000.00`, por la escala. Por eso se usa `isEqualByComparingTo`.
- `assertThatThrownBy(() -> ...)` verifica que el código **lance** una excepción. Probar que lo prohibido falle es tan importante como probar que lo permitido funcione.

`PlanActualTest` hace lo mismo con los pases: copia de pases, vencimiento, usar y devolver, y no usar sin pases ni con el plan anulado.

## 10.2 La prueba de arquitectura: `ModularidadTest`

```java
private final ApplicationModules modulos = ApplicationModules.of(PadelApplication.class);

@Test
void losModulosRespetanSusLimites() {
    modulos.verify();
}

@Test
void generarDocumentacionDeModulos() {
    new Documenter(modulos).writeModulesAsPlantUml().writeIndividualModulesAsPlantUml();
}
```
- `ApplicationModules.of(...)` analiza el código compilado y detecta los módulos.
- `verify()` falla si hay ciclos o si un módulo usa algo interno de otro.

Probá romperlo a propósito para verlo:
1. Agregá en `ReservaService` un `import com.clubpadel.padel.planes.internal.PlanActual;` y usalo en cualquier lado.
2. Corré `./mvnw test -Dtest=ModularidadTest`.
3. Leé el mensaje que explica la violación, y deshacé el cambio.

La segunda prueba deja diagramas de los módulos en `target/spring-modulith-docs/`, en formato PlantUML (`.puml`). Se pueden ver con la extensión PlantUML de tu editor.

## 10.3 La prueba de punta a punta: `FlujoCompletoTest`

```java
@SpringBootTest(properties = {"DB_PASSWORD=prueba", "app.tareas-automaticas=false", "app.datos-demo=false"})
class FlujoCompletoTest {
```
`@SpringBootTest` arranca **el sistema entero**: todos los beans, Flyway y Hibernate. Las `properties` pisan la configuración:
- se apaga la tarea automática, para que no cambie datos en medio de la prueba;
- se apagan los datos demo.

```java
    static final LocalDate LUNES = LocalDate.of(2026, 12, 7);
    static final RelojDePrueba RELOJ = new RelojDePrueba(ZoneId.of("America/Argentina/Buenos_Aires"), LUNES.atTime(10, 0));

    @TestConfiguration(proxyBeanMethods = false)
    static class Configuracion {
        @Bean
        @ServiceConnection                                 // Spring toma de acá la URL, usuario y clave
        PostgreSQLContainer postgres() {
            return new PostgreSQLContainer("postgres:17"); // Testcontainers levanta un PostgreSQL en Docker
        }

        @Bean
        @Primary                                           // entre dos Clock, usar ESTE
        RelojDePrueba relojDePrueba() { return RELOJ; }
    }
```
- **Testcontainers** crea un PostgreSQL nuevo y vacío para las pruebas y lo destruye al terminar. Se prueba contra la **misma base** que en producción, con los mismos `CHECK`, índices parciales y `pg_advisory_xact_lock`. Una base en memoria como H2 no tiene todo eso.
- `@ServiceConnection` conecta Spring a ese contenedor, sin configurar URL a mano.
- **`RelojDePrueba`** es un `Clock` que se puede mover:
  ```java
  public void poner(LocalDateTime cuando) { this.instante = cuando.atZone(zona).toInstant(); }
  @Override public Instant instant() { return instante; }   // todo el sistema "vive" en esta hora
  ```
  Como todos los servicios usan el `Clock` inyectado (capítulo 2.8), la prueba puede decir "ahora son las 17:30" y el sistema se lo cree.

```java
@BeforeEach                       // corre antes de CADA @Test
void prepararClub() {
    contador++;
    RELOJ.poner(LUNES.atTime(10, 0));
    idAdmin = usuarioService.crear("admin" + contador + "@prueba.com", ...);   // emails distintos en cada prueba
    ...
    LocalTime inicio = LocalTime.of(8 + contador * 2, 0);   // cada prueba usa otro horario de clase
```
Las tres pruebas comparten la misma base. Por eso cada una crea datos con nombres y horarios propios, y no se pisan.

### La historia que cuenta `reservarCancelarIngresarYAusente`

| Paso | Qué se verifica |
|---|---|
| Ana, sin plan, intenta reservar | Lanza `ReglaNegocioException` |
| Compra un Pack 4 | Tiene 4 pases. Una segunda compra se rechaza (un solo plan vigente) |
| Reserva | Le quedan 3. Reservar de nuevo dice "Ya estás anotado" |
| Cancela a las 6:00 (la clase es más tarde y el límite es 2 h) | Devuelve `true` y vuelve a 4 pases |
| Reserva otra vez; el reloj pasa a 30 min antes; cancela | Devuelve `false` y queda con 3: perdió el pase. Que pueda re-reservar comprueba el **índice parcial** |
| Sofía intenta cancelar la reserva de Ana | "no es tuya" (control de pertenencia) |
| Ana reserva y escribe su DNI en la cancha | `ok() == true`. Un DNI inexistente da `false` |
| El reloj pasa a 1 min después del inicio y corre `marcarAusentes()` | Ana PRESENTE, Sofía AUSENTE |

Las otras dos pruebas:
- `cupoCompleto`: con cupo 2, el tercero recibe "completa" y no pierde ningún pase.
- `cuotaVencidaBloqueaYAnularCobroCancelaReservas`:
  - anular el cobro cancela la reserva por el evento;
  - 31 días después, la segunda cuota vence y bloquea las reservas.

## 10.4 Cómo escribir tus propias pruebas

1. Pensá la regla en una frase: "si el socio cancela a tiempo, recupera el pase".
2. El nombre del método es esa frase: `cancelarATiempoDevuelveElPase()`.
3. Preparar → actuar → verificar.
4. Probá **también el caso que tiene que fallar**.
5. Si la regla vive en una entidad (`PlanActual`, `Cobro`), hacé una prueba unitaria. Si involucra varios módulos o la base, agregala a `FlujoCompletoTest`.
6. Antes de dar algo por terminado: `./mvnw verify` en verde.
