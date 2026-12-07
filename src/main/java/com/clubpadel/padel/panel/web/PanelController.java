package com.clubpadel.padel.panel.web;

import com.clubpadel.padel.agenda.AgendaService;
import com.clubpadel.padel.cobros.CobroService;
import com.clubpadel.padel.cobros.CuotaDatos;
import com.clubpadel.padel.reservas.ClaseConAnotados;
import com.clubpadel.padel.reservas.EstadoReserva;
import com.clubpadel.padel.reservas.ReservaService;
import com.clubpadel.padel.socios.SocioService;
import java.time.LocalDate;
import java.util.List;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

/** El inicio del administrador: lo que pasa hoy en el club, de un vistazo. */
@Controller
class PanelController {

    private final SocioService socioService;
    private final CobroService cobroService;
    private final ReservaService reservaService;
    private final AgendaService agendaService;

    PanelController(SocioService socioService, CobroService cobroService, ReservaService reservaService,
                    AgendaService agendaService) {
        this.socioService = socioService;
        this.cobroService = cobroService;
        this.reservaService = reservaService;
        this.agendaService = agendaService;
    }

    @GetMapping("/admin")
    String inicio(Model model) {
        LocalDate hoy = agendaService.hoy();
        List<ClaseConAnotados> clasesHoy = reservaService.clasesConAnotados(hoy, null);
        List<CuotaDatos> vencidas = cobroService.cuotasVencidas();

        // Se cuentan los anotados y los presentes de todas las clases de hoy.
        long anotados = clasesHoy.stream().mapToLong(ClaseConAnotados::ocupados).sum();
        long presentes = clasesHoy.stream().flatMap(c -> c.anotados().stream())
                .filter(a -> a.estado() == EstadoReserva.PRESENTE).count();

        model.addAttribute("hoy", hoy);
        model.addAttribute("sociosActivos", socioService.buscar(null).stream().filter(s -> s.activo()).count());
        model.addAttribute("clasesHoy", clasesHoy);
        model.addAttribute("anotadosHoy", anotados);
        model.addAttribute("presentesHoy", presentes);
        model.addAttribute("cobradoMes", cobroService.cobradoEsteMes());
        model.addAttribute("vencidas", vencidas);
        model.addAttribute("nombres", socioService.nombres(vencidas.stream().map(CuotaDatos::idSocio).toList()));
        return "panel/inicio";
    }
}
