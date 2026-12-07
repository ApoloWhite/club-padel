package com.clubpadel.padel.socios.web;

import com.clubpadel.padel.compartido.TipoDni;
import com.clubpadel.padel.socios.DatosSocio;
import com.clubpadel.padel.socios.SocioDatos;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * Lo que viaja desde el formulario de la pantalla hasta el controlador.
 * Las anotaciones son las reglas de cada campo; si alguna falla,
 * el formulario vuelve a mostrarse con el mensaje en rojo.
 */
public class SocioForm {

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

    @Size(max = 30, message = "Máximo 30 caracteres.")
    private String telefono;

    @NotNull(message = "Elegí una categoría.")
    private Long idCategoria;

    @NotBlank(message = "El email es obligatorio.")
    @Email(message = "El email no es válido.")
    @Size(max = 100, message = "Máximo 100 caracteres.")
    private String email;

    /** Solo se usa al dar de alta. */
    private String contrasena;

    public static SocioForm desde(SocioDatos s) {
        SocioForm f = new SocioForm();
        f.tipoDni = s.tipoDni();
        f.dni = s.dni();
        f.nombre = s.nombre();
        f.apellido = s.apellido();
        f.telefono = s.telefono();
        f.idCategoria = s.idCategoria();
        f.email = s.email();
        return f;
    }

    public DatosSocio aDatos() {
        return new DatosSocio(tipoDni, dni, nombre, apellido, telefono, idCategoria);
    }

    public TipoDni getTipoDni() { return tipoDni; }
    public void setTipoDni(TipoDni tipoDni) { this.tipoDni = tipoDni; }
    public String getDni() { return dni; }
    public void setDni(String dni) { this.dni = dni; }
    public String getNombre() { return nombre; }
    public void setNombre(String nombre) { this.nombre = nombre; }
    public String getApellido() { return apellido; }
    public void setApellido(String apellido) { this.apellido = apellido; }
    public String getTelefono() { return telefono; }
    public void setTelefono(String telefono) { this.telefono = telefono; }
    public Long getIdCategoria() { return idCategoria; }
    public void setIdCategoria(Long idCategoria) { this.idCategoria = idCategoria; }
    public String getEmail() { return email; }
    public void setEmail(String email) { this.email = email; }
    public String getContrasena() { return contrasena; }
    public void setContrasena(String contrasena) { this.contrasena = contrasena; }
}
