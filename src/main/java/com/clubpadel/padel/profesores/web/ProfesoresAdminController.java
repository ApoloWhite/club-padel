package com.clubpadel.padel.profesores.web;

import com.clubpadel.padel.compartido.ReglaNegocioException;
import com.clubpadel.padel.compartido.TipoDni;
import com.clubpadel.padel.profesores.ProfesorService;
import jakarta.validation.Valid;
import java.time.DayOfWeek;
import java.time.LocalTime;
import java.util.List;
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
@RequestMapping("/admin/profesores")
class ProfesoresAdminController {

    private final ProfesorService profesorService;

    ProfesoresAdminController(ProfesorService profesorService) {
        this.profesorService = profesorService;
    }

    @ModelAttribute
    void datosComunes(Model model) {
        model.addAttribute("tiposDni", TipoDni.values());
        model.addAttribute("dias", DayOfWeek.values());
        // De 06:00 a 23:30, cada media hora: para elegir los horarios de trabajo sin escribirlos
        model.addAttribute("mediasHoras", IntStream.range(12, 48).mapToObj(m -> LocalTime.of(m / 2, m % 2 * 30)).toList());
    }

    @GetMapping
    String lista(Model model) {
        model.addAttribute("profesores", profesorService.listar());
        return "profesores/lista";
    }

    @GetMapping("/nuevo")
    String nuevo(Model model) {
        model.addAttribute("form", new ProfesorForm());
        return "profesores/form";
    }

    @PostMapping("/nuevo")
    String crear(@Valid @ModelAttribute("form") ProfesorForm form, BindingResult errores, RedirectAttributes flash) {
        if (form.getContrasena() == null || form.getContrasena().length() < 8) {
            errores.rejectValue("contrasena", "corta", "La contraseña inicial tiene que tener al menos 8 caracteres.");
        }
        if (errores.hasErrors()) {
            return "profesores/form";
        }
        Long id;
        try {
            id = profesorService.crear(form.aDatos(), form.getEmail(), form.getContrasena());
        } catch (ReglaNegocioException e) {
            errores.reject("regla", e.getMessage());
            return "profesores/form";
        }
        flash.addFlashAttribute("mensaje", "Profesor creado. Ahora cargá sus días y horarios de trabajo.");
        return "redirect:/admin/profesores/" + id + "/editar";
    }

    @GetMapping("/{id}/editar")
    String editar(@PathVariable Long id, Model model) {
        var profesor = profesorService.porId(id).orElseThrow(() -> new ReglaNegocioException("No existe el profesor."));
        model.addAttribute("form", ProfesorForm.desde(profesor));
        model.addAttribute("profesor", profesor);
        return "profesores/form";
    }

    @PostMapping("/{id}/editar")
    String actualizar(@PathVariable Long id, @Valid @ModelAttribute("form") ProfesorForm form,
                      BindingResult errores, Model model, RedirectAttributes flash) {
        model.addAttribute("profesor", profesorService.porId(id).orElseThrow());
        if (errores.hasErrors()) {
            return "profesores/form";
        }
        try {
            profesorService.actualizar(id, form.aDatos(), form.getEmail());
        } catch (ReglaNegocioException e) {
            errores.reject("regla", e.getMessage());
            return "profesores/form";
        }
        flash.addFlashAttribute("mensaje", "Profesor actualizado.");
        return "redirect:/admin/profesores";
    }

    @PostMapping("/{id}/disponibilidad")
    String agregarDisponibilidad(@PathVariable Long id, @RequestParam(required = false) List<DayOfWeek> dias,
                                 @RequestParam(required = false) @DateTimeFormat(pattern = "HH:mm") LocalTime desde,
                                 @RequestParam(required = false) @DateTimeFormat(pattern = "HH:mm") LocalTime hasta,
                                 RedirectAttributes flash) {
        try {
            profesorService.agregarDisponibilidad(id, dias, desde, hasta);
            flash.addFlashAttribute("mensaje", dias.size() == 1 ? "Horario agregado." : "Horario agregado en " + dias.size() + " días.");
        } catch (ReglaNegocioException e) {
            flash.addFlashAttribute("error", e.getMessage());
        }
        return "redirect:/admin/profesores/" + id + "/editar";
    }

    @PostMapping("/{id}/disponibilidad/quitar")
    String quitarDisponibilidad(@PathVariable Long id, @RequestParam DayOfWeek dia,
                                @RequestParam @DateTimeFormat(pattern = "HH:mm") LocalTime desde,
                                RedirectAttributes flash) {
        profesorService.quitarDisponibilidad(id, dia, desde);
        flash.addFlashAttribute("mensaje", "Horario quitado.");
        return "redirect:/admin/profesores/" + id + "/editar";
    }

    @PostMapping("/{id}/contrasena")
    String cambiarContrasena(@PathVariable Long id, @RequestParam String nueva, RedirectAttributes flash) {
        try {
            profesorService.cambiarContrasena(id, nueva);
            flash.addFlashAttribute("mensaje", "Contraseña cambiada.");
        } catch (ReglaNegocioException e) {
            flash.addFlashAttribute("error", e.getMessage());
        }
        return "redirect:/admin/profesores/" + id + "/editar";
    }

    @PostMapping("/{id}/baja")
    String darDeBaja(@PathVariable Long id, RedirectAttributes flash) {
        profesorService.darDeBaja(id);
        flash.addFlashAttribute("mensaje", "Profesor dado de baja: ya no puede iniciar sesión.");
        return "redirect:/admin/profesores";
    }

    @PostMapping("/{id}/reactivar")
    String reactivar(@PathVariable Long id, RedirectAttributes flash) {
        profesorService.reactivar(id);
        flash.addFlashAttribute("mensaje", "Profesor reactivado.");
        return "redirect:/admin/profesores";
    }
}
