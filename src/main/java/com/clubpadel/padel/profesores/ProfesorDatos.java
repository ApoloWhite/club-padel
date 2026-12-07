package com.clubpadel.padel.profesores;

import com.clubpadel.padel.compartido.TipoDni;
import java.time.DayOfWeek;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.stream.Collectors;

/** Lo que el módulo profesores le muestra a los demás módulos. */
public record ProfesorDatos(Long idProfesor, TipoDni tipoDni, String dni, String nombre, String apellido,
                            String direccion, String telefono, Long idUsuario, String email, boolean activo,
                            List<BloqueDisponibilidad> disponibilidad) {

    private static final String[] DIAS = {"Lun", "Mar", "Mié", "Jue", "Vie", "Sáb", "Dom"};

    /** Un renglón del resumen: "Lun a Vie" → "8 a 12 · 17 a 20". */
    public record GrupoHorario(String dias, String horas) {
    }

    public String nombreCompleto() {
        return nombre + " " + apellido;
    }

    public boolean trabajaEl(DayOfWeek dia) {
        return disponibilidad.stream().anyMatch(b -> b.diaSemana() == dia);
    }

    /**
     * Junta los días seguidos que tienen el mismo horario. En lugar de
     * "Lunes 08:00–12:00, Martes 08:00–12:00, …" queda "Lun a Vie: 8 a 12 · 17 a 20".
     */
    public List<GrupoHorario> horariosAgrupados() {
        List<GrupoHorario> grupos = new ArrayList<>();
        int desde = 0;
        while (desde < 7) {
            String horas = horasDe(DayOfWeek.of(desde + 1));
            int hasta = desde;
            while (hasta + 1 < 7 && Objects.equals(horasDe(DayOfWeek.of(hasta + 2)), horas)) {
                hasta++;
            }
            if (horas != null) {
                grupos.add(new GrupoHorario(rango(desde, hasta), horas));
            }
            desde = hasta + 1;
        }
        return grupos;
    }

    /** "8 a 12 · 17 a 20", o null si ese día no trabaja. */
    private String horasDe(DayOfWeek dia) {
        String horas = disponibilidad.stream().filter(b -> b.diaSemana() == dia)
                .map(b -> corta(b.horaDesde()) + " a " + corta(b.horaHasta()))
                .collect(Collectors.joining(" · "));
        return horas.isEmpty() ? null : horas;
    }

    private static String rango(int desde, int hasta) {
        if (desde == hasta) {
            return DIAS[desde];
        }
        return DIAS[desde] + (hasta == desde + 1 ? " y " : " a ") + DIAS[hasta];
    }

    private static String corta(LocalTime hora) {
        return hora.getMinute() == 0 ? String.valueOf(hora.getHour())
                : hora.getHour() + ":" + String.format("%02d", hora.getMinute());
    }
}
