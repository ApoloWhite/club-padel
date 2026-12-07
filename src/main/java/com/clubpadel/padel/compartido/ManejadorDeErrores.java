package com.clubpadel.padel.compartido;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.servlet.ModelAndView;

/**
 * Si una regla del club falla en una pantalla que no la maneja por su cuenta
 * (por ejemplo, abrir un socio que no existe), se muestra la página de error
 * con el mensaje, en vez de un error técnico.
 */
@ControllerAdvice
class ManejadorDeErrores {

    @ExceptionHandler(ReglaNegocioException.class)
    ModelAndView reglaNoCumplida(ReglaNegocioException e) {
        ModelAndView vista = new ModelAndView("error");
        vista.addObject("mensaje", e.getMessage());
        vista.setStatus(HttpStatus.BAD_REQUEST);
        return vista;
    }
}
