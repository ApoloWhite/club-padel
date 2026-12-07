package com.clubpadel.padel.reservas;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.clubpadel.padel.RelojDePrueba;
import com.clubpadel.padel.agenda.AgendaService;
import com.clubpadel.padel.agenda.DatosAgenda;
import com.clubpadel.padel.cobros.CobroService;
import com.clubpadel.padel.cobros.MedioPago;
import com.clubpadel.padel.compartido.ReglaNegocioException;
import com.clubpadel.padel.compartido.TipoDni;
import com.clubpadel.padel.planes.DatosPlan;
import com.clubpadel.padel.planes.PasesService;
import com.clubpadel.padel.planes.PlanService;
import com.clubpadel.padel.profesores.DatosProfesor;
import com.clubpadel.padel.profesores.ProfesorService;
import com.clubpadel.padel.socios.DatosSocio;
import com.clubpadel.padel.socios.SocioService;
import com.clubpadel.padel.usuarios.Rol;
import com.clubpadel.padel.usuarios.UsuarioService;
import java.math.BigDecimal;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneId;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.testcontainers.postgresql.PostgreSQLContainer;

/**
 * Prueba de punta a punta contra un PostgreSQL de verdad (lo levanta Testcontainers
 * con Docker). Recorre la historia completa: vender un plan, reservar, cancelar,
 * ingresar en la cancha, ausentes automáticos, cuotas vencidas y anulación.
 */
@SpringBootTest(properties = {"DB_PASSWORD=prueba", "app.tareas-automaticas=false", "app.datos-demo=false"})
class FlujoCompletoTest {

    // El lunes 7/12/2026 a las 10:00. La clase de los lunes es a las 18:00.
    static final LocalDate LUNES = LocalDate.of(2026, 12, 7);
    static final RelojDePrueba RELOJ = new RelojDePrueba(ZoneId.of("America/Argentina/Buenos_Aires"),
            LUNES.atTime(10, 0));

    @TestConfiguration(proxyBeanMethods = false)
    static class Configuracion {
        @Bean
        @ServiceConnection
        PostgreSQLContainer postgres() {
            return new PostgreSQLContainer("postgres:17");
        }

        @Bean
        @Primary
        RelojDePrueba relojDePrueba() {
            return RELOJ;
        }
    }

    @Autowired UsuarioService usuarioService;
    @Autowired SocioService socioService;
    @Autowired ProfesorService profesorService;
    @Autowired PlanService planService;
    @Autowired PasesService pasesService;
    @Autowired AgendaService agendaService;
    @Autowired CobroService cobroService;
    @Autowired ReservaService reservaService;

    static int contador = 0;
    Long idAdmin;
    Long idAgenda;
    Long codigoPlan;
    Long idProfesor;

    @BeforeEach
    void prepararClub() {
        contador++;
        RELOJ.poner(LUNES.atTime(10, 0));
        idAdmin = usuarioService.crear("admin" + contador + "@prueba.com", "clave12345", Rol.ADMIN);
        idProfesor = profesorService.crear(new DatosProfesor(TipoDni.DNI, "2000000" + contador, "Lucía",
                "Gómez", null, null), "profe" + contador + "@prueba.com", "clave12345");
        profesorService.agregarDisponibilidad(idProfesor, DayOfWeek.MONDAY, LocalTime.of(8, 0), LocalTime.of(23, 0));
        // Cada prueba usa un horario distinto para no chocar con las anteriores
        LocalTime inicio = LocalTime.of(8 + contador * 2, 0);
        idAgenda = agendaService.crear(new DatosAgenda(idProfesor, DayOfWeek.MONDAY, inicio, inicio.plusHours(1),
                2, LUNES, null));
        codigoPlan = planService.crear(new DatosPlan("Pack 4", null, 4, 30, 2, new BigDecimal("32000")));
    }

    Long nuevoSocio(String dni) {
        return socioService.crear(new DatosSocio(TipoDni.DNI, dni, "Ana", "Pérez", null),
                "socio" + dni + "@prueba.com", "clave12345");
    }

