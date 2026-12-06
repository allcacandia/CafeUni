package com.ca.cafe_uni.model;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class ProductoTest {

    private String urlDe(String imagen) {
        Producto p = new Producto();
        p.setImagen(imagen);
        return p.getImagenUrl();
    }

    @Test
    void imagenUrl_conNombreDeArchivo_debeApuntarAImagesLocal() {
        assertEquals("/images/lomo-saltado.jpg", urlDe("lomo-saltado.jpg"));
    }

    @Test
    void imagenUrl_conUrlCompleta_debeDevolverlaSinCambios() {
        String publica = "https://abc.supabase.co/storage/v1/object/public/productos/x.jpg";
        assertEquals(publica, urlDe(publica));
    }

    @Test
    void imagenUrl_vacia_debeDevolverCadenaVacia() {
        assertEquals("", urlDe(null));
        assertEquals("", urlDe("  "));
    }
}
