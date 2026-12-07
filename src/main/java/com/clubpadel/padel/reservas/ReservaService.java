package com.clubpadel.padel.reservas;

import com.clubpadel.padel.agenda.AgendaDatos;
import com.clubpadel.padel.agenda.AgendaFinalizada;
import com.clubpadel.padel.agenda.AgendaService;
import com.clubpadel.padel.agenda.ClaseDatos;
import com.clubpadel.padel.cobros.CobroService;
import com.clubpadel.padel.compartido.ReglaNegocioException;
import com.clubpadel.padel.planes.PasesService;
import com.clubpadel.padel.planes.PlanActualAnulado;
import com.clubpadel.padel.reservas.internal.Reserva;
import com.clubpadel.padel.reservas.internal.ReservaRepository;
import com.clubpadel.padel.socios.SocioDatos;
import com.clubpadel.padel.socios.SocioService;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.stream.Collectors;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.event.EventListener;
import org.springframework.data.domain.Limit;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Las reglas de las reservas. Es el módulo que une a los demás:
 * agenda (qué clases hay), planes (los pases), cobros (cuotas vencidas) y socios.
 */
@Service
@Transactional
public class ReservaService {

    private static final Logger log = LoggerFactory.getLogger(ReservaService.class);

    private final ReservaRepository reservas;
    private final AgendaService agendaService;
    private final PasesService pasesService;
    private final CobroService cobroService;
    private final SocioService socioService;
    private final Clock reloj;

    public ReservaService(ReservaRepository reservas, AgendaService agendaService, PasesService pasesService,
                          CobroService cobroService, SocioService socioService, Clock reloj) {
        this.reservas = reservas;
        this.agendaService = agendaService;
        this.pasesService = pasesService;
        this.cobroService = cobroService;
        this.socioService = socioService;
        this.reloj = reloj;
    }

    // ------------------------------------------------------------------ reservar y cancelar

    /**
     * Reserva una clase y descuenta un pase. Revisa, en este orden:
     * que la clase exista y no haya empezado, que no deba cuotas vencidas,
     * que no esté anotado, que haya cupo y que tenga un plan vigente con pases.
     */
    public Long reservar(Long idSocio, Long idAgenda, LocalDate fecha) {
        ClaseDatos clase = agendaService.clase(idAgenda, fecha)
                .orElseThrow(() -> new ReglaNegocioException("Esa clase no existe."));
        LocalDateTime ahora = LocalDateTime.now(reloj);
        if (!clase.inicio().isAfter(ahora)) {
            throw new ReglaNegocioException("Esa clase ya empezó.");
        }
        if (cobroService.tieneCuotaVencida(idSocio)) {
            throw new ReglaNegocioException("Tenés una cuota vencida sin pagar. Pasá por el club para regularizarla.");
        }

        reservas.bloquearClase(idAgenda, fecha.toEpochDay());

        if (reservas.existsByIdSocioAndIdAgendaAndFechaClaseAndEstadoNot(idSocio, idAgenda, fecha,
                EstadoReserva.CANCELADA)) {
            throw new ReglaNegocioException("Ya estás anotado en esa clase.");
        }
        long ocupados = reservas.countByIdAgendaAndFechaClaseAndEstadoNot(idAgenda, fecha, EstadoReserva.CANCELADA);
        if (ocupados >= clase.cupo()) {
            throw new ReglaNegocioException("La clase está completa.");
        }
        Long idPlanActual = pasesService.descontarPase(idSocio, fecha);
        return reservas.save(new Reserva(idSocio, idAgenda, fecha, idPlanActual, ahora)).getIdReserva();
    }

    /**
     * El socio cancela su reserva. Si lo hace con la anticipación que pide su plan
     * (horasLimiteCancelacion), se le devuelve el pase. Devuelve true si se devolvió.
     */
    public boolean cancelar(Long idSocio, Long idReserva) {
        Reserva reserva = reservas.findById(idReserva)
                .orElseThrow(() -> new ReglaNegocioException("Esa reserva no existe."));
        if (!reserva.getIdSocio().equals(idSocio)) {
            // Sin este control, cualquiera podría cancelar reservas ajenas cambiando el número.
            throw new ReglaNegocioException("Esa reserva no es tuya.");
        }
        LocalDateTime inicio = inicioDe(reserva);
        LocalDateTime ahora = LocalDateTime.now(reloj);
        if (!inicio.isAfter(ahora)) {
            throw new ReglaNegocioException("No se puede cancelar una clase que ya empezó.");
        }
        reserva.cancelar();
        boolean devuelve = devuelvePase(reserva, inicio, ahora);
        if (devuelve) {
            pasesService.devolverPase(reserva.getIdPlanActual());
        }
        return devuelve;
    }

    // ------------------------------------------------------------------ ingreso en la cancha

