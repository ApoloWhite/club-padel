package com.clubpadel.padel.reservas.internal;

import com.clubpadel.padel.reservas.EstadoReserva;
import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import org.springframework.data.domain.Limit;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ReservaRepository extends JpaRepository<Reserva, Long> {

    /** Lugares ocupados en una clase: todas las reservas que no están canceladas. */
    long countByIdAgendaAndFechaClaseAndEstadoNot(Long idAgenda, LocalDate fechaClase, EstadoReserva estado);

    boolean existsByIdSocioAndIdAgendaAndFechaClaseAndEstadoNot(Long idSocio, Long idAgenda, LocalDate fechaClase,
                                                                EstadoReserva estado);

    List<Reserva> findByIdAgendaInAndFechaClaseBetweenAndEstadoNot(Collection<Long> idsAgenda, LocalDate desde,
                                                                   LocalDate hasta, EstadoReserva estado);

    List<Reserva> findByIdSocioAndFechaClaseGreaterThanEqualOrderByFechaClaseAsc(Long idSocio, LocalDate desde);

    List<Reserva> findByIdSocioAndFechaClaseLessThanOrderByFechaClaseDesc(Long idSocio, LocalDate antes,
                                                                          Limit limite);

    List<Reserva> findByIdSocioAndFechaClaseAndEstado(Long idSocio, LocalDate fecha, EstadoReserva estado);

    List<Reserva> findByEstadoAndFechaClaseLessThanEqual(EstadoReserva estado, LocalDate hasta);

    List<Reserva> findByIdPlanActualAndEstado(Long idPlanActual, EstadoReserva estado);

    List<Reserva> findByIdAgendaAndFechaClaseGreaterThanEqualAndEstadoNot(Long idAgenda, LocalDate desde,
                                                                         EstadoReserva estado);

    List<Reserva> findByIdAgendaAndFechaClaseAfterAndEstado(Long idAgenda, LocalDate fecha, EstadoReserva estado);

    /**
     * Bloqueo de PostgreSQL por clase (agenda + día) hasta el fin de la transacción.
     * Si dos socios quieren el último lugar a la vez, el segundo espera al primero
     * y después ve la clase completa. Así nunca se pasa el cupo.
     */
    @Query(value = "select 1 from pg_advisory_xact_lock(cast(:idAgenda as integer), cast(:dia as integer))",
            nativeQuery = true)
    Integer bloquearClase(@Param("idAgenda") Long idAgenda, @Param("dia") long dia);
}
