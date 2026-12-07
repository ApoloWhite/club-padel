package com.clubpadel.padel.cobros.internal;

import java.util.List;
import org.springframework.data.domain.Limit;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

public interface CobroRepository extends JpaRepository<Cobro, Long> {

    @EntityGraph(attributePaths = "pagos")
    List<Cobro> findAllByOrderByFechaHoraCobroDesc(Limit limite);

    @EntityGraph(attributePaths = "pagos")
    List<Cobro> findByIdSocioOrderByFechaHoraCobroDesc(Long idSocio);
}
