package com.ca.cafe_uni.service;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class ProductoServiceTest {

    @Test
    void normalizar_ignoraTildesYMayusculas() {
        assertEquals("cafe con leche", ProductoService.normalizar("  Café con LECHE "));
        assertEquals("", ProductoService.normalizar(null));
    }
}
