package com.clubpadel.padel.planes;

import java.time.LocalDateTime;

public record AjusteDatos(Long idAjuste, Long idPlanActual, int cantidad, String motivo,
                          LocalDateTime fechaHora, Long idReserva) {
}
