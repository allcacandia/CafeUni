package com.ca.cafe_uni.service;

import net.coobird.thumbnailator.Thumbnails;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.Duration;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

/**
 * Guarda las imágenes de productos.
 *
 * <ul>
 *   <li>Si {@code supabase.url} y {@code supabase.service-key} están configurados, sube la imagen a
 *       Supabase Storage y devuelve su URL pública. Es el modo de producción: el disco de Render se
 *       borra en cada reinicio o deploy.</li>
 *   <li>Si no, la guarda en {@code src/main/resources/static/images} y devuelve solo el nombre del
 *       archivo (modo de desarrollo local, como antes).</li>
 * </ul>
 *
 * En la base, {@code producto.imagen} puede contener una URL completa (Storage) o un nombre de archivo
 * (imágenes incluidas en el repo); {@code Producto#getImagenUrl()} resuelve ambos casos para las plantillas.
 */
@Service
public class ImagenService {

    private static final Logger logger = LoggerFactory.getLogger(ImagenService.class);

    /** Extensión permitida → [formato de salida de Thumbnailator, Content-Type]. */
    private static final Map<String, String[]> FORMATOS = Map.of(
            "jpg", new String[]{"jpg", "image/jpeg"},
            "jpeg", new String[]{"jpg", "image/jpeg"},
            "png", new String[]{"png", "image/png"},
            "gif", new String[]{"gif", "image/gif"}
    );

    private final Path directorioImagenes = Paths
            .get(System.getProperty("user.dir"), "src", "main", "resources", "static", "images")
            .toAbsolutePath()
            .normalize();

    private final String supabaseUrl;
    private final String serviceKey;
    private final String bucket;
    private final HttpClient http = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(10))
            .build();

    public ImagenService(@Value("${supabase.url:}") String supabaseUrl,
                         @Value("${supabase.service-key:}") String serviceKey,
                         @Value("${supabase.storage.bucket:productos}") String bucket) {
        this.supabaseUrl = supabaseUrl.replaceAll("/+$", "");
        this.serviceKey = serviceKey;
        this.bucket = bucket;
        logger.info("Imágenes de productos: {}", usaStorage()
                ? "Supabase Storage (bucket '" + bucket + "')"
                : "disco local (" + directorioImagenes + ")");
    }

    public boolean usaStorage() {
        return !supabaseUrl.isBlank() && !serviceKey.isBlank();
    }

    /**
     * Valida, redimensiona (máx. 800x800) y guarda la imagen con un nombre generado por el servidor.
     * Nunca usa el nombre enviado por el cliente para construir la ruta (evita path traversal).
     *
     * @return URL pública (Storage) o nombre del archivo (disco local), para guardar en {@code producto.imagen}
     * @throws IllegalArgumentException si la extensión no está permitida
     * @throws IOException si el archivo no es una imagen válida o no se puede guardar/subir
     */
    public String guardar(MultipartFile imagen) throws IOException {
        String extension = extensionPermitida(imagen.getOriginalFilename());
        String[] formato = FORMATOS.get(extension);
        String nombreArchivo = UUID.randomUUID() + "." + formato[0];

        ByteArrayOutputStream salida = new ByteArrayOutputStream();
        Thumbnails.of(imagen.getInputStream())
                .size(800, 800)
                .outputQuality(0.8)
                .outputFormat(formato[0])
                .toOutputStream(salida);
        byte[] bytes = salida.toByteArray();

        return usaStorage()
                ? subirAStorage(nombreArchivo, bytes, formato[1])
                : guardarEnDisco(nombreArchivo, bytes);
    }

    private String subirAStorage(String nombreArchivo, byte[] bytes, String contentType) throws IOException {
        String ruta = bucket + "/" + nombreArchivo;
        HttpRequest.Builder request = HttpRequest.newBuilder(URI.create(supabaseUrl + "/storage/v1/object/" + ruta))
                .timeout(Duration.ofSeconds(30))
                .header("apikey", serviceKey)
                .header("Content-Type", contentType)
                .header("Cache-Control", "max-age=31536000")
                .header("x-upsert", "false")
                .POST(HttpRequest.BodyPublishers.ofByteArray(bytes));
        // Las claves legacy (service_role) son JWT y también van en Authorization;
        // las nuevas claves secretas (sb_secret_...) solo van en el header apikey.
        if (serviceKey.startsWith("eyJ")) {
            request.header("Authorization", "Bearer " + serviceKey);
        }

        HttpResponse<String> respuesta;
        try {
            respuesta = http.send(request.build(), HttpResponse.BodyHandlers.ofString());
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IOException("Subida a Supabase Storage interrumpida", e);
        }
        if (respuesta.statusCode() / 100 != 2) {
            throw new IOException("Supabase Storage respondió " + respuesta.statusCode() + ": " + respuesta.body());
        }

        String urlPublica = supabaseUrl + "/storage/v1/object/public/" + ruta;
        logger.info("Imagen subida a Supabase Storage: {}", urlPublica);
        return urlPublica;
    }

    private String guardarEnDisco(String nombreArchivo, byte[] bytes) throws IOException {
        Path destino = directorioImagenes.resolve(nombreArchivo).normalize();
        if (!destino.startsWith(directorioImagenes)) {
            throw new IllegalArgumentException("Ruta de imagen no válida");
        }
        Files.createDirectories(directorioImagenes);
        Files.write(destino, bytes);
        return nombreArchivo;
    }

    private String extensionPermitida(String nombreOriginal) {
        if (nombreOriginal == null || !nombreOriginal.contains(".")) {
            throw new IllegalArgumentException("El archivo no tiene extensión");
        }
        String extension = nombreOriginal
                .substring(nombreOriginal.lastIndexOf('.') + 1)
                .toLowerCase(Locale.ROOT);
        if (!FORMATOS.containsKey(extension)) {
            throw new IllegalArgumentException("Extensión de imagen no permitida: " + extension);
        }
        return extension;
    }
}
