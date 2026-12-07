package com.clubpadel.padel.agenda;

import com.clubpadel.padel.agenda.internal.Agenda;
import com.clubpadel.padel.agenda.internal.AgendaRepository;
import com.clubpadel.padel.compartido.ReglaNegocioException;
import com.clubpadel.padel.profesores.ProfesorService;
import java.time.Clock;
import java.time.DayOfWeek;
import java.time.format.TextStyle;
import java.util.Locale;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.stream.Collectors;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** API pública del módulo agenda. */
@Service
@Transactional
public class AgendaService {

    /** El nombre que se muestra cuando una clase todavía no tiene profesor. */
    public static final String SIN_PROFESOR = "Profesor a confirmar";

    private final AgendaRepository agendas;
    private final ProfesorService profesorService;
    private final ApplicationEventPublisher eventos;
    private final ReservasDeLaAgenda reservas;
    private final Clock reloj;

    public AgendaService(AgendaRepository agendas, ProfesorService profesorService,
                         ApplicationEventPublisher eventos, ReservasDeLaAgenda reservas, Clock reloj) {
        this.agendas = agendas;
        this.profesorService = profesorService;
        this.eventos = eventos;
        this.reservas = reservas;
        this.reloj = reloj;
    }

    /**
     * Crea un horario de clase. El profesor es opcional: se puede asignar después.
     * Si viene, se controla que trabaje en ese horario y que no tenga otra clase que se superponga.
     */
    public Long crear(DatosAgenda d) {
        validar(d);
        Agenda nueva = new Agenda(d.idProfesor(), d.diaSemana(), d.horaInicio(), d.horaFin(), d.cupo(),
                d.fechaDesde(), d.fechaHasta());
        if (nueva.tieneProfesor()) {
            controlarProfesor(d.idProfesor(), nueva);
        }
        return agendas.save(nueva).getIdAgenda();
    }

    /**
     * Crea el mismo horario en varios días (por ejemplo lunes, miércoles y viernes a las 18:00).
     * Todo o nada: si un día no se puede, no se crea ninguno, y el mensaje dice qué día falló.
     */
    public List<Long> crearVarios(List<DatosAgenda> horarios) {
        if (horarios.isEmpty()) {
            throw new ReglaNegocioException("Elegí al menos un día.");
        }
        List<Long> ids = new ArrayList<>();
        for (DatosAgenda d : horarios) {
            try {
                ids.add(crear(d));
            } catch (ReglaNegocioException e) {
                throw new ReglaNegocioException(nombreDia(d.diaSemana()) + ": " + e.getMessage());
            }
        }
        return ids;
    }

    private static String nombreDia(DayOfWeek dia) {
        String nombre = dia.getDisplayName(TextStyle.FULL, Locale.forLanguageTag("es-AR"));
        return nombre.substring(0, 1).toUpperCase() + nombre.substring(1);
    }

    /**
     * Cambia un horario que ya existe. Devuelve cuántos socios hay anotados de hoy en adelante
     * (mantienen su reserva con el horario nuevo). Si hay anotados, no se puede:
     * - cambiar el día (sus reservas quedarían en un día sin clase);
     * - bajar el cupo por debajo de los anotados de una clase;
     * - dejar alguna de esas clases fuera de las fechas (para eso está "Finalizar", que devuelve los pases).
     */
    public long editar(Long idAgenda, DatosAgenda d) {
        validar(d);
        Agenda agenda = buscar(idAgenda);
        Map<LocalDate, Long> anotados = reservas.anotadosPorFecha(idAgenda, LocalDate.now(reloj));
        if (!anotados.isEmpty()) {
            if (d.diaSemana() != agenda.getDiaSemana()) {
                throw new ReglaNegocioException("Esta clase tiene socios anotados: no se puede cambiar el día. "
                        + "Finalizala y creá un horario nuevo.");
            }
            long maximo = anotados.values().stream().mapToLong(Long::longValue).max().orElse(0);
            if (d.cupo() < maximo) {
                throw new ReglaNegocioException("Hay una clase con " + maximo
                        + " socios anotados: el cupo no puede ser menor que " + maximo + ".");
            }
            for (LocalDate fecha : anotados.keySet()) {
                if (fecha.isBefore(d.fechaDesde()) || (d.fechaHasta() != null && fecha.isAfter(d.fechaHasta()))) {
                    throw new ReglaNegocioException("La clase del " + fecha.getDayOfMonth() + "/" + fecha.getMonthValue()
                            + " tiene socios anotados y quedaría fuera de las fechas. "
                            + "Para terminar antes, usá Finalizar: cancela esas reservas y devuelve los pases.");
                }
            }
        }
        agenda.modificar(d.idProfesor(), d.diaSemana(), d.horaInicio(), d.horaFin(), d.cupo(),
                d.fechaDesde(), d.fechaHasta());
        if (agenda.tieneProfesor()) {
            controlarProfesor(d.idProfesor(), agenda);   // si falla, la transacción deshace el cambio
        }
        return anotados.values().stream().mapToLong(Long::longValue).sum();
    }

