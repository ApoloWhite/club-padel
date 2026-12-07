package com.clubpadel.padel.reservas;

public enum EstadoReserva {
    RESERVADA("Reservada"),
    PRESENTE("Presente"),
    AUSENTE("Ausente"),
    CANCELADA("Cancelada");

    private final String etiqueta;

    EstadoReserva(String etiqueta) {
        this.etiqueta = etiqueta;
    }

    public String getEtiqueta() {
        return etiqueta;
    }
}
