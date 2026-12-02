package pe.tisolutions.web.api;

import org.springframework.core.io.InputStreamResource;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import pe.tisolutions.dto.ServicioDtos.InformeRequest;
import pe.tisolutions.dto.ServicioDtos.ServicioDetalle;
import pe.tisolutions.dto.ServicioDtos.ServicioFila;
import pe.tisolutions.servicio.AlmacenFotos;
import pe.tisolutions.servicio.OrdenesTecnicoService;

import java.util.List;

/** Panel del TÉCNICO: sus órdenes, informe y fotos (solo rol Técnico, ver ConfiguracionSeguridad). */
@RestController
@RequestMapping("/api/intranet/tecnico/ordenes")
public class OrdenesTecnicoController {

    private final OrdenesTecnicoService ordenes;
    private final AlmacenFotos almacen;

    public OrdenesTecnicoController(OrdenesTecnicoService ordenes, AlmacenFotos almacen) {
        this.ordenes = ordenes;
        this.almacen = almacen;
    }

    @GetMapping
    public List<ServicioFila> misOrdenes() {
        return ordenes.misOrdenes();
    }

    @GetMapping("/{id}")
    public ServicioDetalle orden(@PathVariable Integer id) {
        return ordenes.orden(id);
    }

    @PutMapping("/{id}/informe")
    public ServicioDetalle informe(@PathVariable Integer id, @RequestBody InformeRequest req) {
        return ordenes.guardarInforme(id, req);
    }

    @PostMapping(value = "/{id}/fotos", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ServicioDetalle subirFoto(@PathVariable Integer id, @RequestParam("foto") MultipartFile foto) {
        return ordenes.subirFoto(id, foto);
    }

    @DeleteMapping("/{id}/fotos/{fotoId}")
    public ServicioDetalle borrarFoto(@PathVariable Integer id, @PathVariable Integer fotoId) {
        return ordenes.borrarFoto(id, fotoId);
    }

    @GetMapping("/{id}/fotos/{fotoId}")
    public ResponseEntity<InputStreamResource> verFoto(@PathVariable Integer id, @PathVariable Integer fotoId) {
        return FotosRespuesta.de(ordenes.fotoMia(id, fotoId), almacen);
    }

    @PostMapping("/{id}/finalizar")
    public ServicioDetalle finalizar(@PathVariable Integer id) {
        return ordenes.finalizar(id);
    }
}
