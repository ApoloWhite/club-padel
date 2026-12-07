package com.clubpadel.padel.usuarios.internal;

import java.util.Locale;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Spring Security llama a esta clase al iniciar sesión: le da el email
 * y nosotros le devolvemos la cuenta con su contraseña cifrada y su rol.
 */
@Service
class UsuarioDetailsService implements UserDetailsService {

    private final UsuarioRepository usuarios;
    private final IntentosDeIngreso intentos;

    UsuarioDetailsService(UsuarioRepository usuarios, IntentosDeIngreso intentos) {
        this.usuarios = usuarios;
        this.intentos = intentos;
    }

    @Override
    @Transactional(readOnly = true)
    public UserDetails loadUserByUsername(String email) {
        Usuario usuario = usuarios.findByEmail(email.trim().toLowerCase(Locale.ROOT))
                .orElseThrow(() -> new UsernameNotFoundException("No existe " + email));
        return User.withUsername(usuario.getEmail())
                .password(usuario.getContrasena())
                .roles(usuario.getRol().name())
                .disabled(!usuario.isActivo())
                // Bloqueada por demasiados intentos: Spring la rechaza ANTES de mirar la contraseña
                .accountLocked(intentos.estaBloqueado(usuario.getEmail()))
                .build();
    }
}
