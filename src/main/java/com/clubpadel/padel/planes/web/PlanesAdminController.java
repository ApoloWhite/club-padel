package com.clubpadel.padel.planes.web;

import com.clubpadel.padel.compartido.ReglaNegocioException;
import com.clubpadel.padel.planes.PlanService;
import jakarta.validation.Valid;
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

/** El catálogo de planes que vende el club. */
@Controller
@RequestMapping("/admin/planes")
class PlanesAdminController {

    private final PlanService planService;

    PlanesAdminController(PlanService planService) {
        this.planService = planService;
    }

    @GetMapping
    String lista(Model model) {
        model.addAttribute("planes", planService.listar());
        return "planes/lista";
    }

    @GetMapping("/nuevo")
    String nuevo(Model model) {
        model.addAttribute("form", new PlanForm());
        return "planes/form";
    }

    @PostMapping("/nuevo")
    String crear(@Valid @ModelAttribute("form") PlanForm form, BindingResult errores, RedirectAttributes flash) {
        if (errores.hasErrors()) {
            return "planes/form";
        }
        try {
            planService.crear(form.aDatos());
        } catch (ReglaNegocioException e) {
            errores.reject("regla", e.getMessage());
            return "planes/form";
        }
        flash.addFlashAttribute("mensaje", "Plan creado.");
        return "redirect:/admin/planes";
    }

    @GetMapping("/{codigo}/editar")
    String editar(@PathVariable Long codigo, Model model) {
        var plan = planService.porCodigo(codigo).orElseThrow(() -> new ReglaNegocioException("No existe el plan."));
        model.addAttribute("form", PlanForm.desde(plan));
        model.addAttribute("plan", plan);
        return "planes/form";
    }

    @PostMapping("/{codigo}/editar")
    String actualizar(@PathVariable Long codigo, @Valid @ModelAttribute("form") PlanForm form,
                      BindingResult errores, Model model, RedirectAttributes flash) {
        model.addAttribute("plan", planService.porCodigo(codigo).orElseThrow());
        if (errores.hasErrors()) {
            return "planes/form";
        }
        try {
            planService.actualizar(codigo, form.aDatos());
        } catch (ReglaNegocioException e) {
            errores.reject("regla", e.getMessage());
            return "planes/form";
        }
        flash.addFlashAttribute("mensaje", "Plan actualizado. Los planes ya vendidos no cambian.");
        return "redirect:/admin/planes";
    }

    @PostMapping("/{codigo}/activo")
    String cambiarActivo(@PathVariable Long codigo, @RequestParam boolean activo, RedirectAttributes flash) {
        planService.cambiarActivo(codigo, activo);
        flash.addFlashAttribute("mensaje", activo ? "El plan se vuelve a vender." : "El plan ya no se vende.");
        return "redirect:/admin/planes";
    }
}
