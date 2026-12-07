package com.clubpadel.padel.agenda;

import java.time.LocalDate;
import java.util.Map;

/**
 * Lo que la agenda necesita saber de las reservas para poder EDITAR un horario sin romper nada.
 *
 * La agenda no puede usar el módulo reservas (reservas ya usa agenda: sería un ciclo).
 * Entonces la agenda dice QUÉ necesita con esta interfaz, y el módulo reservas la implementa.
 * Esto se llama "inversión de dependencias".
 */
public interface ReservasDeLaAgenda {

    /** Cuántos socios anotados (reservas no canceladas) hay en cada fecha de esa agenda, desde "desde". */
    Map<LocalDate, Long> anotadosPorFecha(Long idAgenda, LocalDate desde);
}
