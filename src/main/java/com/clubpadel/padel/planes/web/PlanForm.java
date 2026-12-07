package com.clubpadel.padel.planes.web;

import com.clubpadel.padel.planes.DatosPlan;
import com.clubpadel.padel.planes.PlanDatos;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;

public class PlanForm {

    @NotBlank(message = "El nombre es obligatorio.")
    @Size(max = 50, message = "Máximo 50 caracteres.")
    private String nombre;

    @Size(max = 300, message = "Máximo 300 caracteres.")
    private String descripcion;

    @NotNull(message = "Indicá la cantidad de pases.")
    @Min(value = 1, message = "Al menos 1 pase.")
    @Max(value = 100, message = "Máximo 100 pases.")
    private Integer cantidadPases;

    @NotNull(message = "Indicá los días de vigencia.")
    @Min(value = 1, message = "Al menos 1 día.")
    @Max(value = 365, message = "Máximo 365 días.")
    private Integer diasVigencia;

    @NotNull(message = "Indicá las horas para cancelar.")
    @Min(value = 0, message = "No puede ser negativo.")
    @Max(value = 72, message = "Máximo 72 horas.")
    private Integer horasLimiteCancelacion = 1;

    @NotNull(message = "Indicá el precio.")
    @DecimalMin(value = "0", message = "No puede ser negativo.")
    private BigDecimal precio;

    public static PlanForm desde(PlanDatos p) {
        PlanForm f = new PlanForm();
        f.nombre = p.nombre();
        f.descripcion = p.descripcion();
        f.cantidadPases = p.cantidadPases();
        f.diasVigencia = p.diasVigencia();
        f.horasLimiteCancelacion = p.horasLimiteCancelacion();
        f.precio = p.precio();
        return f;
    }

    public DatosPlan aDatos() {
        return new DatosPlan(nombre, descripcion, cantidadPases, diasVigencia, horasLimiteCancelacion, precio);
    }

    public String getNombre() { return nombre; }
    public void setNombre(String nombre) { this.nombre = nombre; }
    public String getDescripcion() { return descripcion; }
    public void setDescripcion(String descripcion) { this.descripcion = descripcion; }
    public Integer getCantidadPases() { return cantidadPases; }
    public void setCantidadPases(Integer cantidadPases) { this.cantidadPases = cantidadPases; }
    public Integer getDiasVigencia() { return diasVigencia; }
    public void setDiasVigencia(Integer diasVigencia) { this.diasVigencia = diasVigencia; }
    public Integer getHorasLimiteCancelacion() { return horasLimiteCancelacion; }
    public void setHorasLimiteCancelacion(Integer horas) { this.horasLimiteCancelacion = horas; }
    public BigDecimal getPrecio() { return precio; }
    public void setPrecio(BigDecimal precio) { this.precio = precio; }
}
