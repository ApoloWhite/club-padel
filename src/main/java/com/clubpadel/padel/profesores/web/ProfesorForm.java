package com.clubpadel.padel.profesores.web;

import com.clubpadel.padel.compartido.TipoDni;
import com.clubpadel.padel.profesores.DatosProfesor;
import com.clubpadel.padel.profesores.ProfesorDatos;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public class ProfesorForm {

    @NotNull(message = "Elegí el tipo de documento.")
    private TipoDni tipoDni = TipoDni.DNI;

    @NotBlank(message = "El documento es obligatorio.")
    @Pattern(regexp = "[A-Za-z0-9]{5,20}", message = "Solo letras y números, entre 5 y 20.")
    private String dni;

    @NotBlank(message = "El nombre es obligatorio.")
    @Size(max = 50, message = "Máximo 50 letras.")
    private String nombre;

    @NotBlank(message = "El apellido es obligatorio.")
    @Size(max = 50, message = "Máximo 50 letras.")
    private String apellido;

    @Size(max = 150, message = "Máximo 150 caracteres.")
    private String direccion;

    @Size(max = 30, message = "Máximo 30 caracteres.")
    private String telefono;

    @NotBlank(message = "El email es obligatorio.")
    @Email(message = "El email no es válido.")
    @Size(max = 100, message = "Máximo 100 caracteres.")
    private String email;

    private String contrasena;

    public static ProfesorForm desde(ProfesorDatos p) {
        ProfesorForm f = new ProfesorForm();
        f.tipoDni = p.tipoDni();
        f.dni = p.dni();
        f.nombre = p.nombre();
        f.apellido = p.apellido();
        f.direccion = p.direccion();
        f.telefono = p.telefono();
        f.email = p.email();
        return f;
    }

    public DatosProfesor aDatos() {
        return new DatosProfesor(tipoDni, dni, nombre, apellido, direccion, telefono);
    }

    public TipoDni getTipoDni() { return tipoDni; }
    public void setTipoDni(TipoDni tipoDni) { this.tipoDni = tipoDni; }
    public String getDni() { return dni; }
    public void setDni(String dni) { this.dni = dni; }
    public String getNombre() { return nombre; }
    public void setNombre(String nombre) { this.nombre = nombre; }
    public String getApellido() { return apellido; }
    public void setApellido(String apellido) { this.apellido = apellido; }
    public String getDireccion() { return direccion; }
    public void setDireccion(String direccion) { this.direccion = direccion; }
    public String getTelefono() { return telefono; }
    public void setTelefono(String telefono) { this.telefono = telefono; }
    public String getEmail() { return email; }
    public void setEmail(String email) { this.email = email; }
    public String getContrasena() { return contrasena; }
    public void setContrasena(String contrasena) { this.contrasena = contrasena; }
}
