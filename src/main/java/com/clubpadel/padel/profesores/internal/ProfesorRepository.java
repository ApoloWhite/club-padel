package com.clubpadel.padel.profesores.internal;

import com.clubpadel.padel.compartido.TipoDni;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ProfesorRepository extends JpaRepository<Profesor, Long> {

    List<Profesor> findAllByOrderByApellidoAscNombreAsc();

    Optional<Profesor> findByIdUsuario(Long idUsuario);

    boolean existsByTipoDniAndDni(TipoDni tipoDni, String dni);

    boolean existsByTipoDniAndDniAndIdProfesorNot(TipoDni tipoDni, String dni, Long idProfesor);
}
