package com.clubpadel.padel.socios;

import com.clubpadel.padel.compartido.TipoDni;

/** Los datos que se cargan al dar de alta o editar un socio. */
public record DatosSocio(TipoDni tipoDni, String dni, String nombre, String apellido,
                         String telefono, Long idCategoria) {
}
