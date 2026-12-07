package com.clubpadel.padel.socios.internal;

import com.clubpadel.padel.compartido.TipoDni;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface SocioRepository extends JpaRepository<Socio, Long> {

    /** @EntityGraph trae también la categoría en la misma consulta. */
    @EntityGraph(attributePaths = "categoria")
    @Query("""
            select s from Socio s
            where lower(s.nombre) like lower(concat('%', :texto, '%'))
               or lower(s.apellido) like lower(concat('%', :texto, '%'))
               or s.dni like concat('%', :texto, '%')
            order by s.apellido, s.nombre
            """)
    List<Socio> buscar(@Param("texto") String texto);

    @EntityGraph(attributePaths = "categoria")
    List<Socio> findAllByOrderByApellidoAscNombreAsc();

    @EntityGraph(attributePaths = "categoria")
    Optional<Socio> findByIdUsuario(Long idUsuario);

    @EntityGraph(attributePaths = "categoria")
    List<Socio> findByDni(String dni);

    boolean existsByTipoDniAndDni(TipoDni tipoDni, String dni);

    boolean existsByTipoDniAndDniAndIdSocioNot(TipoDni tipoDni, String dni, Long idSocio);
}
