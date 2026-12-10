package com.ca.cafe_uni.model;

import jakarta.persistence.*;
import java.math.BigDecimal;

@Entity
@Table(name = "TIPO_MENU")
public class TipoMenu {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_tipo_menu")
    private Integer idTipoMenu;

    @Column(name = "nombre", nullable = false, length = 50)
    private String nombre;

    /** Precio del menú completo (lo fija el administrador). */
    @Column(name = "precio", precision = 10, scale = 2)
    private BigDecimal precio;

    // Getters y Setters

    public Integer getIdTipoMenu() {
        return idTipoMenu;
    }

    public void setIdTipoMenu(Integer idTipoMenu) {
        this.idTipoMenu = idTipoMenu;
    }

    public String getNombre() {
        return nombre;
    }

    public void setNombre(String nombre) {
        this.nombre = nombre;
    }

    public BigDecimal getPrecio() {
        return precio;
    }

    public void setPrecio(BigDecimal precio) {
        this.precio = precio;
    }

    /** "ejecutivo" → "Menú ejecutivo". */
    public String getEtiqueta() {
        return "Menú " + nombre;
    }
}
