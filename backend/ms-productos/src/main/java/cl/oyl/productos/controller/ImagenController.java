package cl.oyl.productos.controller;

import org.springframework.core.io.ClassPathResource;
import org.springframework.core.io.Resource;
import org.springframework.core.io.UrlResource;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.TimeUnit;

/**
 * Sirve y almacena las imágenes de productos directamente desde el backend (ms-productos).
 */
@RestController
@RequestMapping("/api/productos/imagenes")
public class ImagenController {

    private final Path uploadDir = Paths.get("uploads", "productos");

    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<Map<String, String>> subirImagen(@RequestParam("file") MultipartFile file) {
        if (file.isEmpty()) {
            return ResponseEntity.badRequest().body(Map.of("error", "El archivo de imagen está vacío."));
        }
        try {
            Files.createDirectories(uploadDir);
            String original = file.getOriginalFilename() != null ? file.getOriginalFilename() : "imagen.png";
            String ext = original.contains(".") ? original.substring(original.lastIndexOf('.')) : ".png";
            String nombreArchivo = UUID.randomUUID() + ext.toLowerCase();
            Path destino = uploadDir.resolve(nombreArchivo).normalize();
            Files.copy(file.getInputStream(), destino, StandardCopyOption.REPLACE_EXISTING);

            return ResponseEntity.status(HttpStatus.CREATED).body(Map.of(
                "filename", nombreArchivo,
                "url", "/api/productos/imagenes/" + nombreArchivo
            ));
        } catch (IOException e) {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                .body(Map.of("error", "No se pudo guardar la imagen: " + e.getMessage()));
        }
    }

    @GetMapping("/{filename:.+}")
    public ResponseEntity<Resource> obtenerImagen(@PathVariable String filename) {
        String limpio = Paths.get(filename).getFileName().toString();
        try {
            Path archivoLocal = uploadDir.resolve(limpio).normalize();
            if (Files.exists(archivoLocal) && Files.isReadable(archivoLocal)) {
                Resource resource = new UrlResource(archivoLocal.toUri());
                return responderImagen(resource, limpio);
            }

            ClassPathResource recursoStatic = new ClassPathResource("static/imagenes/" + limpio);
            if (recursoStatic.exists()) {
                return responderImagen(recursoStatic, limpio);
            }

            ClassPathResource fallback = new ClassPathResource("static/imagenes/default.png");
            if (fallback.exists()) {
                return responderImagen(fallback, "default.png");
            }
            return ResponseEntity.notFound().build();
        } catch (Exception e) {
            return ResponseEntity.notFound().build();
        }
    }

    private ResponseEntity<Resource> responderImagen(Resource resource, String filename) {
        String lower = filename.toLowerCase();
        MediaType mediaType = MediaType.IMAGE_PNG;
        if (lower.endsWith(".jpg") || lower.endsWith(".jpeg")) {
            mediaType = MediaType.IMAGE_JPEG;
        } else if (lower.endsWith(".webp")) {
            mediaType = MediaType.parseMediaType("image/webp");
        }
        return ResponseEntity.ok()
            .contentType(mediaType)
            .cacheControl(CacheControl.maxAge(1, TimeUnit.DAYS))
            .body(resource);
    }
}
