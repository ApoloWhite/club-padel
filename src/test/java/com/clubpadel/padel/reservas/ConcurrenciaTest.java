package com.clubpadel.padel.reservas;

import static org.assertj.core.api.Assertions.assertThat;

import com.clubpadel.padel.RelojDePrueba;
import com.clubpadel.padel.agenda.AgendaService;
import com.clubpadel.padel.agenda.DatosAgenda;
import com.clubpadel.padel.cobros.CobroService;
import com.clubpadel.padel.cobros.MedioPago;
import com.clubpadel.padel.compartido.ReglaNegocioException;
import com.clubpadel.padel.compartido.TipoDni;
import com.clubpadel.padel.planes.DatosPlan;
import com.clubpadel.padel.planes.PasesService;
import com.clubpadel.padel.planes.PlanService;
import com.clubpadel.padel.socios.DatosSocio;
import com.clubpadel.padel.socios.SocioService;
import com.clubpadel.padel.usuarios.Rol;
import com.clubpadel.padel.usuarios.UsuarioService;
import java.math.BigDecimal;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.testcontainers.postgresql.PostgreSQLContainer;

/**
 * Muchos socios reservando la MISMA clase en el MISMO instante.
 * El cupo es 4: tienen que entrar exactamente 4, nunca 5, y a nadie se le
 * descuenta un pase si no consiguió lugar. Es lo que protegen los bloqueos
 * de PostgreSQL (advisory locks) de ReservaService.
 */
@SpringBootTest(properties = {"DB_PASSWORD=prueba", "app.tareas-automaticas=false", "app.datos-demo=false",
        "spring.datasource.hikari.maximum-pool-size=30"})
class ConcurrenciaTest {

    static final LocalDate LUNES = LocalDate.of(2026, 12, 7);

    @TestConfiguration(proxyBeanMethods = false)
    static class Configuracion {
        @Bean
        @ServiceConnection
        PostgreSQLContainer postgres() {
            return new PostgreSQLContainer("postgres:17");
        }

        @Bean
        @Primary
        RelojDePrueba relojDePrueba() {
            return new RelojDePrueba(ZoneId.of("America/Argentina/Buenos_Aires"), LUNES.atTime(8, 0));
        }
    }

    @Autowired UsuarioService usuarioService;
    @Autowired SocioService socioService;
    @Autowired PlanService planService;
    @Autowired PasesService pasesService;
    @Autowired AgendaService agendaService;
    @Autowired CobroService cobroService;
    @Autowired ReservaService reservaService;

    @Test
    void veinteSociosAlMismoTiempoParaCuatroLugares() throws Exception {
        Long idAdmin = usuarioService.crear("admin-c@prueba.com", "clave12345", Rol.ADMIN);
        Long idAgenda = agendaService.crear(new DatosAgenda(null, DayOfWeek.MONDAY, LocalTime.of(18, 0),
                LocalTime.of(19, 0), 4, LUNES, null));
        Long codigoPlan = planService.crear(new DatosPlan("Pack 4", null, 4, 30, 2, new BigDecimal("32000")));
        Long idCategoria = socioService.categorias().getFirst().idCategoria();

        List<Long> socios = new ArrayList<>();
        for (int i = 0; i < 20; i++) {
            Long id = socioService.crear(new DatosSocio(TipoDni.DNI, "5000000" + String.format("%02d", i), "Socio",
                    "N" + i, null, idCategoria), "concurrente" + i + "@prueba.com", "clave12345");
            cobroService.registrarCompra(id, codigoPlan, 1, MedioPago.EFECTIVO, idAdmin);
            socios.add(id);
        }

        // Todos esperan la misma señal y salen juntos
        CountDownLatch largada = new CountDownLatch(1);
        List<Callable<Boolean>> intentos = socios.stream().<Callable<Boolean>>map(id -> () -> {
            largada.await();
            try {
                reservaService.reservar(id, idAgenda, LUNES);
                return true;
            } catch (ReglaNegocioException e) {
                return false;                      // "La clase está completa."
            }
        }).toList();

        ExecutorService hilos = Executors.newFixedThreadPool(20);
        List<Future<Boolean>> resultados = intentos.stream().map(hilos::submit).toList();
        largada.countDown();
        long reservaron = 0;
        for (Future<Boolean> r : resultados) {
            if (r.get()) {
                reservaron++;
            }
        }
        hilos.shutdown();

        assertThat(reservaron).isEqualTo(4);
        assertThat(reservaService.clasesConAnotados(LUNES, null).getFirst().ocupados()).isEqualTo(4);
        // Solo a los 4 que entraron se les descontó un pase
        long conPaseDescontado = socios.stream()
                .filter(id -> pasesService.planVigente(id, LUNES).orElseThrow().pasesRestantes() == 3).count();
        assertThat(conPaseDescontado).isEqualTo(4);
    }
}