    /** Socios anotados de hoy en adelante en esa agenda (para avisar antes de editar). */
    @Transactional(readOnly = true)
    public long anotadosDesdeHoy(Long idAgenda) {
        return reservas.anotadosPorFecha(idAgenda, LocalDate.now(reloj)).values().stream()
                .mapToLong(Long::longValue).sum();
    }

    @Transactional(readOnly = true)
    public Optional<AgendaDatos> porId(Long idAgenda) {
        return Optional.ofNullable(porIds(List.of(idAgenda)).get(idAgenda));
    }

    /** Le asigna un profesor a una clase que todavía no tiene. Mismas reglas que al crear. */
    public void asignarProfesor(Long idAgenda, Long idProfesor) {
        if (idProfesor == null) {
            throw new ReglaNegocioException("Elegí un profesor.");
        }
        Agenda agenda = buscar(idAgenda);
        if (agenda.tieneProfesor()) {
            throw new ReglaNegocioException("Esa clase ya tiene profesor.");
        }
        controlarProfesor(idProfesor, agenda);
        agenda.asignarProfesor(idProfesor);
    }

    /** El profesor existe, está activo, trabaja en ese horario y no tiene otra clase que se pise. */
    private void controlarProfesor(Long idProfesor, Agenda agenda) {
        var profesor = profesorService.porId(idProfesor)
                .orElseThrow(() -> new ReglaNegocioException("No existe el profesor."));
        if (!profesor.activo()) {
            throw new ReglaNegocioException("El profesor está dado de baja.");
        }
        if (!profesorService.trabajaEn(idProfesor, agenda.getDiaSemana(), agenda.getHoraInicio(),
                agenda.getHoraFin())) {
            throw new ReglaNegocioException("Ese horario no está dentro de la disponibilidad de "
                    + profesor.nombreCompleto() + ".");
        }
        boolean seSuperpone = agendas.findByIdProfesor(idProfesor).stream()
                .filter(otra -> !Objects.equals(otra.getIdAgenda(), agenda.getIdAgenda()))  // al editar, no consigo misma
                .anyMatch(agenda::seSuperponeCon);
        if (seSuperpone) {
            throw new ReglaNegocioException(profesor.nombreCompleto() + " ya tiene una clase que se superpone.");
        }
    }

    /**
     * Termina una agenda: la última clase es la de esa fecha. Publica un evento
     * para que el módulo reservas cancele las reservas posteriores y devuelva sus pases.
     */
    public void finalizar(Long idAgenda, LocalDate ultimaFecha) {
        Agenda agenda = buscar(idAgenda);
        if (ultimaFecha == null || ultimaFecha.isBefore(agenda.getFechaDesde())) {
            throw new ReglaNegocioException("La fecha de fin no puede ser anterior al inicio de la agenda.");
        }
        if (ultimaFecha.isBefore(LocalDate.now(reloj).minusDays(1))) {
            throw new ReglaNegocioException("La fecha de fin no puede ser anterior a ayer.");
        }
        agenda.finalizar(ultimaFecha);
        eventos.publishEvent(new AgendaFinalizada(idAgenda, ultimaFecha));
    }