    LocalDateTime inicioClase() {
        return LUNES.atTime(agendaService.porIds(java.util.List.of(idAgenda)).get(idAgenda).horaInicio());
    }

    int pasesDe(Long idSocio) {
        return pasesService.planVigente(idSocio, LUNES).map(p -> p.pasesRestantes()).orElse(0);
    }

    @Test
    void reservarCancelarIngresarYAusente() {
        RELOJ.poner(LUNES.atTime(6, 0));
        Long ana = nuevoSocio("30000001");

        // Sin plan no puede reservar
        assertThatThrownBy(() -> reservaService.reservar(ana, idAgenda, LUNES))
                .isInstanceOf(ReglaNegocioException.class);

        // Compra el plan: tiene 4 pases. No puede comprar otro mientras esté vigente.
        cobroService.registrarCompra(ana, codigoPlan, 1, MedioPago.EFECTIVO, idAdmin);
        assertThat(pasesDe(ana)).isEqualTo(4);
        assertThatThrownBy(() -> cobroService.registrarCompra(ana, codigoPlan, 1, MedioPago.EFECTIVO, idAdmin))
                .isInstanceOf(ReglaNegocioException.class);

        // Reserva: se descuenta 1 pase. No se puede anotar dos veces.
        Long r1 = reservaService.reservar(ana, idAgenda, LUNES);
        assertThat(pasesDe(ana)).isEqualTo(3);
        assertThatThrownBy(() -> reservaService.reservar(ana, idAgenda, LUNES))
                .hasMessageContaining("Ya estás anotado");

        // Cancela con tiempo (el plan pide 2 h): se devuelve el pase
        assertThat(reservaService.cancelar(ana, r1)).isTrue();
        assertThat(pasesDe(ana)).isEqualTo(4);

        // Vuelve a reservar (el índice único ignora las canceladas) y cancela tarde: pierde el pase
        Long r2 = reservaService.reservar(ana, idAgenda, LUNES);
        RELOJ.poner(inicioClase().minusMinutes(30));
        assertThat(reservaService.cancelar(ana, r2)).isFalse();
        assertThat(pasesDe(ana)).isEqualTo(3);

        // Otra socia no puede cancelar reservas ajenas
        Long sofia = nuevoSocio("30000002");
        cobroService.registrarCompra(sofia, codigoPlan, 1, MedioPago.EFECTIVO, idAdmin);
        Long r3 = reservaService.reservar(sofia, idAgenda, LUNES);
        assertThatThrownBy(() -> reservaService.cancelar(ana, r3)).hasMessageContaining("no es tuya");

        // Ana vuelve a reservar e ingresa su DNI en la cancha antes de que empiece
        reservaService.reservar(ana, idAgenda, LUNES);
        ResultadoIngreso ingreso = reservaService.registrarIngreso("30000001");
        assertThat(ingreso.ok()).isTrue();
        assertThat(reservaService.registrarIngreso("99999999").ok()).isFalse();

        // Empieza la clase: Sofía no ingresó, queda AUSENTE
        RELOJ.poner(inicioClase().plusMinutes(1));
        reservaService.marcarAusentes();
        var anotados = reservaService.clasesConAnotados(LUNES, null).stream()
                .filter(c -> c.clase().idAgenda().equals(idAgenda)).findFirst().orElseThrow().anotados();
        assertThat(anotados).extracting(ClaseConAnotados.Anotado::estado)
                .containsExactlyInAnyOrder(EstadoReserva.PRESENTE, EstadoReserva.AUSENTE);
    }

