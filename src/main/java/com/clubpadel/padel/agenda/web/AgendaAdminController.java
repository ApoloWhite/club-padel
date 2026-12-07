package com.clubpadel.padel.agenda.web;

import com.clubpadel.padel.agenda.AgendaDatos;
import com.clubpadel.padel.agenda.AgendaService;
import com.clubpadel.padel.compartido.ReglaNegocioException;
import com.clubpadel.padel.profesores.ProfesorService;
import jakarta.validation.Valid;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.util.List;
import java.util.Objects;
import java.util.TreeSet;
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

    /** Un botón de opción: el valor que se manda y el texto que se ve ("90" → "1 h 30"). */
    record Opcion(int valor, String texto) {
    }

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
    }

    @GetMapping
    String lista(Model model) {
        model.addAttribute("agendas", agendaService.listar());
        return "agenda/lista";
    }

    // ---------- Crear (en uno o varios días a la vez)

    @GetMapping("/nueva")
    String nueva(Model model) {
        AgendaForm form = new AgendaForm();
        form.setFechaDesde(agendaService.hoy());
        model.addAttribute("form", form);
        return formulario(model, form, null);
    }

    @PostMapping("/nueva")
    String crear(@Valid @ModelAttribute("form") AgendaForm form, BindingResult errores, Model model,
                 RedirectAttributes flash) {
        controlarMedianoche(form, errores);
        if (errores.hasErrors()) {
            return formulario(model, form, null);
        }
        int creados;
        try {
            creados = agendaService.crearVarios(form.aDatos()).size();
        } catch (ReglaNegocioException e) {
            errores.reject("regla", e.getMessage());
            return formulario(model, form, null);
        }
        flash.addFlashAttribute("mensaje", creados == 1 ? "Horario de clase creado." : "Se crearon " + creados + " horarios de clase.");
        return "redirect:/admin/agenda";
    }

    // ---------- Editar un horario que ya existe

    @GetMapping("/{id}/editar")
    String editar(@PathVariable Long id, Model model, RedirectAttributes flash) {
        AgendaDatos agenda = agendaService.porId(id).orElse(null);
        if (agenda == null) {
            flash.addFlashAttribute("error", "No existe ese horario.");
            return "redirect:/admin/agenda";
        }
        AgendaForm form = AgendaForm.desde(agenda);
        model.addAttribute("form", form);
        return formulario(model, form, id);
    }

    @PostMapping("/{id}/editar")
    String guardar(@PathVariable Long id, @Valid @ModelAttribute("form") AgendaForm form, BindingResult errores,
                   Model model, RedirectAttributes flash) {
        controlarMedianoche(form, errores);
        if (form.getDias().size() > 1) {
            errores.rejectValue("dias", "uno", "Al editar se elige un solo día. Para sumar días, creá un horario nuevo.");
        }
        if (errores.hasErrors()) {
            return formulario(model, form, id);
        }
        long anotados;
        try {
            anotados = agendaService.editar(id, form.aDatosDeUnDia());
        } catch (ReglaNegocioException e) {
            errores.reject("regla", e.getMessage());
            return formulario(model, form, id);
        }
        flash.addFlashAttribute("mensaje", anotados == 0 ? "Horario actualizado."
                : "Horario actualizado. Los " + anotados + " socios anotados mantienen su lugar con el horario nuevo: avisales del cambio.");
        return "redirect:/admin/agenda";
    }

    // ---------- Profesor y fin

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

    // ---------- Ayudas

    private static void controlarMedianoche(AgendaForm form, BindingResult errores) {
        if (!form.terminaAntesDeMedianoche()) {
            errores.reject("medianoche", "La clase tiene que terminar antes de la medianoche.");
        }
    }

    /**
     * Lo que necesita la pantalla del formulario (crear o editar).
     * Los botones de hora, minutos y duración incluyen siempre el valor actual del horario,
     * aunque no sea uno de los comunes (por ejemplo, una clase de 75 minutos creada antes).
     */
    private String formulario(Model model, AgendaForm form, Long idEditando) {
        LocalDate hoy = agendaService.hoy();
        model.addAttribute("idEditando", idEditando);
        model.addAttribute("anotados", idEditando == null ? 0 : agendaService.anotadosDesdeHoy(idEditando));
        // La semana de cada profesor: sus clases vigentes, SIN la que se está editando
        model.addAttribute("clasesPorProfesor", agendaService.listar().stream()
                .filter(a -> a.tieneProfesor() && (a.fechaHasta() == null || !a.fechaHasta().isBefore(hoy)))
                .filter(a -> !Objects.equals(a.idAgenda(), idEditando))
                .collect(Collectors.groupingBy(AgendaDatos::idProfesor)));
        model.addAttribute("horas", conActual(IntStream.rangeClosed(7, 22).boxed().toList(), form.getHora()));
        model.addAttribute("minutosOpciones", conActual(List.of(0, 15, 30, 45), form.getMinutos()).stream()
                .map(m -> new Opcion(m, ":" + String.format("%02d", m))).toList());
        model.addAttribute("duraciones", conActual(List.of(45, 60, 90, 120), form.getDuracion()).stream()
                .map(m -> new Opcion(m, duracion(m))).toList());
        return "agenda/form";
    }

    private static List<Integer> conActual(List<Integer> comunes, Integer actual) {
        TreeSet<Integer> valores = new TreeSet<>(comunes);
        if (actual != null) {
            valores.add(actual);
        }
        return List.copyOf(valores);
    }

    /** 45 → "45 min", 60 → "1 hora", 90 → "1 h 30", 120 → "2 horas". */
    static String duracion(int minutos) {
        int h = minutos / 60, m = minutos % 60;
        if (h == 0) {
            return m + " min";
        }
        if (m == 0) {
            return h == 1 ? "1 hora" : h + " horas";
        }
        return h + " h " + String.format("%02d", m);
    }
}