    /**
     * El socio escribe su DNI en la pantalla de la cancha antes de que empiece la clase.
     * Se marca PRESENTE su próxima reserva de hoy. El pase ya se había descontado al reservar.
     */
    public ResultadoIngreso registrarIngreso(String dni) {
        if (dni == null || dni.isBlank()) {
            return ResultadoIngreso.error("Escribí tu DNI", "Usá el teclado de la pantalla.");
        }
        List<SocioDatos> encontrados = socioService.porDni(dni);
        if (encontrados.isEmpty()) {
            return ResultadoIngreso.error("DNI no encontrado", "Revisá el número o hablá con tu profesor.");
        }
        if (encontrados.size() > 1) {
            return ResultadoIngreso.error("Hay más de un socio con ese número", "Hablá con tu profesor.");
        }
        SocioDatos socio = encontrados.getFirst();
        LocalDate hoy = LocalDate.now(reloj);
        LocalDateTime ahora = LocalDateTime.now(reloj);

        List<Reserva> deHoy = reservas.findByIdSocioAndFechaClaseAndEstado(socio.idSocio(), hoy,
                EstadoReserva.RESERVADA);
        Map<Long, AgendaDatos> agendas = agendaService.porIds(deHoy.stream().map(Reserva::getIdAgenda).toList());
        Optional<Reserva> proxima = deHoy.stream()
                .filter(r -> LocalDateTime.of(hoy, agendas.get(r.getIdAgenda()).horaInicio()).isAfter(ahora))
                .min(Comparator.comparing(r -> agendas.get(r.getIdAgenda()).horaInicio()));

        if (proxima.isEmpty()) {
            return ResultadoIngreso.error(socio.nombre() + ", no tenés una clase por empezar hoy",
                    "El ingreso se registra antes de que empiece la clase.");
        }
        Reserva reserva = proxima.get();
        reserva.marcarPresente();
        AgendaDatos agenda = agendas.get(reserva.getIdAgenda());
        String pases = pasesService.planVigente(socio.idSocio(), hoy)
                .map(p -> " Te quedan " + p.pasesRestantes() + " pases.").orElse(" No te quedan pases.");
        return new ResultadoIngreso(true, "¡Hola, " + socio.nombre() + "!",
                "Clase de " + agenda.horaInicio() + (agenda.tieneProfesor() ? " con " + agenda.profesor() : "")
                        + "." + pases);
    }

    // ------------------------------------------------------------------ automático y eventos

    /**
     * Al llegar la hora de inicio, toda reserva que sigue en RESERVADA (el socio
     * no ingresó su DNI) pasa a AUSENTE. El pase ya estaba descontado.
     * La llama TareaAusentes cada minuto.
     */
    public int marcarAusentes() {
        LocalDateTime ahora = LocalDateTime.now(reloj);
        List<Reserva> pendientes = reservas.findByEstadoAndFechaClaseLessThanEqual(EstadoReserva.RESERVADA,
                ahora.toLocalDate());
        Map<Long, AgendaDatos> agendas = agendaService.porIds(
                pendientes.stream().map(Reserva::getIdAgenda).distinct().toList());
        int marcadas = 0;
        for (Reserva r : pendientes) {
            LocalDateTime inicio = LocalDateTime.of(r.getFechaClase(), agendas.get(r.getIdAgenda()).horaInicio());
            if (!inicio.isAfter(ahora)) {
                r.marcarAusente();
                marcadas++;
            }
        }
        if (marcadas > 0) {
            log.info("{} reservas pasaron a AUSENTE", marcadas);
        }
        return marcadas;
    }

    /** Se anuló un plan actual (por ejemplo, se anuló su cobro): se cancelan sus reservas pendientes. */
    @EventListener
    void alAnularPlanActual(PlanActualAnulado evento) {
        List<Reserva> pendientes = reservas.findByIdPlanActualAndEstado(evento.idPlanActual(),
                EstadoReserva.RESERVADA);
        pendientes.forEach(Reserva::cancelar);
        log.info("Plan actual {} anulado: {} reservas canceladas", evento.idPlanActual(), pendientes.size());
    }

    /** Se finalizó una agenda: las reservas posteriores se cancelan y se devuelven sus pases. */
    @EventListener
    void alFinalizarAgenda(AgendaFinalizada evento) {
        List<Reserva> afectadas = reservas.findByIdAgendaAndFechaClaseAfterAndEstado(evento.idAgenda(),
                evento.ultimaFecha(), EstadoReserva.RESERVADA);
        for (Reserva r : afectadas) {
            r.cancelar();
            pasesService.devolverPase(r.getIdPlanActual());
        }
    }

    // ------------------------------------------------------------------ consultas para las pantallas

