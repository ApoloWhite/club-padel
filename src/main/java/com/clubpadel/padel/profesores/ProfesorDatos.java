package com.clubpadel.padel.profesores;

import com.clubpadel.padel.compartido.TipoDni;
import java.util.List;

/** Lo que el módulo profesores le muestra a los demás módulos. */
public record ProfesorDatos(Long idProfesor, TipoDni tipoDni, String dni, String nombre, String apellido,
                            String direccion, String telefono, Long idUsuario, String email, boolean activo,
                            List<BloqueDisponibilidad> disponibilidad) {

    public String nombreCompleto() {
        return nombre + " " + apellido;
    }
}
