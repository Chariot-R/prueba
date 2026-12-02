package pe.tisolutions.web.api;

import org.springframework.web.bind.annotation.*;
import pe.tisolutions.dto.ActaDtos.*;
import pe.tisolutions.dto.ServicioDtos.ServicioDetalle;
import pe.tisolutions.seguridad.UsuarioActual;
import pe.tisolutions.servicio.ActaEquipoService;

/**
 * Acta de retiro de equipo (AR-001). Cada ruta queda protegida por su zona en ConfiguracionSeguridad:
 *  - /api/intranet/tecnico/...   solo el técnico (y solo en sus órdenes)
 *  - /api/intranet/servicios/... Ventas y Administrador
 *  - /api/portal/...             el cliente dueño del equipo
 */
@RestController
public class ActasController {

    private final ActaEquipoService actas;
    private final UsuarioActual usuarioActual;

    public ActasController(ActaEquipoService actas, UsuarioActual usuarioActual) {
        this.actas = actas;
        this.usuarioActual = usuarioActual;
    }

    // ---------------------------------------------------------------- técnico

    @PostMapping("/api/intranet/tecnico/ordenes/{id}/actas")
    public ServicioDetalle registrar(@PathVariable Integer id, @RequestBody ActaRequest req) {
        return actas.registrar(id, req);
    }

    @DeleteMapping("/api/intranet/tecnico/ordenes/{id}/actas/{actaId}")
    public ServicioDetalle eliminar(@PathVariable Integer id, @PathVariable Integer actaId) {
        return actas.eliminar(id, actaId);
    }

    @GetMapping("/api/intranet/tecnico/actas/{actaId}")
    public ActaDto verTecnico(@PathVariable Integer actaId) {
        return actas.delTecnico(actaId);
    }

    // ---------------------------------------------------------------- Ventas / Administrador

    @GetMapping("/api/intranet/servicios/actas/{actaId}")
    public ActaDto verIntranet(@PathVariable Integer actaId) {
        return actas.paraIntranet(actaId);
    }

    @PostMapping("/api/intranet/servicios/actas/{actaId}/devolucion")
    public ActaDto devolver(@PathVariable Integer actaId, @RequestBody DevolucionRequest req) {
        return actas.devolver(actaId, req);
    }

    // ---------------------------------------------------------------- cliente

    @GetMapping("/api/portal/actas/{actaId}")
    public ActaDto verCliente(@PathVariable Integer actaId) {
        return actas.delCliente(usuarioActual.idCliente(), actaId);
    }
}
