package com.ca.cafe_uni.config;

import java.math.BigDecimal;
import java.math.RoundingMode;

/** Formatea precios para las plantillas: "S/ 45" o "S/ 4.50". Se usa como ${fmt.precio(x)}. */
public class Formato {

    private final String moneda;

    public Formato(String moneda) {
        this.moneda = (moneda == null || moneda.isBlank()) ? "S/" : moneda.trim();
    }

    public String precio(BigDecimal valor) {
        if (valor == null) return "";
        BigDecimal v = valor.setScale(2, RoundingMode.HALF_UP);
        String numero = v.stripTrailingZeros().scale() <= 0 ? v.setScale(0, RoundingMode.UNNECESSARY).toPlainString()
                : v.toPlainString();
        return moneda + (moneda.length() > 1 ? " " : "") + numero;
    }

    /** "+S/ 10" para recargos. */
    public String recargo(BigDecimal valor) {
        return valor == null ? "" : "+" + precio(valor);
    }

    /** Número con dos cifras para los contadores del diseño: 4 → "04". */
    public String dosCifras(int n) {
        return n < 10 ? "0" + n : String.valueOf(n);
    }

    public String getMoneda() {
        return moneda;
    }
}
