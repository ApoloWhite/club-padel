package com.clubpadel.padel.compartido;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ModelAttribute;

/** Agrega la dirección actual a todas las pantallas, para resaltar en el menú dónde estás. */
@ControllerAdvice
class RutaActualAdvice {

    @ModelAttribute("rutaActual")
    String rutaActual(HttpServletRequest pedido) {
        return pedido.getRequestURI();
    }
}
