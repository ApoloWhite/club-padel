package com.clubpadel.padel.usuarios.web;

import com.clubpadel.padel.compartido.ReglaNegocioException;
import com.clubpadel.padel.usuarios.UsuarioService;
import java.security.Principal;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

/** Cualquier persona logueada puede cambiar su contraseña. */
@Controller
class CuentaController {

    private final UsuarioService usuarioService;

    CuentaController(UsuarioService usuarioService) {
        this.usuarioService = usuarioService;
    }

    @GetMapping("/cuenta")
    String cuenta() {
        return "usuarios/cuenta";
    }

    @PostMapping("/cuenta/contrasena")
    String cambiarContrasena(@RequestParam String actual, @RequestParam String nueva,
                             @RequestParam String repetida, Principal principal,
                             RedirectAttributes flash) {
        try {
            if (!nueva.equals(repetida)) {
                throw new ReglaNegocioException("Las dos contraseñas nuevas no coinciden.");
            }
            usuarioService.cambiarContrasenaPropia(principal.getName(), actual, nueva);
            flash.addFlashAttribute("mensaje", "Contraseña cambiada.");
        } catch (ReglaNegocioException e) {
            flash.addFlashAttribute("error", e.getMessage());
        }
        return "redirect:/cuenta";
    }
}