    @Test
    void cupoCompleto() {
        RELOJ.poner(LUNES.atTime(6, 0));
        for (String dni : new String[] {"31000001", "31000002"}) {
            Long id = nuevoSocio(dni);
            cobroService.registrarCompra(id, codigoPlan, 1, MedioPago.EFECTIVO, idAdmin);
            reservaService.reservar(id, idAgenda, LUNES);
        }
        Long tercero = nuevoSocio("31000003");
        cobroService.registrarCompra(tercero, codigoPlan, 1, MedioPago.EFECTIVO, idAdmin);
        assertThatThrownBy(() -> reservaService.reservar(tercero, idAgenda, LUNES))
                .hasMessageContaining("completa");
        assertThat(pasesDe(tercero)).isEqualTo(4);   // no se le descontó nada
    }

    @Test
    void cuotaVencidaBloqueaYAnularCobroCancelaReservas() {
        RELOJ.poner(LUNES.atTime(6, 0));
        Long juan = nuevoSocio("32000001");
        Long codigoCobro = cobroService.registrarCompra(juan, codigoPlan, 2, MedioPago.TRANSFERENCIA, idAdmin);
        Long reserva = reservaService.reservar(juan, idAgenda, LUNES);

        // Anular el cobro anula el plan y cancela la reserva pendiente
        cobroService.anular(codigoCobro);
        assertThat(pasesService.planVigente(juan, LUNES)).isEmpty();
        assertThat(reservaService.proximas(juan)).extracting(ReservaDatos::estado)
                .containsExactly(EstadoReserva.CANCELADA);
        assertThat(reserva).isNotNull();

        // Compra de nuevo en 2 cuotas; a los 31 días la segunda está vencida y no puede reservar
        cobroService.registrarCompra(juan, codigoPlan, 2, MedioPago.EFECTIVO, idAdmin);
        RELOJ.poner(LUNES.plusDays(31).atTime(6, 0));
        assertThat(cobroService.tieneCuotaVencida(juan)).isTrue();
        assertThatThrownBy(() -> reservaService.reservar(juan, idAgenda, LUNES.plusDays(35)))
                .hasMessageContaining("cuota vencida");
    }

    @Test
    void claseSinProfesorSeReservaYSeAsignaDespues() {
        RELOJ.poner(LUNES.atTime(6, 0));
        // Se crea sin profesor: no se controla disponibilidad ni superposición
        Long sinProfe = agendaService.crear(new DatosAgenda(null, DayOfWeek.MONDAY, LocalTime.of(22, 0),
                LocalTime.of(23, 0), 4, LUNES, null));
        var clase = agendaService.clase(sinProfe, LUNES).orElseThrow();
        assertThat(clase.tieneProfesor()).isFalse();
        assertThat(clase.profesor()).isEqualTo(AgendaService.SIN_PROFESOR);

        // Los socios la pueden reservar igual
        Long ana = nuevoSocio("40000001");
        cobroService.registrarCompra(ana, codigoPlan, 1, MedioPago.EFECTIVO, idAdmin);
        reservaService.reservar(ana, sinProfe, LUNES);
        assertThat(reservaService.clasesConAnotados(LUNES, idProfesor))   // filtrar por profesor no falla
                .noneMatch(c -> c.clase().idAgenda().equals(sinProfe));

        // Asignar a alguien fuera de su horario de trabajo: no se puede
        Long temprano = agendaService.crear(new DatosAgenda(null, DayOfWeek.MONDAY, LocalTime.of(6, 0),
                LocalTime.of(7, 0), 4, LUNES, null));
        assertThatThrownBy(() -> agendaService.asignarProfesor(temprano, idProfesor))
                .hasMessageContaining("disponibilidad");

        // Asignarlo bien: ahora aparece en sus clases
        agendaService.asignarProfesor(sinProfe, idProfesor);
        assertThat(reservaService.clasesConAnotados(LUNES, idProfesor))
                .anyMatch(c -> c.clase().idAgenda().equals(sinProfe) && c.ocupados() == 1);
        assertThatThrownBy(() -> agendaService.asignarProfesor(sinProfe, idProfesor))
                .hasMessageContaining("ya tiene profesor");
    }

