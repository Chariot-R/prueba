package pe.tisolutions.servicio;

import org.springframework.stereotype.Service;
import pe.tisolutions.dominio.*;
import pe.tisolutions.repositorio.CotizacionRepository;
import pe.tisolutions.repositorio.ServicioTecnicoRepository;

import java.util.EnumSet;
import java.util.List;
import java.util.Set;

/**
 * Estado de la solicitud del cliente. Avanza SOLO, según lo que pasa con sus cotizaciones y servicios:
 *
 *   NUEVA        el cliente la envió y todavía no tiene cotización
 *   EN_ATENCION  Ventas armó una cotización (borrador) o pidió una visita técnica
 *   COTIZADA     la cotización se emitió y se espera la respuesta del cliente
 *   ATENDIDA     el cliente aceptó (el trabajo está por hacerse o en curso)
 *   CERRADA      el trabajo terminó, o la cotización fue rechazada o anulada
 *
 * Al crear una cotización solo se ofrecen las solicitudes NUEVA o EN_ATENCION.
 * Se recalcula cada vez que cambia una cotización o termina una instalación (en la misma transacción).
 */
@Service
public class EstadoSolicitudService {

    private static final Set<EstadoCotizacion> ESPERANDO_CLIENTE =
            EnumSet.of(EstadoCotizacion.EMITIDA, EstadoCotizacion.EN_NEGOCIACION, EstadoCotizacion.SIN_RESPUESTA);
    private static final Set<EstadoCotizacion> EN_PREPARACION =
            EnumSet.of(EstadoCotizacion.BORRADOR, EstadoCotizacion.REQUIERE_VISITA);
    private static final Set<EstadoCotizacion> SIN_VENTA =
            EnumSet.of(EstadoCotizacion.RECHAZADA, EstadoCotizacion.ANULADA);

    /** Estados en los que la solicitud todavía se puede cotizar. */
    public static final List<EstadoSolicitud> COTIZABLES = List.of(EstadoSolicitud.NUEVA, EstadoSolicitud.EN_ATENCION);

    private final CotizacionRepository cotizaciones;
    private final ServicioTecnicoRepository servicios;

    public EstadoSolicitudService(CotizacionRepository cotizaciones, ServicioTecnicoRepository servicios) {
        this.cotizaciones = cotizaciones;
        this.servicios = servicios;
    }

    /** Recalcula y guarda el estado de la solicitud (si la hay). */
    public void actualizar(Solicitud s) {
        if (s == null) return;
        s.setEstado(calcular(s));
    }

    private EstadoSolicitud calcular(Solicitud s) {
        List<Cotizacion> lista = cotizaciones.findBySolicitudIdOrderByFechaAscIdAsc(s.getId());
        List<Cotizacion> aceptadas = lista.stream().filter(c -> c.getEstado() == EstadoCotizacion.ACEPTADA).toList();
        if (!aceptadas.isEmpty()) {
            boolean terminada = aceptadas.stream().anyMatch(c -> servicios.existsByCotizacionIdAndTipoAndEstadoIn(
                    c.getId(), TipoServicio.INSTALACION, List.of(EstadoServicio.FINALIZADO)));
            return terminada ? EstadoSolicitud.CERRADA : EstadoSolicitud.ATENDIDA;
        }
        if (lista.stream().anyMatch(c -> ESPERANDO_CLIENTE.contains(c.getEstado()))) return EstadoSolicitud.COTIZADA;
        if (lista.stream().anyMatch(c -> EN_PREPARACION.contains(c.getEstado()))) return EstadoSolicitud.EN_ATENCION;
        if (lista.stream().anyMatch(c -> SIN_VENTA.contains(c.getEstado()))) return EstadoSolicitud.CERRADA;
        return EstadoSolicitud.NUEVA;
    }
}
