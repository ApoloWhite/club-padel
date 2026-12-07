package com.clubpadel.padel.agenda.internal;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalTime;

@Entity
@Table(name = "agenda")
public class Agenda {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long idAgenda;

    private Long idProfesor;          // null = todavía sin profesor

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 9)
    private DayOfWeek diaSemana;

    @Column(nullable = false)
    private LocalTime horaInicio;

    @Column(nullable = false)
    private LocalTime horaFin;

    @Column(nullable = false)
    private int cupo;

    @Column(nullable = false)
    private LocalDate fechaDesde;

    private LocalDate fechaHasta;

    protected Agenda() {
    }

    public Agenda(Long idProfesor, DayOfWeek diaSemana, LocalTime horaInicio, LocalTime horaFin, int cupo,
                  LocalDate fechaDesde, LocalDate fechaHasta) {
        this.idProfesor = idProfesor;
        this.diaSemana = diaSemana;
        this.horaInicio = horaInicio;
        this.horaFin = horaFin;
        this.cupo = cupo;
        this.fechaDesde = fechaDesde;
        this.fechaHasta = fechaHasta;
    }

    /** ¿Hay clase de esta agenda en esa fecha? Mismo día de la semana y dentro de las fechas. */
    public boolean tieneClaseEl(LocalDate fecha) {
        return fecha.getDayOfWeek() == diaSemana
                && !fecha.isBefore(fechaDesde)
                && (fechaHasta == null || !fecha.isAfter(fechaHasta));
    }

    /** ¿Se pisa con otra agenda? Mismo día, horarios cruzados y períodos que se cruzan. */
    public boolean seSuperponeCon(Agenda otra) {
        boolean horasCruzadas = horaInicio.isBefore(otra.horaFin) && otra.horaInicio.isBefore(horaFin);
        boolean fechasCruzadas = (otra.fechaHasta == null || !fechaDesde.isAfter(otra.fechaHasta))
                && (fechaHasta == null || !otra.fechaDesde.isAfter(fechaHasta));
        return diaSemana == otra.diaSemana && horasCruzadas && fechasCruzadas;
    }

    public boolean tieneProfesor() {
        return idProfesor != null;
    }

    public void asignarProfesor(Long idProfesor) {
        this.idProfesor = idProfesor;
    }

    /** Cambia el horario. Las reglas (reservas, profesor) las controla AgendaService antes de llamar. */
    public void modificar(Long idProfesor, DayOfWeek diaSemana, LocalTime horaInicio, LocalTime horaFin, int cupo,
                          LocalDate fechaDesde, LocalDate fechaHasta) {
        this.idProfesor = idProfesor;
        this.diaSemana = diaSemana;
        this.horaInicio = horaInicio;
        this.horaFin = horaFin;
        this.cupo = cupo;
        this.fechaDesde = fechaDesde;
        this.fechaHasta = fechaHasta;
    }

    /** Termina la agenda: desde esa fecha ya no hay clases. */
    public void finalizar(LocalDate ultimaFecha) {
        this.fechaHasta = ultimaFecha;
    }

    public Long getIdAgenda() { return idAgenda; }
    public Long getIdProfesor() { return idProfesor; }
    public DayOfWeek getDiaSemana() { return diaSemana; }
    public LocalTime getHoraInicio() { return horaInicio; }
    public LocalTime getHoraFin() { return horaFin; }
    public int getCupo() { return cupo; }
    public LocalDate getFechaDesde() { return fechaDesde; }
    public LocalDate getFechaHasta() { return fechaHasta; }
}
