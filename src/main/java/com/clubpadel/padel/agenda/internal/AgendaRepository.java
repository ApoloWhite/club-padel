package com.clubpadel.padel.agenda.internal;

import java.time.LocalDate;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface AgendaRepository extends JpaRepository<Agenda, Long> {

    List<Agenda> findAllByOrderByDiaSemanaAscHoraInicioAsc();

    List<Agenda> findByIdProfesor(Long idProfesor);

    /** Agendas que tienen al menos un día dentro del período [desde, hasta]. */
    @Query("""
            select a from Agenda a
            where a.fechaDesde <= :hasta and (a.fechaHasta is null or a.fechaHasta >= :desde)
            order by a.horaInicio
            """)
    List<Agenda> activasEntre(@Param("desde") LocalDate desde, @Param("hasta") LocalDate hasta);
}
