package com.clubpadel.padel.profesores.internal;

import com.clubpadel.padel.compartido.TipoDni;
import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.Table;
import java.util.HashSet;
import java.util.Set;

@Entity
@Table(name = "profesor")
public class Profesor {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long idProfesor;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private TipoDni tipoDni;

    @Column(nullable = false, length = 20)
    private String dni;

    @Column(nullable = false, length = 50)
    private String nombre;

    @Column(nullable = false, length = 50)
    private String apellido;

    @Column(length = 150)
    private String direccion;

    @Column(length = 30)
    private String telefono;

    @Column(nullable = false, unique = true)
    private Long idUsuario;

    /** Los bloques de trabajo. Si se borra un bloque del conjunto, se borra de la tabla. */
    @ElementCollection
    @CollectionTable(name = "disponibilidad_profesor", joinColumns = @JoinColumn(name = "id_profesor"))
    private Set<Disponibilidad> disponibilidad = new HashSet<>();

    protected Profesor() {
    }

    public Profesor(TipoDni tipoDni, String dni, String nombre, String apellido, String direccion,
                    String telefono, Long idUsuario) {
        this.idUsuario = idUsuario;
        actualizar(tipoDni, dni, nombre, apellido, direccion, telefono);
    }

    public void actualizar(TipoDni tipoDni, String dni, String nombre, String apellido,
                           String direccion, String telefono) {
        this.tipoDni = tipoDni;
        this.dni = dni;
        this.nombre = nombre;
        this.apellido = apellido;
        this.direccion = direccion;
        this.telefono = telefono;
    }

    public Long getIdProfesor() { return idProfesor; }
    public TipoDni getTipoDni() { return tipoDni; }
    public String getDni() { return dni; }
    public String getNombre() { return nombre; }
    public String getApellido() { return apellido; }
    public String getDireccion() { return direccion; }
    public String getTelefono() { return telefono; }
    public Long getIdUsuario() { return idUsuario; }
    public Set<Disponibilidad> getDisponibilidad() { return disponibilidad; }
}
