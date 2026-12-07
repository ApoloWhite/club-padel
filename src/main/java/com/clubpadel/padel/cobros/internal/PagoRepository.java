package com.clubpadel.padel.cobros.internal;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface PagoRepository extends JpaRepository<Pago, Long> {

    /** Cuotas sin pagar de cobros no anulados de un socio. */
    @Query("""
            select p from Pago p join fetch p.cobro c
            where c.idSocio = :idSocio and c.anulado = false and p.fechaPago is null
            order by p.fechaVencimientoCuota
            """)
    List<Pago> pendientesDelSocio(@Param("idSocio") Long idSocio);

    @Query("""
            select p from Pago p join fetch p.cobro c
            where c.anulado = false and p.fechaPago is null and p.fechaVencimientoCuota < :hoy
            order by p.fechaVencimientoCuota
            """)
    List<Pago> vencidas(@Param("hoy") LocalDate hoy);

    /** coalesce: si no hubo pagos, sum da null; así devuelve 0. */
    @Query("""
            select coalesce(sum(p.monto), 0) from Pago p
            where p.cobro.anulado = false and p.fechaPago >= :desde and p.fechaPago < :hasta
            """)
    BigDecimal cobradoEntre(@Param("desde") LocalDateTime desde, @Param("hasta") LocalDateTime hasta);

    @Query("""
            select count(p) > 0 from Pago p
            where p.cobro.idSocio = :idSocio and p.cobro.anulado = false
              and p.fechaPago is null and p.fechaVencimientoCuota < :hoy
            """)
    boolean tieneCuotaVencida(@Param("idSocio") Long idSocio, @Param("hoy") LocalDate hoy);
}
