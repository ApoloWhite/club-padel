package com.clubpadel.padel.socios.internal;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/** Nivel de juego: Primera (orden 1) ... Principiante (orden 10). */
@Entity
@Table(name = "categoria")
public class Categoria {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long idCategoria;

    @Column(nullable = false, unique = true, length = 30)
    private String nombre;

    @Column(nullable = false, unique = true)
    private int orden;

    protected Categoria() {
    }

    public Long getIdCategoria() { return idCategoria; }
    public String getNombre() { return nombre; }
    public int getOrden() { return orden; }
}
