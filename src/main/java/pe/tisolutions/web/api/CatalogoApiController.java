package pe.tisolutions.web.api;

import org.springframework.data.domain.PageRequest;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import pe.tisolutions.dto.ProductoOpcion;
import pe.tisolutions.dto.SolicitudOpcion;
import pe.tisolutions.repositorio.CotizacionRepository;
import pe.tisolutions.repositorio.ProductoRepository;
import pe.tisolutions.servicio.CotizacionService;
import pe.tisolutions.servicio.EstadoSolicitudService;
import pe.tisolutions.repositorio.SolicitudRepository;

import java.util.List;
import java.util.Objects;

/** Datos de apoyo para el formulario: búsqueda de productos y solicitudes del cliente. */
@RestController
@RequestMapping("/api/intranet/catalogo")
public class CatalogoApiController {

    private final ProductoRepository productos;
    private final SolicitudRepository solicitudes;
    private final CotizacionRepository cotizaciones;
    private final CotizacionService cotizacionService;

    public CatalogoApiController(ProductoRepository productos, SolicitudRepository solicitudes,
                                 CotizacionRepository cotizaciones, CotizacionService cotizacionService) {
        this.productos = productos;
        this.solicitudes = solicitudes;
        this.cotizaciones = cotizaciones;
        this.cotizacionService = cotizacionService;
    }

    @GetMapping("/productos")
    @Transactional(readOnly = true)
    public List<ProductoOpcion> buscarProductos(@RequestParam(defaultValue = "") String q) {
        return productos.buscarActivos(q.trim(), PageRequest.of(0, 15)).stream()
                .map(p -> new ProductoOpcion(p.getId(), p.getNombre(), p.getProveedor().getNombre(),
                        p.getProveedor().getTelefono(), p.getUnidad(), p.getPrecio(),
                        p.getDisponibilidad().name(), p.getDisponibilidad().getEtiqueta()))
                .toList();
    }

    @GetMapping("/clientes/{clienteId}/solicitudes")
    @Transactional(readOnly = true)
    public List<SolicitudOpcion> solicitudesAbiertas(@PathVariable Integer clienteId,
                                                     @RequestParam(required = false) Integer cotizacionId) {
        // Al editar una cotización, su propia solicitud debe seguir apareciendo (aunque ya esté cotizada)
        var propia = cotizacionId == null ? null : cotizaciones.findById(cotizacionId).orElse(null);
        String codigoPropio = propia == null ? null : propia.getCodigo();
        Integer solicitudPropia = propia == null || propia.getSolicitud() == null ? null : propia.getSolicitud().getId();
        return solicitudes.findByClienteIdOrderByFechaCreacionDesc(clienteId).stream()
                // Solo las que siguen por cotizar: nuevas o en atención (no cotizadas, atendidas ni cerradas)
                .filter(s -> EstadoSolicitudService.COTIZABLES.contains(s.getEstado()) || s.getId().equals(solicitudPropia))
                // Una solicitud con otra cotización en curso no se ofrece: se trabaja con "Nueva versión"
                .filter(s -> cotizacionService.cotizacionEnCurso(s.getId(), codigoPropio).isEmpty())
                .map(s -> new SolicitudOpcion(s.getId(),
                        s.getCodigo() + " · " + s.getCategoria().getEtiqueta() + " · "
                                + Objects.toString(s.getDescripcion(), s.getCanal()),
                        s.getEstado().name()))
                .toList();
    }
}