    @Transactional(readOnly = true)
    public List<AgendaDatos> listar() {
        List<Agenda> todas = agendas.findAllByOrderByDiaSemanaAscHoraInicioAsc();
        Map<Long, String> profesores = nombresDeProfesores(todas);
        return todas.stream().map(a -> new AgendaDatos(a.getIdAgenda(), a.getIdProfesor(),
                nombre(profesores, a), a.getDiaSemana(), a.getHoraInicio(), a.getHoraFin(),
                a.getCupo(), a.getFechaDesde(), a.getFechaHasta())).toList();
    }

    /** Los datos de varias agendas a la vez, sin importar si siguen vigentes (para el historial). */
    @Transactional(readOnly = true)
    public Map<Long, AgendaDatos> porIds(Collection<Long> idsAgenda) {
        List<Agenda> lista = agendas.findAllById(idsAgenda);
        Map<Long, String> profesores = nombresDeProfesores(lista);
        return lista.stream().collect(Collectors.toMap(Agenda::getIdAgenda, a -> new AgendaDatos(a.getIdAgenda(),
                a.getIdProfesor(), nombre(profesores, a), a.getDiaSemana(), a.getHoraInicio(),
                a.getHoraFin(), a.getCupo(), a.getFechaDesde(), a.getFechaHasta())));
    }

    /** Todas las clases entre dos fechas (inclusive), ordenadas por fecha y hora. */
    @Transactional(readOnly = true)
    public List<ClaseDatos> clasesEntre(LocalDate desde, LocalDate hasta) {
        List<Agenda> activas = agendas.activasEntre(desde, hasta);
        Map<Long, String> profesores = nombresDeProfesores(activas);
        List<ClaseDatos> clases = new ArrayList<>();
        for (LocalDate fecha = desde; !fecha.isAfter(hasta); fecha = fecha.plusDays(1)) {
            for (Agenda a : activas) {
                if (a.tieneClaseEl(fecha)) {
                    clases.add(aClase(a, fecha, nombre(profesores, a)));
                }
            }
        }
        clases.sort(Comparator.comparing(ClaseDatos::inicio));
        return clases;
    }

    /** La clase de una agenda en una fecha, si existe. */
    @Transactional(readOnly = true)
    public Optional<ClaseDatos> clase(Long idAgenda, LocalDate fecha) {
        return agendas.findById(idAgenda)
                .filter(a -> a.tieneClaseEl(fecha))
                .map(a -> aClase(a, fecha, nombre(nombresDeProfesores(List.of(a)), a)));
    }

    @Transactional(readOnly = true)
    public LocalDate hoy() {
        return LocalDate.now(reloj);
    }

    private static ClaseDatos aClase(Agenda a, LocalDate fecha, String profesor) {
        return new ClaseDatos(a.getIdAgenda(), fecha, a.getHoraInicio(), a.getHoraFin(), a.getCupo(),
                a.getIdProfesor(), profesor);
    }

    /** Los nombres de los profesores de esas agendas (las que no tienen profesor se saltean). */
    private Map<Long, String> nombresDeProfesores(Collection<Agenda> lista) {
        return profesorService.nombres(lista.stream().filter(Agenda::tieneProfesor)
                .map(Agenda::getIdProfesor).distinct().toList());
    }

    private static String nombre(Map<Long, String> profesores, Agenda a) {
        return a.tieneProfesor() ? profesores.get(a.getIdProfesor()) : SIN_PROFESOR;
    }

    private Agenda buscar(Long idAgenda) {
        return agendas.findById(idAgenda)
                .orElseThrow(() -> new ReglaNegocioException("No existe la agenda " + idAgenda + "."));
    }

    private static void validar(DatosAgenda d) {
        if (d.diaSemana() == null || d.horaInicio() == null || d.horaFin() == null || d.fechaDesde() == null) {
            throw new ReglaNegocioException("Completá día, horario y fecha de inicio.");
        }
        if (!d.horaFin().isAfter(d.horaInicio())) {
            throw new ReglaNegocioException("La hora de fin tiene que ser posterior a la de inicio.");
        }
        if (d.cupo() <= 0) {
            throw new ReglaNegocioException("El cupo tiene que ser mayor que 0.");
        }
        if (d.fechaHasta() != null && d.fechaHasta().isBefore(d.fechaDesde())) {
            throw new ReglaNegocioException("La fecha de fin no puede ser anterior a la de inicio.");
        }
    }
}