    @Test
    void crearEnVariosDiasEsTodoONada() {
        // El profesor trabaja solo los lunes: el martes falla y entonces tampoco se crea el lunes
        var lunes = new DatosAgenda(idProfesor, DayOfWeek.MONDAY, LocalTime.of(21, 0), LocalTime.of(21, 30), 4, LUNES, null);
        var martes = new DatosAgenda(idProfesor, DayOfWeek.TUESDAY, LocalTime.of(21, 0), LocalTime.of(21, 30), 4, LUNES, null);
        assertThatThrownBy(() -> agendaService.crearVarios(java.util.List.of(lunes, martes)))
                .hasMessageStartingWith("Martes:");
        assertThat(agendaService.listar())
                .noneMatch(a -> idProfesor.equals(a.idProfesor()) && a.horaInicio().equals(LocalTime.of(21, 0)));

        // Solo el lunes: se crea
        assertThat(agendaService.crearVarios(java.util.List.of(lunes))).hasSize(1);
    }

    @Test
    void editarUnHorarioCuidaALosAnotados() {
        RELOJ.poner(LUNES.atTime(6, 0));
        var lunes7 = new DatosAgenda(null, DayOfWeek.MONDAY, LocalTime.of(7, 0), LocalTime.of(8, 0), 4, LUNES, null);
        Long clase = agendaService.crear(lunes7);

        // Sin anotados se puede cambiar todo, hasta el día
        assertThat(agendaService.editar(clase, new DatosAgenda(null, DayOfWeek.TUESDAY, LocalTime.of(7, 0),
                LocalTime.of(8, 30), 4, LUNES, null))).isZero();
        agendaService.editar(clase, lunes7);

        // Se anotan dos socios en la clase del lunes
        for (String dni : new String[] {"50000001", "50000002"}) {
            Long socio = nuevoSocio(dni);
            cobroService.registrarCompra(socio, codigoPlan, 1, MedioPago.EFECTIVO, idAdmin);
            reservaService.reservar(socio, clase, LUNES);
        }

        // Con anotados: ni otro día, ni menos cupo que los anotados, ni dejarlos fuera de las fechas
        assertThatThrownBy(() -> agendaService.editar(clase, new DatosAgenda(null, DayOfWeek.TUESDAY,
                LocalTime.of(7, 0), LocalTime.of(8, 0), 4, LUNES, null))).hasMessageContaining("no se puede cambiar el día");
        assertThatThrownBy(() -> agendaService.editar(clase, new DatosAgenda(null, DayOfWeek.MONDAY,
                LocalTime.of(7, 0), LocalTime.of(8, 0), 1, LUNES, null))).hasMessageContaining("no puede ser menor que 2");
        assertThatThrownBy(() -> agendaService.editar(clase, new DatosAgenda(null, DayOfWeek.MONDAY,
                LocalTime.of(7, 0), LocalTime.of(8, 0), 4, LUNES.plusDays(7), null))).hasMessageContaining("fuera de las fechas");

        // La hora sí se puede cambiar: los dos mantienen su lugar
        assertThat(agendaService.editar(clase, new DatosAgenda(null, DayOfWeek.MONDAY, LocalTime.of(7, 30),
                LocalTime.of(8, 30), 3, LUNES, null))).isEqualTo(2);
        assertThat(agendaService.porId(clase).orElseThrow().horaInicio()).isEqualTo(LocalTime.of(7, 30));
        assertThat(reservaService.clasesConAnotados(LUNES, null))
                .anyMatch(c -> c.clase().idAgenda().equals(clase) && c.ocupados() == 2);

        // Un profesor fuera de su horario de trabajo (8 a 23): se rechaza y NO queda nada a medias
        assertThatThrownBy(() -> agendaService.editar(clase, new DatosAgenda(idProfesor, DayOfWeek.MONDAY,
                LocalTime.of(7, 30), LocalTime.of(8, 30), 3, LUNES, null))).hasMessageContaining("disponibilidad");
        assertThat(agendaService.porId(clase).orElseThrow().tieneProfesor()).isFalse();
    }
}
