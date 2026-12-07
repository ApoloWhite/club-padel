package com.clubpadel.padel.agenda.web;

import com.clubpadel.padel.agenda.AgendaDatos;
import com.clubpadel.padel.agenda.DatosAgenda;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import java.time.DayOfWeek;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;
import org.springframework.format.annotation.DateTimeFormat;

/**
 * Formulario para crear o editar un horario. En lugar de escribir dos horas, se elige:
 * los días (uno o varios), la hora y los minutos de inicio, y cuánto dura.
 * La hora de fin se calcula sola.
 */
public class AgendaForm {

    private Long idProfesor;                       // opcional: vacío = sin profesor por ahora

    @NotEmpty(message = "Elegí al menos un día.")
    private List<DayOfWeek> dias = new ArrayList<>();

    @NotNull(message = "Elegí la hora de inicio.")
    @Min(value = 6, message = "La hora tiene que estar entre 6 y 23.")
    @Max(value = 23, message = "La hora tiene que estar entre 6 y 23.")
    private Integer hora;

    @NotNull
    @Min(0) @Max(59)
    private Integer minutos = 0;

    @NotNull(message = "Elegí cuánto dura.")
    @Min(value = 30, message = "Dura al menos 30 minutos.")
    @Max(value = 240, message = "Dura como máximo 4 horas.")
    private Integer duracion = 90;                 // en minutos

    @NotNull(message = "Indicá el cupo.")
    @Min(value = 1, message = "Al menos 1 lugar.")
    @Max(value = 20, message = "Máximo 20 lugares.")
    private Integer cupo = 4;

    @NotNull(message = "Indicá desde qué fecha.")
    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
    private LocalDate fechaDesde;

    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
    private LocalDate fechaHasta;

    /** ¿Termina el mismo día? 23:00 + 90 minutos pasaría la medianoche. */
    public boolean terminaAntesDeMedianoche() {
        return hora == null || minutos == null || duracion == null || hora * 60 + minutos + duracion < 24 * 60;
    }

    public LocalTime horaInicio() {
        return LocalTime.of(hora, minutos);
    }

    public LocalTime horaFin() {
        return horaInicio().plusMinutes(duracion);
    }

    /** Carga el formulario con un horario que ya existe, para editarlo. */
    public static AgendaForm desde(AgendaDatos a) {
        AgendaForm f = new AgendaForm();
        f.idProfesor = a.idProfesor();
        f.dias = new ArrayList<>(List.of(a.diaSemana()));
        f.hora = a.horaInicio().getHour();
        f.minutos = a.horaInicio().getMinute();
        f.duracion = (int) Duration.between(a.horaInicio(), a.horaFin()).toMinutes();
        f.cupo = a.cupo();
        f.fechaDesde = a.fechaDesde();
        f.fechaHasta = a.fechaHasta();
        return f;
    }

    /** Al editar se cambia un solo horario: el del primer (y único) día elegido. */
    public DatosAgenda aDatosDeUnDia() {
        return new DatosAgenda(idProfesor, dias.getFirst(), horaInicio(), horaFin(), cupo, fechaDesde, fechaHasta);
    }

    /** Un horario por cada día elegido. */
    public List<DatosAgenda> aDatos() {
        return dias.stream().distinct().sorted()
                .map(dia -> new DatosAgenda(idProfesor, dia, horaInicio(), horaFin(), cupo, fechaDesde, fechaHasta))
                .toList();
    }

    public Long getIdProfesor() { return idProfesor; }
    public void setIdProfesor(Long idProfesor) { this.idProfesor = idProfesor; }
    public List<DayOfWeek> getDias() { return dias; }
    public void setDias(List<DayOfWeek> dias) { this.dias = dias; }
    public Integer getHora() { return hora; }
    public void setHora(Integer hora) { this.hora = hora; }
    public Integer getMinutos() { return minutos; }
    public void setMinutos(Integer minutos) { this.minutos = minutos; }
    public Integer getDuracion() { return duracion; }
    public void setDuracion(Integer duracion) { this.duracion = duracion; }
    public Integer getCupo() { return cupo; }
    public void setCupo(Integer cupo) { this.cupo = cupo; }
    public LocalDate getFechaDesde() { return fechaDesde; }
    public void setFechaDesde(LocalDate fechaDesde) { this.fechaDesde = fechaDesde; }
    public LocalDate getFechaHasta() { return fechaHasta; }
    public void setFechaHasta(LocalDate fechaHasta) { this.fechaHasta = fechaHasta; }
}
