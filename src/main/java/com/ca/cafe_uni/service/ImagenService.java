package com.ca.cafe_uni.service;

import net.coobird.thumbnailator.Thumbnails;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;

@Service
public class ImagenService {

    private static final Set<String> EXTENSIONES_PERMITIDAS = Set.of("jpg", "jpeg", "png", "gif");

    private final Path directorioImagenes = Paths
            .get(System.getProperty("user.dir"), "src", "main", "resources", "static", "images")
            .toAbsolutePath()
            .normalize();

    /**
     * Redimensiona y guarda la imagen con un nombre generado por el servidor.
     * Nunca usa el nombre enviado por el cliente para construir la ruta,
     * así se evita escribir fuera del directorio de imágenes (path traversal).
     *
     * @return el nombre del archivo guardado
     * @throws IllegalArgumentException si la extensión no está permitida
     * @throws IOException si el archivo no es una imagen válida o no se puede escribir
     */
    public String guardar(MultipartFile imagen) throws IOException {
        String extension = extensionPermitida(imagen.getOriginalFilename());
        String nombreArchivo = UUID.randomUUID() + "." + extension;

        Path destino = directorioImagenes.resolve(nombreArchivo).normalize();
        if (!destino.startsWith(directorioImagenes)) {
            throw new IllegalArgumentException("Ruta de imagen no válida");
        }

        Files.createDirectories(directorioImagenes);
        Thumbnails.of(imagen.getInputStream())
                .size(800, 800)
                .outputQuality(0.8)
                .toFile(destino.toFile());

        return nombreArchivo;
    }

    private String extensionPermitida(String nombreOriginal) {
        if (nombreOriginal == null || !nombreOriginal.contains(".")) {
            throw new IllegalArgumentException("El archivo no tiene extensión");
        }
        String extension = nombreOriginal
                .substring(nombreOriginal.lastIndexOf('.') + 1)
                .toLowerCase(Locale.ROOT);
        if (!EXTENSIONES_PERMITIDAS.contains(extension)) {
            throw new IllegalArgumentException("Extensión de imagen no permitida: " + extension);
        }
        return extension;
    }
}
