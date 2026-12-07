package com.clubpadel.padel.socios.internal;

import com.clubpadel.padel.compartido.TipoDni;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

/**
 * Un socio del club. Su email y su contraseña están en el módulo usuarios:
 * acá solo se guarda el número de esa cuenta (idUsuario).
 */
@Entity
@Table(name = "socio")
public class Socio {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long idSocio;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private TipoDni tipoDni;

    @Column(nullable = false, length = 20)
    private String dni;

    @Column(nullable = false, length = 50)
    private String nombre;

    @Column(nullable = false, length = 50)
    private String apellido;

    @Column(length = 30)
    private String telefono;

    /** La cuenta del módulo usuarios. Se guarda el número, no el objeto: es de otro módulo. */
    @Column(nullable = false, unique = true)
    private Long idUsuario;

    /** La categoría sí es de este módulo, así que se puede relacionar como objeto. */
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "id_categoria")
    private Categoria categoria;

    protected Socio() {
    }

    public Socio(TipoDni tipoDni, String dni, String nombre, String apellido, String telefono,
                 Long idUsuario, Categoria categoria) {
        this.idUsuario = idUsuario;
        actualizar(tipoDni, dni, nombre, apellido, telefono, categoria);
    }

    public void actualizar(TipoDni tipoDni, String dni, String nombre, String apellido,
                           String telefono, Categoria categoria) {
        this.tipoDni = tipoDni;
        this.dni = dni;
        this.nombre = nombre;
        this.apellido = apellido;
        this.telefono = telefono;
        this.categoria = categoria;
    }

    public Long getIdSocio() { return idSocio; }
    public TipoDni getTipoDni() { return tipoDni; }
    public String getDni() { return dni; }
    public String getNombre() { return nombre; }
    public String getApellido() { return apellido; }
    public String getTelefono() { return telefono; }
    public Long getIdUsuario() { return idUsuario; }
    public Categoria getCategoria() { return categoria; }
}
