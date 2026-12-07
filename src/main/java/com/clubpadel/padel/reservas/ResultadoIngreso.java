package com.clubpadel.padel.reservas;

/** Lo que la pantalla de la cancha le muestra al socio después de ingresar su DNI. */
public record ResultadoIngreso(boolean ok, String titulo, String detalle) {

    static ResultadoIngreso error(String titulo, String detalle) {
        return new ResultadoIngreso(false, titulo, detalle);
    }
}
