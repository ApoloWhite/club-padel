package com.clubpadel.padel.reservas.web;

import com.clubpadel.padel.agenda.AgendaService;
import com.clubpadel.padel.profesores.ProfesorDatos;
import com.clubpadel.padel.profesores.ProfesorService;
import com.clubpadel.padel.reservas.ClaseConAnotados;
import com.clubpadel.padel.reservas.EstadoReserva;
import com.clubpadel.padel.reservas.ReservaService;
import com.clubpadel.padel.usuarios.UsuarioService;
import java.time.LocalDate;
import java.util.List;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;

/** Las clases de un día con sus anotados. El profesor ve solo las suyas; el admin, todas. */
@Controller
@RequestMapping("/clases")
class ClasesController {

    private final ReservaService reservaService;
    private final AgendaService agendaService;
    private final ProfesorService profesorService;
    private final UsuarioService usuarioService;

    ClasesController(ReservaService reservaService, AgendaService agendaService, ProfesorService profesorService,
                     UsuarioService usuarioService) {
        this.reservaService = reservaService;
        this.agendaService = agendaService;
        this.profesorService = profesorService;
        this.usuarioService = usuarioService;
    }

    @GetMapping
    String clasesDelDia(@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fecha,
                        @RequestParam(required = false) Long profesor,
                        Authentication autenticacion, Model model) {
        LocalDate dia = (fecha != null) ? fecha : agendaService.hoy();
        Long idProfesor = profesor;           // el admin puede filtrar por profesor; null = todos
        boolean esProfesor = autenticacion.getAuthorities().stream()
                .anyMatch(a -> a.getAuthority().equals("ROLE_PROFESOR"));
        if (esProfesor) {
            Long idUsuario = usuarioService.idPorEmail(autenticacion.getName()).orElseThrow();
            idProfesor = profesorService.porUsuario(idUsuario).map(ProfesorDatos::idProfesor).orElseThrow();
        }
        if (!esProfesor) {
            model.addAttribute("profesores", profesorService.listar());
        }
        model.addAttribute("esProfesor", esProfesor);
        model.addAttribute("idProfesor", idProfesor);
        model.addAttribute("hoy", agendaService.hoy());
        model.addAttribute("fecha", dia);
        List<ClaseConAnotados> clases = reservaService.clasesConAnotados(dia, idProfesor);
        model.addAttribute("clases", clases);
        // Totales del día para los indicadores de arriba
        model.addAttribute("totalAnotados", clases.stream().mapToLong(ClaseConAnotados::ocupados).sum());
        model.addAttribute("totalLugares", clases.stream().mapToInt(c -> c.clase().cupo()).sum());
        model.addAttribute("totalPresentes", clases.stream().flatMap(c -> c.anotados().stream())
                .filter(a -> a.estado() == EstadoReserva.PRESENTE).count());
        return "reservas/clases";
    }
}
