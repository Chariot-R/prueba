package pe.tisolutions.web.api;

import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import pe.tisolutions.dominio.EstadoServicio;
import pe.tisolutions.dominio.TipoServicio;
import pe.tisolutions.dto.CatalogoDtos.ActivoRequest;
import pe.tisolutions.dto.ServicioDtos.*;
import org.springframework.core.io.InputStreamResource;
import org.springframework.http.ResponseEntity;
import pe.tisolutions.servicio.AlmacenFotos;
import pe.tisolutions.servicio.OrdenesTecnicoService;
import pe.tisolutions.servicio.ServicioTecnicoService;
import pe.tisolutions.servicio.TecnicoService;

import java.time.LocalDateTime;
import java.util.List;

/**
 * Programación de servicios técnicos (Ventas y Administrador) y registro de técnicos.
 * Crear o editar técnicos es solo del Administrador (lo controla ConfiguracionSeguridad).
 */
@RestController
@RequestMapping("/api/intranet")
public class ServiciosController {

    private final ServicioTecnicoService servicios;
    private final TecnicoService tecnicos;
    private final OrdenesTecnicoService ordenes;
    private final AlmacenFotos almacen;

    public ServiciosController(ServicioTecnicoService servicios, TecnicoService tecnicos,
                               OrdenesTecnicoService ordenes, AlmacenFotos almacen) {
        this.servicios = servicios;
        this.tecnicos = tecnicos;
        this.ordenes = ordenes;
        this.almacen = almacen;
    }

    @GetMapping("/servicios")
    public List<ServicioFila> listar(@RequestParam(required = false) EstadoServicio estado,
                                     @RequestParam(required = false) TipoServicio tipo,
                                     @RequestParam(required = false) Integer tecnicoId,
                                     @RequestParam(required = false) Integer cotizacionId,
                                     @RequestParam(defaultValue = "false") boolean incluirCerrados) {
        return servicios.listar(estado, tipo, tecnicoId, cotizacionId, incluirCerrados);
    }

    @GetMapping("/servicios/{id}")
    public ServicioDetalle obtener(@PathVariable Integer id) {
        return servicios.obtener(id);
    }

    @PutMapping("/servicios/{id}/programacion")
    public ServicioDetalle programar(@PathVariable Integer id, @RequestBody ProgramacionRequest req) {
        return servicios.programar(id, req);
    }

    @PostMapping("/servicios/{id}/anular")
    public ServicioDetalle anular(@PathVariable Integer id, @RequestBody MotivoRequest req) {
        return servicios.anular(id, req.motivo());
    }

    /** Horario de atención (para mostrarlo al programar). */
    @GetMapping("/servicios/horario")
    public java.util.Map<String, Object> horario() {
        return servicios.horarioPantalla();
    }

    @GetMapping("/servicios/disponibilidad")
    public List<Disponibilidad> disponibilidad(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime inicio,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime fin,
            @RequestParam(required = false) Integer excluir) {
        return servicios.disponibilidad(inicio, fin, excluir);
    }

    @GetMapping("/servicios/{id}/fotos/{fotoId}")
    public ResponseEntity<InputStreamResource> foto(@PathVariable Integer id, @PathVariable Integer fotoId) {
        return FotosRespuesta.de(ordenes.foto(id, fotoId), almacen);
    }

    // ------------------------------------------------------------------ técnicos

    @GetMapping("/tecnicos")
    public List<TecnicoFila> tecnicos() {
        return tecnicos.listar();
    }

    @GetMapping("/tecnicos/cuentas")
    public List<UsuarioTecnicoOpcion> cuentas() {
        return tecnicos.cuentasTecnico();
    }

    @PostMapping("/tecnicos")
    @ResponseStatus(HttpStatus.CREATED)
    public void crear(@RequestBody TecnicoRequest req) {
        tecnicos.crear(req);
    }

    @PutMapping("/tecnicos/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void editar(@PathVariable Integer id, @RequestBody TecnicoRequest req) {
        tecnicos.editar(id, req);
    }

    @PutMapping("/tecnicos/{id}/activo")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void activo(@PathVariable Integer id, @RequestBody ActivoRequest req) {
        tecnicos.cambiarActivo(id, req.activo());
    }
}
