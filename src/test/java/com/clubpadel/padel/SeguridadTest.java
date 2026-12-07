package com.clubpadel.padel;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestBuilders.formLogin;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.clubpadel.padel.usuarios.Rol;
import com.clubpadel.padel.usuarios.UsuarioService;
import java.time.LocalDateTime;
import java.time.ZoneId;
import org.hamcrest.Matchers;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.test.web.servlet.MockMvc;
import org.testcontainers.postgresql.PostgreSQLContainer;

/**
 * Pruebas de seguridad a través de HTTP, como lo haría un navegador (o un atacante):
 * quién puede entrar a qué, CSRF, cabeceras y el bloqueo por intentos fallidos.
 */
@SpringBootTest(properties = {"DB_PASSWORD=prueba", "app.tareas-automaticas=false", "app.datos-demo=false"})
@AutoConfigureMockMvc
class SeguridadTest {

    static final RelojDePrueba RELOJ = new RelojDePrueba(ZoneId.of("America/Argentina/Buenos_Aires"),
            LocalDateTime.of(2026, 12, 7, 10, 0));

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
            return RELOJ;
        }
    }

    @Autowired MockMvc mvc;
    @Autowired UsuarioService usuarioService;

    @Test
    void sinSesionTodoLlevaAlLogin() throws Exception {
        mvc.perform(get("/admin")).andExpect(status().is3xxRedirection()).andExpect(redirectedUrl("/login"));
        mvc.perform(get("/socio")).andExpect(status().is3xxRedirection());
        mvc.perform(get("/login")).andExpect(status().isOk());
        mvc.perform(get("/css/app.css")).andExpect(status().isOk());
    }

    @Test
    void cadaRolSoloEntraASusPantallas() throws Exception {
        mvc.perform(get("/admin/socios").with(user("s@x.com").roles("SOCIO"))).andExpect(status().isForbidden());
        mvc.perform(get("/admin/cobros").with(user("p@x.com").roles("PROFESOR"))).andExpect(status().isForbidden());
        mvc.perform(get("/socio").with(user("p@x.com").roles("PROFESOR"))).andExpect(status().isForbidden());
        mvc.perform(get("/cancha").with(user("s@x.com").roles("SOCIO"))).andExpect(status().isForbidden());
        mvc.perform(get("/clases").with(user("s@x.com").roles("SOCIO"))).andExpect(status().isForbidden());
    }

    @Test
    void sinTokenCsrfNoSePuedeCambiarNada() throws Exception {
        // Una página maliciosa que envía un formulario a nuestro sistema no tiene el token: se rechaza.
        mvc.perform(post("/admin/socios/1/baja").with(user("a@x.com").roles("ADMIN"))).andExpect(status().isForbidden());
        mvc.perform(post("/socio/reservar").with(user("s@x.com").roles("SOCIO"))
                .param("idAgenda", "1").param("fecha", "2026-12-07")).andExpect(status().isForbidden());
    }

    @Test
    void cabecerasDeSeguridad() throws Exception {
        mvc.perform(get("/login"))
                .andExpect(header().string("Content-Security-Policy", Matchers.containsString("script-src 'self'")))
                .andExpect(header().string("X-Content-Type-Options", "nosniff"))
                .andExpect(header().string("X-Frame-Options", "DENY"))
                .andExpect(header().string("Referrer-Policy", "same-origin"));
    }

    @Test
    void cincoIntentosFallidosBloqueanLaCuenta() throws Exception {
        usuarioService.crear("victima@prueba.com", "clave-correcta-1", Rol.SOCIO);

        for (int i = 0; i < 5; i++) {
            mvc.perform(formLogin("/login").userParameter("email").user("victima@prueba.com").password("mala" + i))
                    .andExpect(redirectedUrl("/login?error"));
        }
        // Bloqueada: ni siquiera con la contraseña correcta
        mvc.perform(formLogin("/login").userParameter("email").user("victima@prueba.com").password("clave-correcta-1"))
                .andExpect(redirectedUrl("/login?bloqueado"));

        // A los 16 minutos se desbloquea sola
        RELOJ.poner(LocalDateTime.of(2026, 12, 7, 10, 16));
        mvc.perform(formLogin("/login").userParameter("email").user("victima@prueba.com").password("clave-correcta-1"))
                .andExpect(redirectedUrl("/"));
    }

    @Test
    void entrarBienBorraLosFallosAnteriores() throws Exception {
        usuarioService.crear("distraido@prueba.com", "clave-correcta-2", Rol.SOCIO);
        for (int i = 0; i < 4; i++) {
            mvc.perform(formLogin("/login").userParameter("email").user("distraido@prueba.com").password("mala"));
        }
        mvc.perform(formLogin("/login").userParameter("email").user("distraido@prueba.com").password("clave-correcta-2"))
                .andExpect(redirectedUrl("/"));
        // Otro fallo después de entrar bien: vuelve a contar desde 1, no bloquea
        mvc.perform(formLogin("/login").userParameter("email").user("distraido@prueba.com").password("mala"))
                .andExpect(redirectedUrl("/login?error"));
        mvc.perform(formLogin("/login").userParameter("email").user("distraido@prueba.com").password("clave-correcta-2"))
                .andExpect(redirectedUrl("/"));
    }
}
