package com.clubpadel.padel;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;

/** Un reloj que las pruebas pueden mover: "ahora son las 17:30 del lunes". */
public class RelojDePrueba extends Clock {

    private final ZoneId zona;
    private Instant instante;

    public RelojDePrueba(ZoneId zona, LocalDateTime inicio) {
        this.zona = zona;
        poner(inicio);
    }

    public void poner(LocalDateTime cuando) {
        this.instante = cuando.atZone(zona).toInstant();
    }

    @Override public ZoneId getZone() { return zona; }
    @Override public Clock withZone(ZoneId otraZona) { throw new UnsupportedOperationException(); }
    @Override public Instant instant() { return instante; }
}
