package com.clubpadel.padel.planes.web;

import com.clubpadel.padel.compartido.ReglaNegocioException;
import com.clubpadel.padel.planes.PasesService;
import com.clubpadel.padel.planes.PlanActualDatos;
import com.clubpadel.padel.socios.SocioService;
import com.clubpadel.padel.usuarios.UsuarioService;
import java.security.Principal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

/** El admin ve los planes de un socio y puede devolverle pases con un motivo. */
@Controller
@RequestMapping("/admin/pases")
class PasesAdminController {

    private final PasesService pasesService;
    private final SocioService socioService;
    private final UsuarioService usuarioService;

    PasesAdminController(PasesService pasesService, SocioService socioService, UsuarioService usuarioService) {
        this.pasesService = pasesService;
        this.socioService = socioService;
        this.usuarioService = usuarioService;
    }

    @GetMapping("/socio/{idSocio}")
    String pasesDelSocio(@PathVariable Long idSocio, Model model) {
        var socio = socioService.porId(idSocio).orElseThrow(() -> new ReglaNegocioException("No existe el socio."));
        var historial = pasesService.historial(idSocio);
        model.addAttribute("socio", socio);
        model.addAttribute("historial", historial);
        model.addAttribute("ajustes", pasesService.ajustesDe(
                historial.stream().map(PlanActualDatos::idPlanActual).toList()));
        return "planes/pases-socio";
    }

    @PostMapping("/{idPlanActual}/ajustar")
    String ajustar(@PathVariable Long idPlanActual, @RequestParam Long idSocio,
                   @RequestParam(defaultValue = "1") int cantidad, @RequestParam String motivo,
                   Principal principal, RedirectAttributes flash) {
        try {
            Long idUsuario = usuarioService.idPorEmail(principal.getName()).orElseThrow();
            pasesService.ajustar(idPlanActual, cantidad, motivo, idUsuario, null);
            flash.addFlashAttribute("mensaje", "Se devolvieron " + cantidad + " pases.");
        } catch (ReglaNegocioException e) {
            flash.addFlashAttribute("error", e.getMessage());
        }
        return "redirect:/admin/pases/socio/" + idSocio;
    }
}
