package com.clubpadel.padel;

import org.junit.jupiter.api.Test;
import org.springframework.modulith.core.ApplicationModules;
import org.springframework.modulith.docs.Documenter;

/**
 * Verifica la arquitectura: ningún módulo usa las clases internas de otro
 * y no hay dependencias circulares. Si alguien rompe una regla, esta prueba falla.
 */
class ModularidadTest {

    private final ApplicationModules modulos = ApplicationModules.of(PadelApplication.class);

    @Test
    void losModulosRespetanSusLimites() {
        modulos.verify();
    }

    @Test
    void generarDocumentacionDeModulos() {
        // Deja diagramas de los módulos en target/spring-modulith-docs
        new Documenter(modulos).writeModulesAsPlantUml().writeIndividualModulesAsPlantUml();
    }
}
