package com.clubpadel.padel.socios.internal;

import com.clubpadel.padel.compartido.TipoDni;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface SocioRepository extends JpaRepository<Socio, Long> {

    @Query("""
            select s from Socio s
            where lower(s.nombre) like lower(concat('%', :texto, '%'))
               or lower(s.apellido) like lower(concat('%', :texto, '%'))
               or s.dni like concat('%', :texto, '%')
            order by s.apellido, s.nombre
            """)
    List<Socio> buscar(@Param("texto") String texto);

    List<Socio> findAllByOrderByApellidoAscNombreAsc();

    Optional<Socio> findByIdUsuario(Long idUsuario);

    List<Socio> findByDni(String dni);

    boolean existsByTipoDniAndDni(TipoDni tipoDni, String dni);

    boolean existsByTipoDniAndDniAndIdSocioNot(TipoDni tipoDni, String dni, Long idSocio);
}
