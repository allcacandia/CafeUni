package com.ca.cafe_uni.service;

import com.luciad.imageio.webp.WebPWriteParam;
import net.coobird.thumbnailator.Thumbnails;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import javax.imageio.IIOImage;
import javax.imageio.ImageIO;
import javax.imageio.ImageWriteParam;
import javax.imageio.ImageWriter;
import javax.imageio.stream.ImageOutputStream;
import java.awt.image.BufferedImage;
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
import java.util.Iterator;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;

/**
 * Guarda las imágenes de productos. Toda imagen subida se redimensiona (máx. 800x800) y se
 * convierte a WebP con pérdida (calidad 0.8), sea cual sea su formato original.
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

    /** Extensiones aceptadas al subir; la salida siempre es WebP. */
    private static final Set<String> EXTENSIONES_PERMITIDAS = Set.of("jpg", "jpeg", "png", "gif", "webp");
    private static final String CONTENT_TYPE_WEBP = "image/webp";
    private static final float CALIDAD_WEBP = 0.8f;
    private static final int LADO_MAXIMO = 800;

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
     * Valida, redimensiona (máx. 800x800), convierte a WebP y guarda la imagen con un nombre
     * generado por el servidor ({@code <uuid>.webp}).
     * Nunca usa el nombre enviado por el cliente para construir la ruta (evita path traversal).
     *
     * @return URL pública (Storage) o nombre del archivo (disco local), para guardar en {@code producto.imagen}
     * @throws IllegalArgumentException si la extensión no está permitida
     * @throws IOException si el archivo no es una imagen válida o no se puede guardar/subir
     */
    public String guardar(MultipartFile imagen) throws IOException {
        validarExtension(imagen.getOriginalFilename());
        String nombreArchivo = UUID.randomUUID() + ".webp";

        BufferedImage redimensionada = Thumbnails.of(imagen.getInputStream())
                .size(LADO_MAXIMO, LADO_MAXIMO)
                .asBufferedImage();
        byte[] bytes = convertirAWebp(redimensionada);

        return usaStorage()
                ? subirAStorage(nombreArchivo, bytes, CONTENT_TYPE_WEBP)
                : guardarEnDisco(nombreArchivo, bytes);
    }

    /** Codifica la imagen como WebP con pérdida usando el writer de ImageIO que aporta webp-imageio. */
    byte[] convertirAWebp(BufferedImage imagen) throws IOException {
        Iterator<ImageWriter> writers = ImageIO.getImageWritersByMIMEType(CONTENT_TYPE_WEBP);
        if (!writers.hasNext()) {
            throw new IOException("No hay un codificador WebP disponible en ImageIO");
        }
        ImageWriter writer = writers.next();
        try {
            ImageWriteParam param = writer.getDefaultWriteParam();
            param.setCompressionMode(ImageWriteParam.MODE_EXPLICIT);
            param.setCompressionType(param.getCompressionTypes()[WebPWriteParam.LOSSY_COMPRESSION]);
            param.setCompressionQuality(CALIDAD_WEBP);

            ByteArrayOutputStream salida = new ByteArrayOutputStream();
            try (ImageOutputStream ios = ImageIO.createImageOutputStream(salida)) {
                writer.setOutput(ios);
                writer.write(null, new IIOImage(imagen, null, null), param);
            }
            return salida.toByteArray();
        } finally {
            writer.dispose();
        }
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

    private void validarExtension(String nombreOriginal) {
        if (nombreOriginal == null || !nombreOriginal.contains(".")) {
            throw new IllegalArgumentException("El archivo no tiene extensión");
        }
        String extension = nombreOriginal
                .substring(nombreOriginal.lastIndexOf('.') + 1)
                .toLowerCase(Locale.ROOT);
        if (!EXTENSIONES_PERMITIDAS.contains(extension)) {
            throw new IllegalArgumentException("Extensión de imagen no permitida: " + extension);
        }
    }
}
