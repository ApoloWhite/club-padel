package com.clubpadel.padel.cobros;

import com.clubpadel.padel.cobros.internal.Cobro;
import com.clubpadel.padel.cobros.internal.CobroRepository;
import com.clubpadel.padel.cobros.internal.Pago;
import com.clubpadel.padel.cobros.internal.PagoRepository;
import com.clubpadel.padel.compartido.ReglaNegocioException;
import com.clubpadel.padel.planes.PasesService;
import com.clubpadel.padel.planes.PlanDatos;
import com.clubpadel.padel.planes.PlanService;
import com.clubpadel.padel.socios.SocioService;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Limit;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** API pública del módulo cobros. */
@Service
@Transactional
public class CobroService {

    private final CobroRepository cobros;
    private final PagoRepository pagos;
    private final PlanService planService;
    private final PasesService pasesService;
    private final SocioService socioService;
    private final Clock reloj;

    public CobroService(CobroRepository cobros, PagoRepository pagos, PlanService planService,
                        PasesService pasesService, SocioService socioService, Clock reloj) {
        this.cobros = cobros;
        this.pagos = pagos;
        this.planService = planService;
        this.pasesService = pasesService;
        this.socioService = socioService;
        this.reloj = reloj;
    }

    /**
     * El socio compra un plan: en una sola transacción se crea su PlanActual
     * (módulo planes) y el Cobro con sus cuotas. La primera cuota se paga en el momento.
     * Si algo falla, no se guarda nada.
     */
    public Long registrarCompra(Long idSocio, Long codigoPlan, int cantidadCuotas,
                                MedioPago medioPrimeraCuota, Long idCajero) {
        var socio = socioService.porId(idSocio)
                .orElseThrow(() -> new ReglaNegocioException("No existe el socio " + idSocio + "."));
        if (!socio.activo()) {
            throw new ReglaNegocioException("El socio está dado de baja.");
        }
        PlanDatos plan = planService.porCodigo(codigoPlan)
                .orElseThrow(() -> new ReglaNegocioException("No existe el plan " + codigoPlan + "."));
        LocalDateTime ahora = LocalDateTime.now(reloj);

        Long idPlanActual = pasesService.crearPlanActual(idSocio, codigoPlan, ahora.toLocalDate());

        String descripcion = plan.nombre() + " · " + plan.cantidadPases() + " pases · "
                + plan.diasVigencia() + " días" + (cantidadCuotas > 1 ? " · " + cantidadCuotas + " cuotas" : "");
        Cobro cobro = new Cobro(idSocio, idPlanActual, codigoPlan, idCajero, ahora, descripcion,
                plan.precio(), cantidadCuotas);
        cobro.getPagos().getFirst().pagar(medioPrimeraCuota, idCajero, ahora);
        return cobros.save(cobro).getCodigoCobro();
    }

    /** Registra el pago de una cuota pendiente. */
    public void registrarPago(Long idPago, MedioPago medio, Long idCajero) {
        Pago pago = pagos.findById(idPago)
                .orElseThrow(() -> new ReglaNegocioException("No existe la cuota " + idPago + "."));
        if (pago.getCobro().isAnulado()) {
            throw new ReglaNegocioException("El cobro está anulado.");
        }
        pago.pagar(medio, idCajero, LocalDateTime.now(reloj));
    }

    /**
     * Anula el cobro y su PlanActual. El módulo planes publica el evento
     * PlanActualAnulado y el módulo reservas cancela las reservas pendientes.
     */
    public void anular(Long codigoCobro) {
        Cobro cobro = buscar(codigoCobro);
        cobro.anular();
        pasesService.anular(cobro.getIdPlanActual());
    }

    /** Regla del club: con una cuota vencida sin pagar no se puede reservar. */
    @Transactional(readOnly = true)
    public boolean tieneCuotaVencida(Long idSocio) {
        return pagos.tieneCuotaVencida(idSocio, LocalDate.now(reloj));
    }

    @Transactional(readOnly = true)
    public List<CuotaDatos> cuotasPendientes(Long idSocio) {
        LocalDate hoy = LocalDate.now(reloj);
        return pagos.pendientesDelSocio(idSocio).stream().map(p -> aDatos(p, hoy)).toList();
    }

    /** Las cuotas vencidas sin pagar de todos los socios: para el panel del admin. */
    @Transactional(readOnly = true)
    public List<CuotaDatos> cuotasVencidas() {
        LocalDate hoy = LocalDate.now(reloj);
        return pagos.vencidas(hoy).stream().map(p -> aDatos(p, hoy)).toList();
    }

    /** Lo que entró a caja (cuotas pagadas) desde el primer día del mes hasta ahora. */
    @Transactional(readOnly = true)
    public BigDecimal cobradoEsteMes() {
        LocalDate hoy = LocalDate.now(reloj);
        return pagos.cobradoEntre(hoy.withDayOfMonth(1).atStartOfDay(), hoy.plusDays(1).atStartOfDay());
    }

    @Transactional(readOnly = true)
    public List<CobroDatos> ultimos(int cantidad) {
        return cobros.findAllByOrderByFechaHoraCobroDesc(Limit.of(cantidad)).stream().map(this::aDatos).toList();
    }

    @Transactional(readOnly = true)
    public List<CobroDatos> delSocio(Long idSocio) {
        return cobros.findByIdSocioOrderByFechaHoraCobroDesc(idSocio).stream().map(this::aDatos).toList();
    }

    @Transactional(readOnly = true)
    public Optional<CobroDatos> porCodigo(Long codigoCobro) {
        return cobros.findById(codigoCobro).map(this::aDatos);
    }

    private CobroDatos aDatos(Cobro c) {
        LocalDate hoy = LocalDate.now(reloj);
        return new CobroDatos(c.getCodigoCobro(), c.getIdSocio(), c.getIdPlanActual(), c.getCodigoPlan(),
                c.getFechaHoraCobro(), c.getDescripcion(), c.getMontoTotal(), c.getCantidadCuotas(),
                c.isAnulado(), c.getSaldo(), c.getPagos().stream().map(p -> aDatos(p, hoy)).toList());
    }

    private static CuotaDatos aDatos(Pago p, LocalDate hoy) {
        return new CuotaDatos(p.getIdPago(), p.getCobro().getCodigoCobro(), p.getNumeroCuota(),
                p.getCobro().getCantidadCuotas(), p.getMonto(), p.getFechaVencimientoCuota(), p.getFechaPago(),
                p.getMedioPago(), p.estaVencida(hoy), p.getCobro().getIdSocio());
    }

    private Cobro buscar(Long codigoCobro) {
        return cobros.findById(codigoCobro)
                .orElseThrow(() -> new ReglaNegocioException("No existe el cobro " + codigoCobro + "."));
    }
}
