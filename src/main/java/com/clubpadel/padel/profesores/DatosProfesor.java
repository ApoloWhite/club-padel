package com.clubpadel.padel.profesores;

import com.clubpadel.padel.compartido.TipoDni;

/** Los datos que se cargan al dar de alta o editar un profesor. */
public record DatosProfesor(TipoDni tipoDni, String dni, String nombre, String apellido,
                            String direccion, String telefono) {
}
