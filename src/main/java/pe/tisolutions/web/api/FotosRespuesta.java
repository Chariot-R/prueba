package pe.tisolutions.web.api;

import org.springframework.core.io.InputStreamResource;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import pe.tisolutions.dominio.InformeFoto;
import pe.tisolutions.excepcion.RecursoNoEncontradoException;
import pe.tisolutions.servicio.AlmacenFotos;

import java.io.IOException;
import java.util.concurrent.TimeUnit;

/** Devuelve una foto del informe con su tipo real y sin que el navegador la ejecute como otra cosa. */
final class FotosRespuesta {

    private FotosRespuesta() {
    }

    static ResponseEntity<InputStreamResource> de(InformeFoto foto, AlmacenFotos almacen) {
        try {
            return ResponseEntity.ok()
                    .contentType(MediaType.parseMediaType(foto.getTipoMime()))
                    .contentLength(foto.getTamanoBytes())
                    .cacheControl(CacheControl.maxAge(1, TimeUnit.HOURS).cachePrivate())
                    .header(HttpHeaders.CONTENT_DISPOSITION, "inline")
                    .header("X-Content-Type-Options", "nosniff")
                    .body(new InputStreamResource(almacen.abrir(foto.getArchivo())));
        } catch (IOException e) {
            throw new RecursoNoEncontradoException("El archivo de la foto ya no está disponible.");
        }
    }
}
