package com.clubpadel.padel.demo;

import com.clubpadel.padel.agenda.AgendaService;
import com.clubpadel.padel.agenda.DatosAgenda;
import com.clubpadel.padel.cobros.CobroService;
import com.clubpadel.padel.cobros.MedioPago;
import com.clubpadel.padel.compartido.TipoDni;
import com.clubpadel.padel.planes.PlanDatos;
import com.clubpadel.padel.planes.PlanService;
import com.clubpadel.padel.socios.CategoriaDatos;
import com.clubpadel.padel.socios.DatosSocio;
import com.clubpadel.padel.socios.SocioService;
import com.clubpadel.padel.usuarios.UsuarioService;
import java.time.DayOfWeek;
import java.time.LocalTime;
import java.util.Comparator;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

/**
 * Datos para las PRUEBAS DE CARGA (muchos usuarios a la vez). Solo corre si
 * CARGA_SOCIOS es mayor que 0. Crea:
 * - CARGA_SOCIOS socios: carga1@club.com, carga2@club.com… con la clave "carga12345"
 *   y un plan pagado, así todos pueden reservar;
 * - clases abiertas de cupo 20 todos los días (9, 13 y 19 h), sin profesor, para que haya lugar.
 * Si ya existen, no los vuelve a crear. NUNCA usar en el sistema de verdad.
 */
@Component
@Order(3)
class CargaMasiva implements ApplicationRunner {

    static final String CLAVE_CARGA = "carga12345";
    private static final Logger log = LoggerFactory.getLogger(CargaMasiva.class);

    private final int cantidad;
    private final String emailAdmin;
    private final UsuarioService usuarioService;
    private final SocioService socioService;
    private final PlanService planService;
    private final AgendaService agendaService;
    private final CobroService cobroService;

    CargaMasiva(@Value("${app.carga-socios:0}") int cantidad, @Value("${app.admin.email}") String emailAdmin,
                UsuarioService usuarioService, SocioService socioService, PlanService planService,
                AgendaService agendaService, CobroService cobroService) {
        this.cantidad = cantidad;
        this.emailAdmin = emailAdmin;
        this.usuarioService = usuarioService;
        this.socioService = socioService;
        this.planService = planService;
        this.agendaService = agendaService;
        this.cobroService = cobroService;
    }

    @Override
    public void run(ApplicationArguments args) {
        if (cantidad <= 0) {
            return;
        }
        Long idAdmin = usuarioService.idPorEmail(emailAdmin).orElse(null);
        PlanDatos plan = planService.activos().stream().max(Comparator.comparingInt(PlanDatos::cantidadPases)).orElse(null);
        if (idAdmin == null || plan == null) {
            log.warn("Carga masiva: hace falta el administrador y al menos un plan activo (DATOS_DEMO=true).");
            return;
        }
        crearClasesAbiertas();
        List<CategoriaDatos> categorias = socioService.categorias();
        int creados = 0;
        for (int i = 1; i <= cantidad; i++) {
            String email = "carga" + i + "@club.com";
            if (usuarioService.idPorEmail(email).isPresent()) {
                continue;
            }
            Long idSocio = socioService.crear(new DatosSocio(TipoDni.DNI, String.valueOf(60_000_000 + i), "Socio",
                    "Carga " + i, null, categorias.get(i % categorias.size()).idCategoria()), email, CLAVE_CARGA);
            cobroService.registrarCompra(idSocio, plan.codigoPlan(), 1, MedioPago.EFECTIVO, idAdmin);
            if (++creados % 100 == 0) {
                log.info("Carga masiva: {} socios creados…", creados);
            }
        }
        log.info("Carga masiva lista: {} socios nuevos (clave {}).", creados, CLAVE_CARGA);
    }

    private void crearClasesAbiertas() {
        boolean yaEstan = agendaService.listar().stream().anyMatch(a -> !a.tieneProfesor() && a.cupo() == 20);
        if (yaEstan) {
            return;
        }
        for (DayOfWeek dia : DayOfWeek.values()) {
            for (int hora : new int[] {9, 13, 19}) {
                agendaService.crear(new DatosAgenda(null, dia, LocalTime.of(hora, 0), LocalTime.of(hora + 1, 0), 20,
                        agendaService.hoy(), null));
            }
        }
    }
}
