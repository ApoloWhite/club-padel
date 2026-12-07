package com.clubpadel.padel.usuarios;

import com.clubpadel.padel.compartido.ReglaNegocioException;
import com.clubpadel.padel.usuarios.internal.Usuario;
import com.clubpadel.padel.usuarios.internal.UsuarioRepository;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.Locale;
import java.util.Optional;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * API pública del módulo usuarios. Los otros módulos (socios, profesores...)
 * crean y consultan cuentas solo a través de esta clase.
 */
@Service
@Transactional
public class UsuarioService {

    public static final int LARGO_MINIMO_CONTRASENA = 8;

    private final UsuarioRepository usuarios;
    private final PasswordEncoder passwordEncoder;
    private final Clock reloj;

    public UsuarioService(UsuarioRepository usuarios, PasswordEncoder passwordEncoder, Clock reloj) {
        this.usuarios = usuarios;
        this.passwordEncoder = passwordEncoder;
        this.reloj = reloj;
    }

    /** Crea una cuenta y devuelve su id. El email se guarda en minúsculas. */
    public Long crear(String email, String contrasena, Rol rol) {
        String normalizado = normalizar(email);
        if (usuarios.existsByEmail(normalizado)) {
            throw new ReglaNegocioException("Ya existe una cuenta con el email " + normalizado + ".");
        }
        validarContrasena(contrasena);
        Usuario usuario = new Usuario(normalizado, passwordEncoder.encode(contrasena), rol, LocalDateTime.now(reloj));
        return usuarios.save(usuario).getIdUsuario();
    }

    public void cambiarEmail(Long idUsuario, String email) {
        Usuario usuario = buscar(idUsuario);
        String normalizado = normalizar(email);
        if (!usuario.getEmail().equals(normalizado) && usuarios.existsByEmail(normalizado)) {
            throw new ReglaNegocioException("Ya existe una cuenta con el email " + normalizado + ".");
        }
        usuario.setEmail(normalizado);
    }

    /** El admin le pone una contraseña nueva a una cuenta (por ejemplo, si el socio la olvidó). */
    public void cambiarContrasena(Long idUsuario, String nueva) {
        validarContrasena(nueva);
        buscar(idUsuario).setContrasena(passwordEncoder.encode(nueva));
    }

    /** Cada persona cambia su propia contraseña: tiene que saber la actual. */
    public void cambiarContrasenaPropia(String email, String actual, String nueva) {
        Usuario usuario = usuarios.findByEmail(normalizar(email))
                .orElseThrow(() -> new ReglaNegocioException("No se encontró tu cuenta."));
        if (!passwordEncoder.matches(actual, usuario.getContrasena())) {
            throw new ReglaNegocioException("La contraseña actual no es correcta.");
        }
        validarContrasena(nueva);
        usuario.setContrasena(passwordEncoder.encode(nueva));
    }

    public void darDeBaja(Long idUsuario) {
        buscar(idUsuario).darDeBaja(LocalDateTime.now(reloj));
    }

    public void reactivar(Long idUsuario) {
        buscar(idUsuario).reactivar();
    }

    @Transactional(readOnly = true)
    public Optional<Long> idPorEmail(String email) {
        return usuarios.findByEmail(normalizar(email)).map(Usuario::getIdUsuario);
    }

    @Transactional(readOnly = true)
    public String emailDe(Long idUsuario) {
        return buscar(idUsuario).getEmail();
    }

    @Transactional(readOnly = true)
    public boolean estaActivo(Long idUsuario) {
        return buscar(idUsuario).isActivo();
    }

    private Usuario buscar(Long idUsuario) {
        return usuarios.findById(idUsuario)
                .orElseThrow(() -> new ReglaNegocioException("No existe la cuenta " + idUsuario + "."));
    }

    private static void validarContrasena(String contrasena) {
        if (contrasena == null || contrasena.length() < LARGO_MINIMO_CONTRASENA) {
            throw new ReglaNegocioException(
                    "La contraseña tiene que tener al menos " + LARGO_MINIMO_CONTRASENA + " caracteres.");
        }
    }

    private static String normalizar(String email) {
        if (email == null || email.isBlank()) {
            throw new ReglaNegocioException("El email es obligatorio.");
        }
        return email.trim().toLowerCase(Locale.ROOT);
    }
}
