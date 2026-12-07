package com.clubpadel.padel.planes;

/**
 * Evento: "se anuló este plan actual". Lo publica PasesService y lo escuchan
 * otros módulos (reservas cancela las reservas pendientes de ese plan)
 * sin que planes tenga que conocerlos.
 */
public record PlanActualAnulado(Long idPlanActual, Long idSocio) {
}
