package com.clubpadel.padel.reservas.web;

import com.clubpadel.padel.agenda.AgendaService;
import com.clubpadel.padel.cobros.CobroService;
import com.clubpadel.padel.compartido.ReglaNegocioException;
import com.clubpadel.padel.planes.PasesService;
import com.clubpadel.padel.reservas.ClaseParaReservar;
import com.clubpadel.padel.reservas.EstadoReserva;
import com.clubpadel.padel.reservas.ReservaDatos;
import com.clubpadel.padel.reservas.ReservaService;
import com.clubpadel.padel.socios.SocioDatos;
import com.clubpadel.padel.socios.SocioService;
import com.clubpadel.padel.usuarios.UsuarioService;
import java.security.Principal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.stream.Collectors;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

/** La pantalla del socio (pensada para el celular): su plan, sus reservas y las clases para reservar. */
@Controller
@RequestMapping("/socio")
class SocioController {

    static final int DIAS_A_MOSTRAR = 7;

    private final ReservaService reservaService;
    private final PasesService pasesService;
    private final CobroService cobroService;
    private final SocioService socioService;
    private final UsuarioService usuarioService;
    private final AgendaService agendaService;

    SocioController(ReservaService reservaService, PasesService pasesService, CobroService cobroService,
                    SocioService socioService, UsuarioService usuarioService, AgendaService agendaService) {
        this.reservaService = reservaService;
        this.pasesService = pasesService;
        this.cobroService = cobroService;
        this.socioService = socioService;
        this.usuarioService = usuarioService;
        this.agendaService = agendaService;
    }

    @GetMapping
    String inicio(Principal principal, Model model) {
        SocioDatos socio = socioLogueado(principal);
        LocalDate hoy = agendaService.hoy();
        // TreeMap ordena las clases por fecha para mostrarlas agrupadas por día.
        List<ClaseParaReservar> clases = reservaService.clasesDisponibles(socio.idSocio(), DIAS_A_MOSTRAR);
        Map<LocalDate, List<ClaseParaReservar>> clasesPorDia = clases.stream()
                .collect(Collectors.groupingBy(c -> c.clase().fecha(), TreeMap::new, Collectors.toList()));
        // Los profesores que dan clase en estos días, ordenados por nombre: para el filtro.
        Map<Long, String> profesores = clases.stream()
                .filter(c -> c.clase().tieneProfesor())                 // las clases sin profesor no van al filtro
                .collect(Collectors.toMap(c -> c.clase().idProfesor(), c -> c.clase().profesor(), (x, y) -> x));
        model.addAttribute("profesores", profesores.entrySet().stream()
                .sorted(Map.Entry.comparingByValue()).toList());

        model.addAttribute("socio", socio);
        model.addAttribute("plan", pasesService.planVigente(socio.idSocio(), hoy).orElse(null));
        model.addAttribute("cuotas", cobroService.cuotasPendientes(socio.idSocio()));
        model.addAttribute("cuotaVencida", cobroService.tieneCuotaVencida(socio.idSocio()));
        // Las reservas de hoy en adelante, en tres grupos para no mezclar las canceladas con las que valen
        List<ReservaDatos> desdeHoy = reservaService.proximas(socio.idSocio());
        model.addAttribute("deHoy", desdeHoy.stream()
                .filter(r -> r.fechaClase().equals(hoy) && r.estado() != EstadoReserva.CANCELADA).toList());
        model.addAttribute("proximas", desdeHoy.stream()
                .filter(r -> r.fechaClase().isAfter(hoy) && r.estado() != EstadoReserva.CANCELADA).toList());
        model.addAttribute("canceladas", desdeHoy.stream()
                .filter(r -> r.estado() == EstadoReserva.CANCELADA).toList());
        model.addAttribute("historial", reservaService.historial(socio.idSocio(), 10));
        model.addAttribute("clasesPorDia", clasesPorDia);
        return "reservas/socio";
    }

    @PostMapping("/reservar")
    String reservar(@RequestParam Long idAgenda,
                    @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fecha,
                    Principal principal, RedirectAttributes flash) {
        try {
            reservaService.reservar(socioLogueado(principal).idSocio(), idAgenda, fecha);
            flash.addFlashAttribute("mensaje", "¡Reserva hecha! Se descontó 1 pase.");
        } catch (ReglaNegocioException e) {
            flash.addFlashAttribute("error", e.getMessage());
        }
        return "redirect:/socio";
    }

    @PostMapping("/cancelar")
    String cancelar(@RequestParam Long idReserva, Principal principal, RedirectAttributes flash) {
        try {
            boolean devuelto = reservaService.cancelar(socioLogueado(principal).idSocio(), idReserva);
            flash.addFlashAttribute("mensaje", devuelto
                    ? "Reserva cancelada. Se te devolvió el pase."
                    : "Reserva cancelada fuera de término: el pase no se devuelve.");
        } catch (ReglaNegocioException e) {
            flash.addFlashAttribute("error", e.getMessage());
        }
        return "redirect:/socio";
    }

    private SocioDatos socioLogueado(Principal principal) {
        Long idUsuario = usuarioService.idPorEmail(principal.getName()).orElseThrow();
        return socioService.porUsuario(idUsuario)
                .orElseThrow(() -> new IllegalStateException("La cuenta no corresponde a un socio."));
    }
}
