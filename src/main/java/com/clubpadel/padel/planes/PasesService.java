package com.clubpadel.padel.planes;

import com.clubpadel.padel.compartido.ReglaNegocioException;
import com.clubpadel.padel.planes.internal.AjustePases;
import com.clubpadel.padel.planes.internal.AjustePasesRepository;
import com.clubpadel.padel.planes.internal.Plan;
import com.clubpadel.padel.planes.internal.PlanActual;
import com.clubpadel.padel.planes.internal.PlanActualRepository;
import com.clubpadel.padel.planes.internal.PlanRepository;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * API pública de la gestión de pases: crear el plan actual de un socio,
 * descontar y devolver pases, anular y ajustar.
 */
@Service
@Transactional
public class PasesService {

    private final PlanRepository planes;
    private final PlanActualRepository planesActuales;
    private final AjustePasesRepository ajustes;
    private final ApplicationEventPublisher eventos;
    private final Clock reloj;

    public PasesService(PlanRepository planes, PlanActualRepository planesActuales, AjustePasesRepository ajustes,
                        ApplicationEventPublisher eventos, Clock reloj) {
        this.planes = planes;
        this.planesActuales = planesActuales;
        this.ajustes = ajustes;
        this.eventos = eventos;
        this.reloj = reloj;
    }

    /**
     * Crea el plan actual cuando el socio compra un plan. Regla del club:
     * el socio tiene un solo plan vigente a la vez.
     */
    public Long crearPlanActual(Long idSocio, Long codigoPlan, LocalDate fechaInicio) {
        planesActuales.bloquearSocio(idSocio);
        if (!planesActuales.vigentes(idSocio, fechaInicio).isEmpty()) {
            throw new ReglaNegocioException("El socio ya tiene un plan vigente con pases. "
                    + "Puede comprar otro cuando se le terminen o se le venza.");
        }
        Plan plan = planes.findById(codigoPlan)
                .orElseThrow(() -> new ReglaNegocioException("No existe el plan " + codigoPlan + "."));
        if (!plan.isActivo()) {
            throw new ReglaNegocioException("El plan " + plan.getNombre() + " ya no se vende.");
        }
        return planesActuales.save(new PlanActual(idSocio, plan, fechaInicio)).getIdPlanActual();
    }

    /**
     * Descuenta 1 pase del plan vigente del socio para una clase en esa fecha.
     * Si no tiene plan vigente, no puede reservar. Devuelve el idPlanActual usado.
     */
    public Long descontarPase(Long idSocio, LocalDate fechaClase) {
        PlanActual plan = planesActuales.vigentesParaDescontar(idSocio, fechaClase).stream().findFirst()
                .orElseThrow(() -> new ReglaNegocioException(
                        "No tenés un plan vigente con pases para esa fecha. Comprá un plan en el club."));
        plan.usarPase();
        return plan.getIdPlanActual();
    }

    /** Devuelve 1 pase (cuando el socio cancela a tiempo). */
    public void devolverPase(Long idPlanActual) {
        buscar(idPlanActual).devolverPases(1);
    }

    /** Anula el plan actual y avisa a los demás módulos con un evento. */
    public void anular(Long idPlanActual) {
        PlanActual plan = buscar(idPlanActual);
        plan.anular();
        eventos.publishEvent(new PlanActualAnulado(idPlanActual, plan.getIdSocio()));
    }

    /** Devolución manual de pases, con motivo obligatorio y registro de quién la hizo. */
    public void ajustar(Long idPlanActual, int cantidad, String motivo, Long idUsuario, Long idReserva) {
        if (motivo == null || motivo.isBlank()) {
            throw new ReglaNegocioException("El motivo es obligatorio.");
        }
        PlanActual plan = buscar(idPlanActual);
        if (plan.isAnulado()) {
            throw new ReglaNegocioException("No se pueden ajustar pases de un plan anulado.");
        }
        plan.devolverPases(cantidad);
        ajustes.save(new AjustePases(idPlanActual, cantidad, motivo.trim(), idUsuario,
                LocalDateTime.now(reloj), idReserva));
    }

    @Transactional(readOnly = true)
    public Optional<PlanActualDatos> planVigente(Long idSocio, LocalDate fecha) {
        return planesActuales.vigentes(idSocio, fecha).stream().findFirst().map(this::aDatos);
    }

    @Transactional(readOnly = true)
    public List<PlanActualDatos> historial(Long idSocio) {
        return planesActuales.findByIdSocioOrderByFechaInicioDesc(idSocio).stream().map(this::aDatos).toList();
    }

    @Transactional(readOnly = true)
    public List<AjusteDatos> ajustesDe(List<Long> idsPlanActual) {
        return ajustes.findByIdPlanActualInOrderByFechaHoraDesc(idsPlanActual).stream()
                .map(a -> new AjusteDatos(a.getIdAjuste(), a.getIdPlanActual(), a.getCantidad(), a.getMotivo(),
                        a.getFechaHora(), a.getIdReserva()))
                .toList();
    }

    @Transactional(readOnly = true)
    public int horasLimiteCancelacion(Long idPlanActual) {
        return buscar(idPlanActual).getPlan().getHorasLimiteCancelacion();
    }

    private PlanActualDatos aDatos(PlanActual p) {
        return new PlanActualDatos(p.getIdPlanActual(), p.getIdSocio(), p.getPlan().getCodigoPlan(),
                p.getPlan().getNombre(), p.getPasesTotales(), p.getPasesUsados(), p.getFechaInicio(),
                p.getFechaVencimiento(), p.isAnulado(), p.esVigenteEn(LocalDate.now(reloj)),
                p.getPlan().getHorasLimiteCancelacion());
    }

    private PlanActual buscar(Long idPlanActual) {
        return planesActuales.findById(idPlanActual)
                .orElseThrow(() -> new ReglaNegocioException("No existe el plan actual " + idPlanActual + "."));
    }
}
