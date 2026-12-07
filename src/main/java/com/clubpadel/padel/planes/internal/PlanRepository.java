package com.clubpadel.padel.planes.internal;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface PlanRepository extends JpaRepository<Plan, Long> {

    List<Plan> findAllByOrderByActivoDescNombreAsc();

    List<Plan> findByActivoTrueOrderByNombreAsc();
}
