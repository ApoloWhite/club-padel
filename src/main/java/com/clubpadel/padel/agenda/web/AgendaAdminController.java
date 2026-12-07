package com.clubpadel.padel.agenda.web;

import com.clubpadel.padel.agenda.AgendaDatos;
import com.clubpadel.padel.agenda.AgendaService;
import com.clubpadel.padel.compartido.ReglaNegocioException;
import com.clubpadel.padel.profesores.ProfesorService;
import jakarta.validation.Valid;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
@RequestMapping("/admin/agenda")
class AgendaAdminController {

    private final AgendaService agendaService;
    private final ProfesorService profesorService;

    AgendaAdminController(AgendaService agendaService, ProfesorService profesorService) {
        this.agendaService = agendaService;
        this.profesorService = profesorService;
    }

    @ModelAttribute
    void datosComunes(Model model) {
        model.addAttribute("dias", DayOfWeek.values());
        model.addAttribute("profesores", profesorService.listar().stream().filter(p -> p.activo()).toList());
        model.addAttribute("hoy", agendaService.hoy());
        // Para la grilla de cada profesor: sus clases que siguen vigentes
        LocalDate hoy = agendaService.hoy();
        model.addAttribute("clasesPorProfesor", agendaService.listar().stream()
                .filter(a -> a.tieneProfesor() && (a.fechaHasta() == null || !a.fechaHasta().isBefore(hoy)))
                .collect(Collectors.groupingBy(AgendaDatos::idProfesor)));
        model.addAttribute("horas", IntStream.rangeClosed(7, 22).boxed().toList());
    }

    @GetMapping
    String lista(Model model) {
        model.addAttribute("agendas", agendaService.listar());
        return "agenda/lista";
    }

    @GetMapping("/nueva")
    String nueva(Model model) {
        AgendaForm form = new AgendaForm();
        form.setFechaDesde(agendaService.hoy());
        model.addAttribute("form", form);
        return "agenda/form";
    }

    @PostMapping("/nueva")
    String crear(@Valid @ModelAttribute("form") AgendaForm form, BindingResult errores, RedirectAttributes flash) {
        if (!form.terminaAntesDeMedianoche()) {
            errores.reject("medianoche", "La clase tiene que terminar antes de la medianoche.");
        }
        if (errores.hasErrors()) {
            return "agenda/form";
        }
        int creados;
        try {
            creados = agendaService.crearVarios(form.aDatos()).size();
        } catch (ReglaNegocioException e) {
            errores.reject("regla", e.getMessage());
            return "agenda/form";
        }
        flash.addFlashAttribute("mensaje", creados == 1 ? "Horario de clase creado." : "Se crearon " + creados + " horarios de clase.");
        return "redirect:/admin/agenda";
    }

    @PostMapping("/{id}/profesor")
    String asignarProfesor(@PathVariable Long id, @RequestParam(required = false) Long idProfesor,
                           RedirectAttributes flash) {
        try {
            agendaService.asignarProfesor(id, idProfesor);
            flash.addFlashAttribute("mensaje", "Profesor asignado.");
        } catch (ReglaNegocioException e) {
            flash.addFlashAttribute("error", e.getMessage());
        }
        return "redirect:/admin/agenda";
    }

    @PostMapping("/{id}/finalizar")
    String finalizar(@PathVariable Long id,
                     @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate ultimaFecha,
                     RedirectAttributes flash) {
        try {
            agendaService.finalizar(id, ultimaFecha);
            flash.addFlashAttribute("mensaje", "La agenda termina el " + ultimaFecha + ".");
        } catch (ReglaNegocioException e) {
            flash.addFlashAttribute("error", e.getMessage());
        }
        return "redirect:/admin/agenda";
    }
}
