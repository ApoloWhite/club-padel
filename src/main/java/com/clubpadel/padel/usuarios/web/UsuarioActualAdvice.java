package com.clubpadel.padel.usuarios.web;

import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ModelAttribute;

/**
 * Agrega a todas las pantallas quién está logueado y con qué rol,
 * para que el menú muestre solo las opciones de ese rol.
 */
@ControllerAdvice
class UsuarioActualAdvice {

    public record UsuarioActual(String email, String rol) {
        public boolean esAdmin() { return "ADMIN".equals(rol); }
        public boolean esProfesor() { return "PROFESOR".equals(rol); }
        public boolean esSocio() { return "SOCIO".equals(rol); }
    }

    @ModelAttribute("usuarioActual")
    UsuarioActual usuarioActual(Authentication autenticacion) {
        if (autenticacion == null || !autenticacion.isAuthenticated()) {
            return null;
        }
        String rol = autenticacion.getAuthorities().stream()
                .map(a -> a.getAuthority())
                .filter(a -> a.startsWith("ROLE_"))
                .map(a -> a.substring("ROLE_".length()))
                .findFirst()
                .orElse("");
        return new UsuarioActual(autenticacion.getName(), rol);
    }
}
