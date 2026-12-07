package com.clubpadel.padel.compartido;

/**
 * Se lanza cuando una regla del club no se cumple ("no tenés un plan vigente",
 * "la clase está completa"...). El mensaje se le muestra tal cual a la persona.
 */
public class ReglaNegocioException extends RuntimeException {

    public ReglaNegocioException(String mensaje) {
        super(mensaje);
    }
}
