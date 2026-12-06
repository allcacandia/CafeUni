package com.ca.cafe_uni.service;

import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockMultipartFile;

import javax.imageio.ImageIO;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.nio.file.Files;
import java.nio.file.Path;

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

    @Test
    void convertirAWebp_debeProducirUnArchivoWebpValido() throws Exception {
        BufferedImage imagen = new BufferedImage(40, 20, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = imagen.createGraphics();
        g.setColor(Color.ORANGE);
        g.fillRect(0, 0, 40, 20);
        g.dispose();

        byte[] webp = local.convertirAWebp(imagen);

        // Cabecera RIFF....WEBP
        assertEquals("RIFF", new String(webp, 0, 4));
        assertEquals("WEBP", new String(webp, 8, 4));
        BufferedImage leida = ImageIO.read(new ByteArrayInputStream(webp));
        assertEquals(40, leida.getWidth());
        assertEquals(20, leida.getHeight());
    }

    @Test
    void guardar_enDiscoLocal_debeRedimensionarYGuardarComoWebp() throws Exception {
        BufferedImage grande = new BufferedImage(1600, 1200, BufferedImage.TYPE_INT_RGB);
        ByteArrayOutputStream png = new ByteArrayOutputStream();
        ImageIO.write(grande, "png", png);
        var archivo = new MockMultipartFile("file", "foto.png", "image/png", png.toByteArray());

        String nombre = local.guardar(archivo);
        Path guardado = Path.of(System.getProperty("user.dir"), "src", "main", "resources", "static", "images", nombre);
        try {
            assertTrue(nombre.matches("[0-9a-f-]{36}\\.webp"), nombre);
            BufferedImage leida = ImageIO.read(guardado.toFile());
            assertEquals(800, leida.getWidth());
            assertEquals(600, leida.getHeight());
        } finally {
            Files.deleteIfExists(guardado);
        }
    }
}
