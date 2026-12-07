package com.clubpadel.padel.compartido;

import java.math.BigDecimal;
import java.text.NumberFormat;
import java.time.Clock;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.time.format.TextStyle;
import java.time.temporal.ChronoUnit;
import java.util.Collection;
import java.util.stream.Collectors;
import java.util.Locale;
import org.springframework.stereotype.Component;

/**
 * Formatos en castellano para las pantallas. Desde Thymeleaf se usa así:
 * ${@formato.plata(precio)} → "$ 32.000".
 */
@Component("formato")
public class Formato {

    private static final Locale ARGENTINA = Locale.forLanguageTag("es-AR");
    private static final DateTimeFormatter FECHA = DateTimeFormatter.ofPattern("d/M/yyyy");
    private static final DateTimeFormatter HORA = DateTimeFormatter.ofPattern("HH:mm");
    private static final DateTimeFormatter FECHA_HORA = DateTimeFormatter.ofPattern("d/M/yyyy HH:mm");

    private final Clock reloj;

    public Formato(Clock reloj) {
        this.reloj = reloj;
    }

    public String dia(DayOfWeek dia) {
        String nombre = dia.getDisplayName(TextStyle.FULL, ARGENTINA);
        return nombre.substring(0, 1).toUpperCase(ARGENTINA) + nombre.substring(1);
    }

    /** "Lunes 8/12" */
    public String diaYFecha(LocalDate fecha) {
        return dia(fecha.getDayOfWeek()) + " " + fecha.getDayOfMonth() + "/" + fecha.getMonthValue();
    }

    /** "18:00". Sin esto, al concatenar en Thymeleaf saldría "6:00 p. m.". */
    public String hora(LocalTime hora) {
        return hora == null ? "" : hora.format(HORA);
    }

    /** "Lun" */
    public String diaCorto(LocalDate fecha) {
        return dia(fecha.getDayOfWeek()).substring(0, 3);
    }

    /** "Lunes 7 de diciembre" */
    public String fechaLarga(LocalDate fecha) {
        return dia(fecha.getDayOfWeek()) + " " + fecha.getDayOfMonth() + " de "
                + fecha.getMonth().getDisplayName(TextStyle.FULL, ARGENTINA);
    }

    /** "Hoy", "Mañana" o "Lunes 8/12": para encabezar las clases de cada día. */
    public String diaRelativo(LocalDate fecha) {
        long dias = ChronoUnit.DAYS.between(LocalDate.now(reloj), fecha);
        if (dias == 0) {
            return "Hoy";
        }
        if (dias == 1) {
            return "Mañana";
        }
        return diaYFecha(fecha);
    }

    /** Días que faltan hasta esa fecha (0 = hoy). */
    public long diasHasta(LocalDate fecha) {
        return ChronoUnit.DAYS.between(LocalDate.now(reloj), fecha);
    }


    /** Porcentaje entero entre 0 y 100, para el ancho de las barras. */
    public long porcentaje(long parte, long total) {
        return total <= 0 ? 0 : Math.max(0, Math.min(100, Math.round(parte * 100.0 / total)));
    }

    /** "Pérez, Ana" → "AP": las iniciales del círculo de cada persona. */
    public String iniciales(String nombreCompleto) {
        if (nombreCompleto == null || nombreCompleto.isBlank()) {
            return "?";
        }
        String[] partes = nombreCompleto.replace(",", " ").trim().split("\\s+");
        String inicial = partes[0].substring(0, 1);
        String segunda = partes.length > 1 ? partes[partes.length - 1].substring(0, 1) : "";
        // "Apellido, Nombre": se muestran en el orden Nombre Apellido
        return (nombreCompleto.contains(",") ? segunda + inicial : inicial + segunda).toUpperCase(ARGENTINA);
    }


    // ---------------------------------------------------- grilla semanal (07:00 a 23:00)
    /** La grilla semanal muestra de PRIMERA_HORA a ULTIMA_HORA. */
    public static final int PRIMERA_HORA = 7;
    public static final int ULTIMA_HORA = 23;

    /** Distancia desde arriba de la grilla, en %, para una hora. 07:00 → 0, 23:00 → 100. */
    public double arriba(LocalTime hora) {
        int minutos = hora.getHour() * 60 + hora.getMinute() - PRIMERA_HORA * 60;
        return Math.max(0, Math.min(100, minutos * 100.0 / ((ULTIMA_HORA - PRIMERA_HORA) * 60)));
    }

    /** Alto, en %, de un bloque de la grilla. */
    public double alto(LocalTime desde, LocalTime hasta) {
        return Math.max(0, arriba(hasta) - arriba(desde));
    }

    /** "8" o "8:30": horas cortas para los bloques chicos de la grilla. */
    public String horaCorta(LocalTime hora) {
        return hora.getMinute() == 0 ? String.valueOf(hora.getHour()) : hora(hora).replaceFirst("^0", "");
    }

    /** [MONDAY, WEDNESDAY, MONDAY] → "Lun, Mié". */
    public String diasCortos(Collection<DayOfWeek> dias) {
        return dias.stream().distinct().sorted()
                .map(d -> dia(d).substring(0, 3)).collect(Collectors.joining(", "));
    }

    public String fecha(LocalDate fecha) {
        return fecha == null ? "" : fecha.format(FECHA);
    }

    public String fechaHora(LocalDateTime fechaHora) {
        return fechaHora == null ? "" : fechaHora.format(FECHA_HORA);
    }

    public String plata(BigDecimal monto) {
        NumberFormat formato = NumberFormat.getNumberInstance(ARGENTINA);
        formato.setMinimumFractionDigits(0);
        formato.setMaximumFractionDigits(2);
        return "$ " + formato.format(monto);
    }
}
