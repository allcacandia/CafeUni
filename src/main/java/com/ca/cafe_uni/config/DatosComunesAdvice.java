package com.ca.cafe_uni.config;

import com.ca.cafe_uni.service.Carrito;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ModelAttribute;

/** Datos que usan todas las pantallas públicas: datos del local, formato de precios y carrito. */
@ControllerAdvice(basePackages = "com.ca.cafe_uni.controler")
public class DatosComunesAdvice {

    private final CafeteriaProperties cafeteria;
    private final Formato formato;
    private final Carrito carrito;

    public DatosComunesAdvice(CafeteriaProperties cafeteria, Carrito carrito) {
        this.cafeteria = cafeteria;
        this.formato = new Formato(cafeteria.moneda());
        this.carrito = carrito;
    }

    @ModelAttribute("cafeteria")
    public CafeteriaProperties cafeteria() {
        return cafeteria;
    }

    @ModelAttribute("fmt")
    public Formato formato() {
        return formato;
    }

    @ModelAttribute("carritoCantidad")
    public int carritoCantidad() {
        return carrito.getCantidadTotal();
    }
}
