package com.clubpadel.padel.usuarios.internal;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.stereotype.Component;

/**
 * Freno contra quien prueba contraseñas sin parar (ataque de "fuerza bruta").
 * Después de MAXIMO_FALLOS intentos fallidos seguidos con el mismo email, esa cuenta
 * queda bloqueada durante BLOQUEO, aunque después escriba la contraseña correcta.
 *
 * Se guarda en memoria: si el sistema se reinicia, los contadores vuelven a cero.
 * Alcanza para un club; con varios servidores habría que guardarlo en la base.
 */
@Component
class IntentosDeIngreso {

    static final int MAXIMO_FALLOS = 5;
    static final Duration BLOQUEO = Duration.ofMinutes(15);

    /** Por cada email: cuántos fallos seguidos lleva y, si está bloqueado, hasta cuándo. */
    private record Registro(int fallos, Instant bloqueadoHasta) {
    }

    private final Map<String, Registro> registros = new ConcurrentHashMap<>();
    private final Clock reloj;

    IntentosDeIngreso(Clock reloj) {
        this.reloj = reloj;
    }

    /** Un intento fallido. Al llegar al máximo, bloquea la cuenta. */
    void fallo(String email) {
        Instant ahora = reloj.instant();
        // compute es atómico: dos intentos al mismo tiempo no pisan la cuenta
        registros.compute(clave(email), (k, r) -> {
            int fallos = (r == null || vencido(r, ahora)) ? 1 : r.fallos() + 1;
            return new Registro(fallos, fallos >= MAXIMO_FALLOS ? ahora.plus(BLOQUEO) : null);
        });
    }

    /** Entró bien: se olvidan sus fallos. */
    void exito(String email) {
        registros.remove(clave(email));
    }

    boolean estaBloqueado(String email) {
        Registro r = registros.get(clave(email));
        return r != null && r.bloqueadoHasta() != null && reloj.instant().isBefore(r.bloqueadoHasta());
    }

    /** Un bloqueo que ya pasó no cuenta: empieza de cero. */
    private static boolean vencido(Registro r, Instant ahora) {
        return r.bloqueadoHasta() != null && !ahora.isBefore(r.bloqueadoHasta());
    }

    private static String clave(String email) {
        return email == null ? "" : email.trim().toLowerCase(Locale.ROOT);
    }
}
