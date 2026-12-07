package com.clubpadel.padel.usuarios.internal;

import com.clubpadel.padel.usuarios.Rol;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.LocalDateTime;

/** Una cuenta para iniciar sesión. La contraseña se guarda cifrada con BCrypt. */
@Entity
@Table(name = "usuario")
public class Usuario {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long idUsuario;

    @Column(nullable = false, unique = true, length = 100)
    private String email;

    @Column(nullable = false, length = 100)
    private String contrasena;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private Rol rol;

    @Column(nullable = false)
    private LocalDateTime fechaCreacion;

    private LocalDateTime fechaBaja;

    protected Usuario() {
        // JPA necesita un constructor vacío
    }

    public Usuario(String email, String contrasenaCifrada, Rol rol, LocalDateTime fechaCreacion) {
        this.email = email;
        this.contrasena = contrasenaCifrada;
        this.rol = rol;
        this.fechaCreacion = fechaCreacion;
    }

    /** Activo = no tiene fecha de baja. */
    public boolean isActivo() {
        return fechaBaja == null;
    }

    public void darDeBaja(LocalDateTime cuando) {
        this.fechaBaja = cuando;
    }

    public void reactivar() {
        this.fechaBaja = null;
    }

    public Long getIdUsuario() { return idUsuario; }
    public String getEmail() { return email; }
    public void setEmail(String email) { this.email = email; }
    public String getContrasena() { return contrasena; }
    public void setContrasena(String contrasenaCifrada) { this.contrasena = contrasenaCifrada; }
    public Rol getRol() { return rol; }
    public LocalDateTime getFechaCreacion() { return fechaCreacion; }
    public LocalDateTime getFechaBaja() { return fechaBaja; }
}
