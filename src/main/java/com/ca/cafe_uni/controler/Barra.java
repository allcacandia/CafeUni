package com.ca.cafe_uni.controler;

/**
 * Un dato de los gráficos del dashboard.
 * {@code porcentaje} es el tamaño de la barra (0–100) respecto al mayor valor del gráfico,
 * o la parte del total en el gráfico de dispositivos.
 */
public class Barra {

    private final String etiqueta;
    private final String detalle;
    private final long valor;
    private final int porcentaje;
    private final boolean destacada;

    public Barra(String etiqueta, String detalle, long valor, int porcentaje, boolean destacada) {
        this.etiqueta = etiqueta;
        this.detalle = detalle;
        this.valor = valor;
        this.porcentaje = porcentaje;
        this.destacada = destacada;
    }

    public String getEtiqueta() {
        return etiqueta;
    }

    public String getDetalle() {
        return detalle;
    }

    public long getValor() {
        return valor;
    }

    public int getPorcentaje() {
        return porcentaje;
    }

    public boolean isDestacada() {
        return destacada;
    }
}
