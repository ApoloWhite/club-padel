package com.clubpadel.padel.planes.internal;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AjustePasesRepository extends JpaRepository<AjustePases, Long> {

    List<AjustePases> findByIdPlanActualInOrderByFechaHoraDesc(List<Long> idsPlanActual);
}
