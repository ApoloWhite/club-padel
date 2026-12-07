package com.clubpadel.padel.planes.internal;

import jakarta.persistence.LockModeType;
import java.time.LocalDate;
import java.util.List;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface PlanActualRepository extends JpaRepository<PlanActual, Long> {

    @EntityGraph(attributePaths = "plan")
    List<PlanActual> findByIdSocioOrderByFechaInicioDesc(Long idSocio);

    /** Planes que sirven en esa fecha. Por la regla del club hay como máximo uno. */
    @EntityGraph(attributePaths = "plan")
    @Query("""
            select p from PlanActual p
            where p.idSocio = :idSocio and p.anulado = false
              and p.fechaInicio <= :fecha and p.fechaVencimiento >= :fecha
              and p.pasesUsados < p.pasesTotales
            order by p.fechaVencimiento asc
            """)
    List<PlanActual> vigentes(@Param("idSocio") Long idSocio, @Param("fecha") LocalDate fecha);

    /**
     * Igual que vigentes(), pero bloquea la fila hasta que termine la transacción
     * (SELECT ... FOR UPDATE). Si el socio reserva dos clases a la vez,
     * la segunda espera a la primera y nunca se gasta un pase de más.
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            select p from PlanActual p
            where p.idSocio = :idSocio and p.anulado = false
              and p.fechaInicio <= :fecha and p.fechaVencimiento >= :fecha
              and p.pasesUsados < p.pasesTotales
            order by p.fechaVencimiento asc
            """)
    List<PlanActual> vigentesParaDescontar(@Param("idSocio") Long idSocio, @Param("fecha") LocalDate fecha);

    /**
     * Bloqueo de PostgreSQL por socio (dura hasta el fin de la transacción).
     * Evita que se le vendan dos planes al mismo socio al mismo tiempo.
     */
    @Query(value = "select 1 from pg_advisory_xact_lock(0, cast(:idSocio as integer))", nativeQuery = true)
    Integer bloquearSocio(@Param("idSocio") Long idSocio);
}
