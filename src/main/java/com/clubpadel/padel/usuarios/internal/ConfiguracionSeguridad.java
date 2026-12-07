package com.clubpadel.padel.usuarios.internal;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.LockedException;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.header.writers.ReferrerPolicyHeaderWriter.ReferrerPolicy;

/** Quién puede entrar a cada parte del sistema. */
@Configuration
class ConfiguracionSeguridad {

    @Bean
    SecurityFilterChain filtroDeSeguridad(HttpSecurity http, IntentosDeIngreso intentos) throws Exception {
        http
            .authorizeHttpRequests(reglas -> reglas
                .requestMatchers("/login", "/css/**", "/js/**", "/img/**", "/error").permitAll()
                .requestMatchers("/admin/**").hasRole("ADMIN")
                .requestMatchers("/socio/**").hasRole("SOCIO")
                .requestMatchers("/clases/**", "/cancha/**").hasAnyRole("ADMIN", "PROFESOR")
                .anyRequest().authenticated())
            .formLogin(login -> login
                .loginPage("/login")
                .usernameParameter("email")
                // Entró bien: se olvidan sus intentos fallidos y va a su pantalla
                .successHandler((pedido, respuesta, autenticacion) -> {
                    intentos.exito(autenticacion.getName());
                    respuesta.sendRedirect(pedido.getContextPath() + "/");
                })
                // Falló: si fue la contraseña, se cuenta el intento; si está bloqueada, se avisa
                .failureHandler((pedido, respuesta, error) -> {
                    if (error instanceof LockedException) {
                        respuesta.sendRedirect(pedido.getContextPath() + "/login?bloqueado");
                        return;
                    }
                    if (error instanceof BadCredentialsException) {
                        intentos.fallo(pedido.getParameter("email"));
                    }
                    respuesta.sendRedirect(pedido.getContextPath() + "/login?error");
                })
                .permitAll())
            .logout(salir -> salir
                .logoutSuccessUrl("/login?salio")
                .permitAll())
            .headers(cabeceras -> cabeceras
                // CSP: el navegador solo ejecuta scripts y carga recursos de este mismo sitio.
                // Si alguien lograra meter un <script> en una página, no correría.
                // 'unsafe-inline' en estilos: lo necesitan los style="width:..." de las barras.
                .contentSecurityPolicy(csp -> csp.policyDirectives(
                        "default-src 'self'; script-src 'self'; style-src 'self' 'unsafe-inline'; "
                        + "img-src 'self' data:; form-action 'self'; frame-ancestors 'none'; base-uri 'self'; object-src 'none'"))
                // Al ir a otro sitio, no le cuenta de qué página venía
                .referrerPolicy(referer -> referer.policy(ReferrerPolicy.SAME_ORIGIN)));
        return http.build();
    }

    @Bean
    PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }
}
