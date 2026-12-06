package com.ca.cafe_uni.service;

import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockMultipartFile;

import static org.junit.jupiter.api.Assertions.*;

class ImagenServiceTest {

    private final ImagenService local = new ImagenService("", "", "productos");
    private final ImagenService storage = new ImagenService("https://abc.supabase.co/", "clave", "productos");

    @Test
    void usaStorage_soloCuandoHayUrlYClave() {
        assertFalse(local.usaStorage());
        assertFalse(new ImagenService("https://abc.supabase.co", "", "productos").usaStorage());
        assertTrue(storage.usaStorage());
    }

    @Test
    void guardar_conExtensionNoPermitida_debeRechazar() {
        var archivo = new MockMultipartFile("file", "../../shell.jsp", "image/png", new byte[]{1, 2, 3});
        assertThrows(IllegalArgumentException.class, () -> storage.guardar(archivo));
    }

    @Test
    void guardar_sinExtension_debeRechazar() {
        var archivo = new MockMultipartFile("file", "imagen", "image/png", new byte[]{1, 2, 3});
        assertThrows(IllegalArgumentException.class, () -> storage.guardar(archivo));
    }
}
