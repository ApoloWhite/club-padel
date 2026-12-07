package com.clubpadel.padel.usuarios.web;

import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;

/** Pantalla de login y la redirección inicial según el rol. */
@Controller
class LoginController {

    @GetMapping("/login")
    String login() {
        return "usuarios/login";
    }

    /** Después de iniciar sesión, cada rol va a su pantalla principal. */
    @GetMapping("/")
    String inicio(Authentication autenticacion) {
        if (tieneRol(autenticacion, "ROLE_ADMIN")) {
            return "redirect:/admin";
        }
        if (tieneRol(autenticacion, "ROLE_PROFESOR")) {
            return "redirect:/clases";
        }
        return "redirect:/socio";
    }

    private static boolean tieneRol(Authentication autenticacion, String rol) {
        return autenticacion.getAuthorities().stream().anyMatch(a -> a.getAuthority().equals(rol));
    }
}
