package com.clubpadel.padel.socios;

import com.clubpadel.padel.compartido.TipoDni;

/** Lo que el módulo socios le muestra a los demás módulos sobre un socio. */
public record SocioDatos(Long idSocio, TipoDni tipoDni, String dni, String nombre, String apellido,
                         String telefono, Long idUsuario, String email, boolean activo,
                         Long idCategoria, String categoria) {

    public String nombreCompleto() {
        return apellido + ", " + nombre;
    }
}
