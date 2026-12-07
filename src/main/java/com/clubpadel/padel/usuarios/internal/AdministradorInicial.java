package com.clubpadel.padel.usuarios.internal;

import com.clubpadel.padel.usuarios.Rol;
import com.clubpadel.padel.usuarios.UsuarioService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

/** Al arrancar, si no hay ningún administrador, crea el primero con los datos del .env. */
@Component
@Order(1)
class AdministradorInicial implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(AdministradorInicial.class);

    private final UsuarioRepository usuarios;
    private final UsuarioService usuarioService;
    private final String email;
    private final String contrasena;

    AdministradorInicial(UsuarioRepository usuarios, UsuarioService usuarioService,
                         @Value("${app.admin.email}") String email,
                         @Value("${app.admin.password}") String contrasena) {
        this.usuarios = usuarios;
        this.usuarioService = usuarioService;
        this.email = email;
        this.contrasena = contrasena;
    }

    @Override
    public void run(ApplicationArguments args) {
        if (usuarios.existsByRol(Rol.ADMIN)) {
            return;
        }
        if (email.isBlank() || contrasena.isBlank()) {
            log.warn("No hay administrador. Definí ADMIN_EMAIL y ADMIN_PASSWORD en el .env y reiniciá.");
            return;
        }
        usuarioService.crear(email, contrasena, Rol.ADMIN);
        log.info("Administrador inicial creado: {}", email);
    }
}
