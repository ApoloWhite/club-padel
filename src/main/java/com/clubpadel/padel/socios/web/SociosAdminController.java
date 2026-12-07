package com.clubpadel.padel.socios.web;

import com.clubpadel.padel.compartido.ReglaNegocioException;
import com.clubpadel.padel.compartido.TipoDni;
import com.clubpadel.padel.socios.SocioDatos;
import com.clubpadel.padel.socios.SocioService;
import jakarta.validation.Valid;
import java.util.List;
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

/** Pantallas del administrador para dar de alta, editar y dar de baja socios. */
@Controller
@RequestMapping("/admin/socios")
class SociosAdminController {

    private final SocioService socioService;

    SociosAdminController(SocioService socioService) {
        this.socioService = socioService;
    }

    /** Datos que necesitan todas las pantallas de este controlador. */
    @ModelAttribute
    void datosComunes(Model model) {
        model.addAttribute("tiposDni", TipoDni.values());
        model.addAttribute("categorias", socioService.categorias());
    }

    /**
     * Lista con buscador y filtros. Todos son opcionales y se combinan:
     * /admin/socios?q=perez&estado=activos&categoria=4
     */
    @GetMapping
    String lista(@RequestParam(required = false) String q,
                 @RequestParam(defaultValue = "activos") String estado,
                 @RequestParam(required = false) Long categoria, Model model) {
        List<SocioDatos> todos = socioService.buscar(q);
        List<SocioDatos> filtrados = todos.stream()
                .filter(s -> switch (estado) {
                    case "activos" -> s.activo();
                    case "baja" -> !s.activo();
                    default -> true;                                   // "todos"
                })
                .filter(s -> categoria == null || categoria.equals(s.idCategoria()))
                .toList();
        model.addAttribute("q", q);
        model.addAttribute("estado", estado);
        model.addAttribute("categoria", categoria);
        model.addAttribute("socios", filtrados);
        model.addAttribute("totalActivos", todos.stream().filter(SocioDatos::activo).count());
        model.addAttribute("totalBaja", todos.stream().filter(s -> !s.activo()).count());
        return "socios/lista";
    }

    @GetMapping("/nuevo")
    String nuevo(Model model) {
        model.addAttribute("form", new SocioForm());
        return "socios/form";
    }

    @PostMapping("/nuevo")
    String crear(@Valid @ModelAttribute("form") SocioForm form, BindingResult errores, RedirectAttributes flash) {
        if (form.getContrasena() == null || form.getContrasena().length() < 8) {
            errores.rejectValue("contrasena", "corta", "La contraseña inicial tiene que tener al menos 8 caracteres.");
        }
        if (errores.hasErrors()) {
            return "socios/form";
        }
        try {
            socioService.crear(form.aDatos(), form.getEmail(), form.getContrasena());
        } catch (ReglaNegocioException e) {
            errores.reject("regla", e.getMessage());
            return "socios/form";
        }
        flash.addFlashAttribute("mensaje", "Socio creado.");
        return "redirect:/admin/socios";
    }

    @GetMapping("/{id}/editar")
    String editar(@PathVariable Long id, Model model) {
        var socio = socioService.porId(id).orElseThrow(() -> new ReglaNegocioException("No existe el socio."));
        model.addAttribute("form", SocioForm.desde(socio));
        model.addAttribute("socio", socio);
        return "socios/form";
    }

    @PostMapping("/{id}/editar")
    String actualizar(@PathVariable Long id, @Valid @ModelAttribute("form") SocioForm form,
                      BindingResult errores, Model model, RedirectAttributes flash) {
        model.addAttribute("socio", socioService.porId(id).orElseThrow());
        if (errores.hasErrors()) {
            return "socios/form";
        }
        try {
            socioService.actualizar(id, form.aDatos(), form.getEmail());
        } catch (ReglaNegocioException e) {
            errores.reject("regla", e.getMessage());
            return "socios/form";
        }
        flash.addFlashAttribute("mensaje", "Socio actualizado.");
        return "redirect:/admin/socios";
    }

    @PostMapping("/{id}/contrasena")
    String cambiarContrasena(@PathVariable Long id, @RequestParam String nueva, RedirectAttributes flash) {
        try {
            socioService.cambiarContrasena(id, nueva);
            flash.addFlashAttribute("mensaje", "Contraseña cambiada.");
        } catch (ReglaNegocioException e) {
            flash.addFlashAttribute("error", e.getMessage());
        }
        return "redirect:/admin/socios/" + id + "/editar";
    }

    @PostMapping("/{id}/baja")
    String darDeBaja(@PathVariable Long id, RedirectAttributes flash) {
        socioService.darDeBaja(id);
        flash.addFlashAttribute("mensaje", "Socio dado de baja: ya no puede iniciar sesión.");
        return "redirect:/admin/socios";
    }

    @PostMapping("/{id}/reactivar")
    String reactivar(@PathVariable Long id, RedirectAttributes flash) {
        socioService.reactivar(id);
        flash.addFlashAttribute("mensaje", "Socio reactivado.");
        return "redirect:/admin/socios";
    }
}
