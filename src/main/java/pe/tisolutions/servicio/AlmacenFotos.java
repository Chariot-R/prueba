package pe.tisolutions.servicio;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.multipart.MultipartFile;
import pe.tisolutions.excepcion.ErrorCampo;
import pe.tisolutions.excepcion.ValidacionException;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.UUID;

/**
 * Guarda las fotos de los informes en una carpeta del servidor (fuera del proyecto y de GitHub).
 * Nunca se usa el nombre que manda el navegador para guardar: se genera uno aleatorio.
 * El tipo se comprueba leyendo los primeros bytes del archivo, no por la extensión (HU-08: "archivo no válido").
 */
@Component
public class AlmacenFotos {

    public static final long TAMANO_MAXIMO = 5L * 1024 * 1024;

    private final Path carpeta;

    public AlmacenFotos(@Value("${app.archivos.ruta}") String ruta) {
        this.carpeta = Path.of(ruta).toAbsolutePath().normalize();
    }

    public record Guardada(String archivo, String tipoMime, int tamano) {
    }

    public Guardada guardar(MultipartFile archivo) {
        if (archivo == null || archivo.isEmpty()) {
            throw invalido("Selecciona una foto.");
        }
        if (archivo.getSize() > TAMANO_MAXIMO) {
            throw invalido("La foto pesa más de 5 MB. Toma una de menor resolución.");
        }
        try {
            byte[] datos = archivo.getBytes();
            String tipo = detectarTipo(datos);
            if (tipo == null) {
                throw invalido("El archivo no es una imagen válida (solo JPG, PNG o WEBP).");
            }
            String extension = switch (tipo) {
                case "image/png" -> ".png";
                case "image/webp" -> ".webp";
                default -> ".jpg";
            };
            String nombre = UUID.randomUUID() + extension;
            Files.createDirectories(carpeta);
            Files.write(carpeta.resolve(nombre), datos);
            return new Guardada(nombre, tipo, datos.length);
        } catch (IOException e) {
            throw new UncheckedIOException("No se pudo guardar la foto", e);
        }
    }

    public InputStream abrir(String archivo) throws IOException {
        return Files.newInputStream(ruta(archivo));
    }

    public void borrar(String archivo) {
        try {
            Files.deleteIfExists(ruta(archivo));
        } catch (IOException ignorado) {
            // si no se puede borrar el archivo, el registro igual se elimina
        }
    }

    private Path ruta(String archivo) {
        Path p = carpeta.resolve(archivo).normalize();
        if (!p.startsWith(carpeta)) {
            throw new IllegalArgumentException("Ruta no permitida");
        }
        return p;
    }

    /** JPG: FF D8 FF · PNG: 89 50 4E 47 · WEBP: "RIFF" .... "WEBP" */
    static String detectarTipo(byte[] d) {
        if (d.length >= 3 && (d[0] & 0xFF) == 0xFF && (d[1] & 0xFF) == 0xD8 && (d[2] & 0xFF) == 0xFF) return "image/jpeg";
        if (d.length >= 4 && (d[0] & 0xFF) == 0x89 && d[1] == 'P' && d[2] == 'N' && d[3] == 'G') return "image/png";
        if (d.length >= 12 && d[0] == 'R' && d[1] == 'I' && d[2] == 'F' && d[3] == 'F'
                && d[8] == 'W' && d[9] == 'E' && d[10] == 'B' && d[11] == 'P') return "image/webp";
        return null;
    }

    private static ValidacionException invalido(String mensaje) {
        return new ValidacionException(List.of(new ErrorCampo("foto", mensaje)));
    }
}
