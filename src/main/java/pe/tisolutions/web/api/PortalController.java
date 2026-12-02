package pe.tisolutions.web.api;

import org.springframework.core.io.InputStreamResource;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import pe.tisolutions.dominio.Cliente;
import pe.tisolutions.dominio.Solicitud;
import pe.tisolutions.dto.PortalDtos.*;
import pe.tisolutions.excepcion.ErrorCampo;
import pe.tisolutions.excepcion.ValidacionException;
import pe.tisolutions.repositorio.ClienteRepository;
import pe.tisolutions.repositorio.CotizacionRepository;
import pe.tisolutions.repositorio.SolicitudRepository;
import pe.tisolutions.seguridad.CuentaAutenticada;
import pe.tisolutions.seguridad.UsuarioActual;
import pe.tisolutions.servicio.AlmacenFotos;
import pe.tisolutions.servicio.CotizacionService;
import pe.tisolutions.servicio.NotificacionService;
import pe.tisolutions.servicio.PortalService;

import java.util.List;

/**
 * "Mi cuenta" del CLIENTE. Todo se filtra por el cliente de la sesión:
 * un cliente nunca puede ver solicitudes ni cotizaciones de otro.
 */
@RestController
@RequestMapping("/api/portal")
public class PortalController {

    private final UsuarioActual usuarioActual;
    private final ClienteRepository clientes;
    private final SolicitudRepository solicitudes;
    private final CotizacionRepository cotizaciones;
    private final PortalService portal;
    private final CotizacionService cotizacionService;
    private final AlmacenFotos almacen;
    private final NotificacionService avisos;

    public PortalController(UsuarioActual usuarioActual, ClienteRepository clientes,
                            SolicitudRepository solicitudes, CotizacionRepository cotizaciones,
                            PortalService portal, CotizacionService cotizacionService, AlmacenFotos almacen,
                            NotificacionService avisos) {
        this.avisos = avisos;
        this.usuarioActual = usuarioActual;
        this.clientes = clientes;
        this.solicitudes = solicitudes;
        this.cotizaciones = cotizaciones;
        this.portal = portal;
        this.cotizacionService = cotizacionService;
        this.almacen = almacen;
    }

    @GetMapping("/mi-cuenta")
    @Transactional(readOnly = true)
    public MiCuentaDto miCuenta() {
        CuentaAutenticada cuenta = usuarioActual.cuenta();
        Integer clienteId = usuarioActual.idCliente();
        Cliente c = clientes.findById(clienteId).orElseThrow();
        return new MiCuentaDto(c.getNombreRazonSocial(), cuenta.getNombre(), c.isEmpresa(), c.getDocumento(),
                cuenta.getEmail(), c.getTelefono(),
                portal.solicitudesDe(clienteId),
                cotizaciones.findByClienteIdAndEstadoInOrderByFechaDesc(clienteId, PortalService.VISIBLES).stream()
                        .map(k -> new CotizacionClienteDto(k.getId(), k.getCodigoCompleto(), k.getFecha(),
                                k.getFechaVencimiento(), k.getMontoTotal(), k.getEstado().name(), k.getEstado().getEtiqueta(),
                                k.getSolicitud() == null ? null : k.getSolicitud().getId(), portal.pendienteDeCliente(k)))
                        .toList());
    }

    @PostMapping("/solicitudes")
    @ResponseStatus(HttpStatus.CREATED)
    @Transactional
    public void nuevaSolicitud(@RequestBody NuevaSolicitudRequest req) {
        String d = req.descripcion() == null ? "" : req.descripcion().trim();
        List<ErrorCampo> errores = new java.util.ArrayList<>();
        if (req.categoria() == null) {
            errores.add(new ErrorCampo("categoria", "Elige el tipo de servicio que necesitas."));
        }
        if (d.length() < 10 || d.length() > 300) {
            errores.add(new ErrorCampo("descripcion", "Describe lo que necesitas (entre 10 y 300 caracteres)."));
        }
        if (!errores.isEmpty()) {
            throw new ValidacionException(errores);
        }
        Cliente cliente = clientes.findById(usuarioActual.idCliente()).orElseThrow();
        Solicitud s = solicitudes.saveAndFlush(Solicitud.desdeWeb(cliente, req.categoria(), d));
        avisos.avisar(NotificacionService.SOLICITUD, "Nueva solicitud " + s.getCodigo() + " de " + cliente.getNombreRazonSocial(),
                req.categoria().getEtiqueta() + ": " + d,
                "/intranet/cotizaciones/nueva?cliente=" + cliente.getId() + "&solicitud=" + s.getId());
    }

    /** Seguimiento completo de una solicitud: visitas, cotizaciones, respuesta, instalación e informe. */
    @GetMapping("/solicitudes/{id}")
    public SeguimientoDto seguimientoSolicitud(@PathVariable Integer id) {
        return portal.deSolicitud(usuarioActual.idCliente(), id);
    }

    /** Lo mismo, entrando por una cotización (las que Ventas creó sin solicitud web). */
    @GetMapping("/cotizaciones/{id}")
    public SeguimientoDto seguimientoCotizacion(@PathVariable Integer id) {
        return portal.deCotizacion(usuarioActual.idCliente(), id);
    }

    /** Aceptar, rechazar o comentar (pedir cambios) una cotización. */
    @PostMapping("/cotizaciones/{id}/respuesta")
    public SeguimientoDto responder(@PathVariable Integer id, @RequestBody RespuestaRequest req) {
        Integer clienteId = usuarioActual.idCliente();
        cotizacionService.responderComoCliente(id, clienteId, usuarioActual.cuenta().getNombre(), req.accion(), req.mensaje());
        return portal.deCotizacion(clienteId, id);
    }

    @GetMapping("/servicios/{id}/fotos/{fotoId}")
    public ResponseEntity<InputStreamResource> foto(@PathVariable Integer id, @PathVariable Integer fotoId) {
        return FotosRespuesta.de(portal.foto(usuarioActual.idCliente(), id, fotoId), almacen);
    }
}
