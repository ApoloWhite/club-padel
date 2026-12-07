package com.clubpadel.padel.planes;

import com.clubpadel.padel.compartido.ReglaNegocioException;
import com.clubpadel.padel.planes.internal.Plan;
import com.clubpadel.padel.planes.internal.PlanRepository;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** API pública del catálogo de planes. */
@Service
@Transactional
public class PlanService {

    private final PlanRepository planes;
    private final Clock reloj;

    public PlanService(PlanRepository planes, Clock reloj) {
        this.planes = planes;
        this.reloj = reloj;
    }

    public Long crear(DatosPlan datos) {
        validar(datos);
        Plan plan = new Plan(LocalDateTime.now(reloj));
        aplicar(plan, datos);
        return planes.save(plan).getCodigoPlan();
    }

    /** Cambiar un plan no afecta a los planes ya vendidos: PlanActual y Cobro copiaron sus datos. */
    public void actualizar(Long codigoPlan, DatosPlan datos) {
        validar(datos);
        aplicar(buscar(codigoPlan), datos);
    }

    /** Un plan no se borra (tiene ventas): se deja de vender. */
    public void cambiarActivo(Long codigoPlan, boolean activo) {
        buscar(codigoPlan).setActivo(activo);
    }

    @Transactional(readOnly = true)
    public List<PlanDatos> listar() {
        return planes.findAllByOrderByActivoDescNombreAsc().stream().map(PlanService::aDatos).toList();
    }

    @Transactional(readOnly = true)
    public List<PlanDatos> activos() {
        return planes.findByActivoTrueOrderByNombreAsc().stream().map(PlanService::aDatos).toList();
    }

    @Transactional(readOnly = true)
    public Optional<PlanDatos> porCodigo(Long codigoPlan) {
        return planes.findById(codigoPlan).map(PlanService::aDatos);
    }

    static PlanDatos aDatos(Plan p) {
        return new PlanDatos(p.getCodigoPlan(), p.getNombre(), p.getDescripcion(), p.getCantidadPases(),
                p.getDiasVigencia(), p.getHorasLimiteCancelacion(), p.getPrecio(), p.isActivo());
    }

    private Plan buscar(Long codigoPlan) {
        return planes.findById(codigoPlan)
                .orElseThrow(() -> new ReglaNegocioException("No existe el plan " + codigoPlan + "."));
    }

    private static void aplicar(Plan plan, DatosPlan d) {
        plan.actualizar(d.nombre().trim(), d.descripcion(), d.cantidadPases(), d.diasVigencia(),
                d.horasLimiteCancelacion(), d.precio());
    }

    private static void validar(DatosPlan d) {
        if (d.nombre() == null || d.nombre().isBlank()) {
            throw new ReglaNegocioException("El nombre del plan es obligatorio.");
        }
        if (d.cantidadPases() <= 0 || d.diasVigencia() <= 0) {
            throw new ReglaNegocioException("La cantidad de pases y los días de vigencia tienen que ser mayores que 0.");
        }
        if (d.horasLimiteCancelacion() < 0) {
            throw new ReglaNegocioException("Las horas para cancelar no pueden ser negativas.");
        }
        if (d.precio() == null || d.precio().compareTo(BigDecimal.ZERO) < 0) {
            throw new ReglaNegocioException("El precio no puede ser negativo.");
        }
    }
}
