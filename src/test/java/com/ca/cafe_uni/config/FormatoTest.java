package com.ca.cafe_uni.config;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.assertEquals;

class FormatoTest {

    @Test
    void precio_enterosSinDecimalesYFraccionesConDos() {
        Formato f = new Formato("S/");
        assertEquals("S/ 45", f.precio(new BigDecimal("45.00")));
        assertEquals("S/ 4.50", f.precio(new BigDecimal("4.5")));
        assertEquals("S/ 0", f.precio(BigDecimal.ZERO));
        assertEquals("+S/ 2.50", f.recargo(new BigDecimal("2.50")));
    }

    @Test
    void precio_simboloDeUnCaracterVaPegado() {
        assertEquals("$75", new Formato("$").precio(new BigDecimal("75")));
    }

    @Test
    void dosCifras() {
        Formato f = new Formato("S/");
        assertEquals("04", f.dosCifras(4));
        assertEquals("12", f.dosCifras(12));
    }
}
