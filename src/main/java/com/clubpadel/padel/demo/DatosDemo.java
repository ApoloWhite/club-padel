package com.clubpadel.padel.demo;

import com.clubpadel.padel.agenda.AgendaService;
import com.clubpadel.padel.agenda.DatosAgenda;
import com.clubpadel.padel.cobros.CobroService;
import com.clubpadel.padel.cobros.MedioPago;
import com.clubpadel.padel.compartido.TipoDni;
import com.clubpadel.padel.planes.DatosPlan;
import com.clubpadel.padel.planes.PlanService;
import com.clubpadel.padel.profesores.DatosProfesor;
import com.clubpadel.padel.profesores.ProfesorService;
import com.clubpadel.padel.reservas.ReservaService;
import com.clubpadel.padel.socios.CategoriaDatos;
import com.clubpadel.padel.socios.DatosSocio;
import com.clubpadel.padel.socios.SocioService;
import com.clubpadel.padel.usuarios.UsuarioService;
import java.math.BigDecimal;
import java.time.DayOfWeek;
import java.time.LocalTime;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/** Datos para probar: 2 profesores, 3 planes, horarios de clase, 3 socios, 2 cobros y 1 reserva. */
@Component
@Order(2)
class DatosDemo implements ApplicationRunner {

    static final String CLAVE_DEMO = "demo12345";
    private static final Logger log = LoggerFactory.getLogger(DatosDemo.class);

    private final boolean activado;
    private final String emailAdmin;
    private final UsuarioService usuarioService;
    private final SocioService socioService;
    private final ProfesorService profesorService;
    private final PlanService planService;
    private final AgendaService agendaService;
    private final CobroService cobroService;
    private final ReservaService reservaService;

    DatosDemo(@Value("${app.datos-demo}") boolean activado, @Value("${app.admin.email}") String emailAdmin,
              UsuarioService usuarioService, SocioService socioService, ProfesorService profesorService,
              PlanService planService, AgendaService agendaService, CobroService cobroService,
              ReservaService reservaService) {
        this.activado = activado;
        this.emailAdmin = emailAdmin;
        this.usuarioService = usuarioService;
        this.socioService = socioService;
        this.profesorService = profesorService;
        this.planService = planService;
        this.agendaService = agendaService;
        this.cobroService = cobroService;
        this.reservaService = reservaService;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        if (!activado || socioService.cantidad() > 0) {
            return;
        }
        Long idAdmin = usuarioService.idPorEmail(emailAdmin).orElse(null);
        if (idAdmin == null) {
            log.warn("No se cargan los datos de ejemplo: falta el administrador (ADMIN_EMAIL).");
            return;
        }
        var hoy = agendaService.hoy();

        // Profesores y sus horarios de trabajo
        Long lucia = profesorService.crear(new DatosProfesor(TipoDni.DNI, "25111222", "Lucía", "Gómez",
                "San Martín 123", "11 5555-0001"), "lucia@club.com", CLAVE_DEMO);
        Long martin = profesorService.crear(new DatosProfesor(TipoDni.DNI, "26222333", "Martín", "Ruiz",
                null, "11 5555-0002"), "martin@club.com", CLAVE_DEMO);
        for (DayOfWeek dia : DayOfWeek.values()) {
            if (dia == DayOfWeek.SUNDAY) {
                continue;
            }
            profesorService.agregarDisponibilidad(lucia, dia, LocalTime.of(8, 0), LocalTime.of(12, 0));
            if (dia != DayOfWeek.SATURDAY) {
                profesorService.agregarDisponibilidad(lucia, dia, LocalTime.of(17, 0), LocalTime.of(20, 0));
                profesorService.agregarDisponibilidad(martin, dia, LocalTime.of(17, 0), LocalTime.of(22, 0));
            }
        }

        // Planes que vende el club
        Long pack4 = planService.crear(new DatosPlan("Pack 4", "Ideal para 1 clase por semana",
                4, 30, 1, new BigDecimal("32000")));
        Long pack8 = planService.crear(new DatosPlan("Pack 8", "2 clases por semana",
                8, 45, 1, new BigDecimal("56000")));
        planService.crear(new DatosPlan("Pack 12", "3 clases por semana", 12, 60, 2, new BigDecimal("78000")));

        // Horarios de clase (se repiten todas las semanas desde hoy)
        for (DayOfWeek dia : new DayOfWeek[] {DayOfWeek.MONDAY, DayOfWeek.WEDNESDAY, DayOfWeek.FRIDAY}) {
            agendaService.crear(new DatosAgenda(lucia, dia, LocalTime.of(18, 0), LocalTime.of(19, 30), 4, hoy, null));
        }
        for (DayOfWeek dia : new DayOfWeek[] {DayOfWeek.TUESDAY, DayOfWeek.THURSDAY, DayOfWeek.SATURDAY}) {
            agendaService.crear(new DatosAgenda(lucia, dia, LocalTime.of(9, 0), LocalTime.of(10, 30), 4, hoy, null));
        }
        for (DayOfWeek dia : new DayOfWeek[] {DayOfWeek.MONDAY, DayOfWeek.TUESDAY, DayOfWeek.WEDNESDAY,
                DayOfWeek.THURSDAY, DayOfWeek.FRIDAY}) {
            agendaService.crear(new DatosAgenda(martin, dia, LocalTime.of(20, 0), LocalTime.of(21, 30), 4, hoy, null));
        }

        // Socios
        Long ana = socioService.crear(new DatosSocio(TipoDni.DNI, "30111222", "Ana", "Pérez", "11 4444-0001",
                categoria("Cuarta")), "ana@club.com", CLAVE_DEMO);
        Long juan = socioService.crear(new DatosSocio(TipoDni.DNI, "31222333", "Juan", "Díaz", "11 4444-0002",
                categoria("Sexta")), "juan@club.com", CLAVE_DEMO);
        socioService.crear(new DatosSocio(TipoDni.DNI, "32333444", "Sofía", "López", null,
                categoria("Principiante")), "sofia@club.com", CLAVE_DEMO);

        // Cobros: Ana compra el Pack 8 al contado; Juan el Pack 4 en 2 cuotas. Sofía no tiene plan.
        cobroService.registrarCompra(ana, pack8, 1, MedioPago.EFECTIVO, idAdmin);
        cobroService.registrarCompra(juan, pack4, 2, MedioPago.TRANSFERENCIA, idAdmin);

        // Ana reserva la primera clase disponible
        reservaService.clasesDisponibles(ana, 7).stream().findFirst()
                .ifPresent(c -> reservaService.reservar(ana, c.clase().idAgenda(), c.clase().fecha()));

        log.info("Datos de ejemplo cargados. Usuarios: lucia@club.com, martin@club.com, ana@club.com, "
                + "juan@club.com, sofia@club.com (clave {})", CLAVE_DEMO);
    }

    private Long categoria(String nombre) {
        return socioService.categorias().stream()
                .filter(c -> c.nombre().equals(nombre))
                .map(CategoriaDatos::idCategoria)
                .findFirst().orElseThrow();
    }
}