    /** Clases de los próximos días con sus lugares libres, para que el socio elija. */
    @Transactional(readOnly = true)
    public List<ClaseParaReservar> clasesDisponibles(Long idSocio, int dias) {
        LocalDateTime ahora = LocalDateTime.now(reloj);
        LocalDate desde = ahora.toLocalDate();
        LocalDate hasta = desde.plusDays(dias - 1L);
        List<ClaseDatos> clases = agendaService.clasesEntre(desde, hasta).stream()
                .filter(c -> c.inicio().isAfter(ahora))
                .toList();
        List<Reserva> activas = reservas.findByIdAgendaInAndFechaClaseBetweenAndEstadoNot(
                clases.stream().map(ClaseDatos::idAgenda).distinct().toList(), desde, hasta, EstadoReserva.CANCELADA);
        return clases.stream().map(c -> {
            List<Reserva> deLaClase = activas.stream()
                    .filter(r -> r.getIdAgenda().equals(c.idAgenda()) && r.getFechaClase().equals(c.fecha()))
                    .toList();
            boolean mia = deLaClase.stream().anyMatch(r -> r.getIdSocio().equals(idSocio));
            return new ClaseParaReservar(c, Math.max(0, c.cupo() - deLaClase.size()), mia);
        }).toList();
    }

    /** Reservas de hoy en adelante del socio. */
    @Transactional(readOnly = true)
    public List<ReservaDatos> proximas(Long idSocio) {
        LocalDate hoy = LocalDate.now(reloj);
        return aDatos(reservas.findByIdSocioAndFechaClaseGreaterThanEqualOrderByFechaClaseAsc(idSocio, hoy)).stream()
                .sorted(Comparator.comparing(ReservaDatos::fechaClase).thenComparing(ReservaDatos::horaInicio))
                .toList();
    }

    /** Las últimas reservas pasadas del socio. */
    @Transactional(readOnly = true)
    public List<ReservaDatos> historial(Long idSocio, int cantidad) {
        LocalDate hoy = LocalDate.now(reloj);
        return aDatos(reservas.findByIdSocioAndFechaClaseLessThanOrderByFechaClaseDesc(idSocio, hoy,
                Limit.of(cantidad)));
    }

    /** Las clases de un día con sus anotados. Si se indica profesor, solo las suyas. */
    @Transactional(readOnly = true)
    public List<ClaseConAnotados> clasesConAnotados(LocalDate fecha, Long idProfesor) {
        List<ClaseDatos> clases = agendaService.clasesEntre(fecha, fecha).stream()
                .filter(c -> idProfesor == null || idProfesor.equals(c.idProfesor()))   // así no falla si la clase no tiene profesor
                .toList();
        List<Reserva> delDia = reservas.findByIdAgendaInAndFechaClaseBetweenAndEstadoNot(
                clases.stream().map(ClaseDatos::idAgenda).toList(), fecha, fecha, EstadoReserva.CANCELADA);
        Map<Long, String> nombres = socioService.nombres(delDia.stream().map(Reserva::getIdSocio).distinct().toList());
        List<ClaseConAnotados> resultado = new ArrayList<>();
        for (ClaseDatos c : clases) {
            List<ClaseConAnotados.Anotado> anotados = delDia.stream()
                    .filter(r -> r.getIdAgenda().equals(c.idAgenda()))
                    .map(r -> new ClaseConAnotados.Anotado(r.getIdReserva(), nombres.get(r.getIdSocio()),
                            r.getEstado()))
                    .sorted(Comparator.comparing(ClaseConAnotados.Anotado::socio))
                    .toList();
            resultado.add(new ClaseConAnotados(c, anotados));
        }
        return resultado;
    }

    // ------------------------------------------------------------------ ayudas internas

    private List<ReservaDatos> aDatos(List<Reserva> lista) {
        Map<Long, AgendaDatos> agendas = agendaService.porIds(
                lista.stream().map(Reserva::getIdAgenda).distinct().toList());
        Map<Long, Integer> horasLimite = lista.stream()
                .filter(Reserva::estaReservada)
                .map(Reserva::getIdPlanActual).distinct()
                .collect(Collectors.toMap(id -> id, pasesService::horasLimiteCancelacion));
        LocalDateTime ahora = LocalDateTime.now(reloj);
        return lista.stream().map(r -> {
            AgendaDatos a = agendas.get(r.getIdAgenda());
            LocalDateTime inicio = LocalDateTime.of(r.getFechaClase(), a.horaInicio());
            boolean cancelable = r.estaReservada() && inicio.isAfter(ahora);
            boolean devuelve = cancelable
                    && !ahora.isAfter(inicio.minusHours(Objects.requireNonNullElse(horasLimite.get(r.getIdPlanActual()), 0)));
            return new ReservaDatos(r.getIdReserva(), r.getIdSocio(), r.getIdAgenda(), r.getFechaClase(),
                    a.horaInicio(), a.horaFin(), a.profesor(), r.getEstado(), cancelable, devuelve);
        }).toList();
    }

    private LocalDateTime inicioDe(Reserva reserva) {
        AgendaDatos agenda = agendaService.porIds(List.of(reserva.getIdAgenda())).get(reserva.getIdAgenda());
        return LocalDateTime.of(reserva.getFechaClase(), agenda.horaInicio());
    }

    /** Se devuelve el pase si se cancela con al menos horasLimiteCancelacion de anticipación. */
    private boolean devuelvePase(Reserva reserva, LocalDateTime inicio, LocalDateTime ahora) {
        int horas = pasesService.horasLimiteCancelacion(reserva.getIdPlanActual());
        return !ahora.isAfter(inicio.minusHours(horas));
    }
}
