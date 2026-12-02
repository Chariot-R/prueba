package pe.tisolutions.dto;

import pe.tisolutions.dominio.AccionCliente;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/** Objetos JSON del portal de clientes. */
public final class PortalDtos {

    private PortalDtos() {
    }

    public record MiCuentaDto(String nombre, String contacto, boolean empresa, String documento, String email,
                              String telefono, List<SolicitudDto> solicitudes, List<CotizacionClienteDto> cotizaciones) {
    }

    /** etapa: texto corto de en qué va el trabajo (para la tabla de "Mis solicitudes"). */
    public record SolicitudDto(Integer id, String codigo, LocalDateTime fecha, String categoria, String descripcion, String estado, String etapa,
                               boolean requiereRespuesta) {
    }

    public record CotizacionClienteDto(Integer id, String codigo, LocalDateTime fecha, LocalDateTime vence, BigDecimal total,
                                       String estado, String estadoEtiqueta, Integer solicitudId, boolean requiereRespuesta) {
    }

    public record NuevaSolicitudRequest(pe.tisolutions.dominio.CategoriaServicio categoria, String descripcion) {
    }

    // ------------------------------------------------------------ respuesta a una cotización

    /** Aceptar, rechazar (el mensaje es el motivo) o comentar. */
    public record RespuestaRequest(AccionCliente accion, String mensaje) {
    }

    public record MensajeRequest(String mensaje) {
    }

    /** autorTipo: CLIENTE o PERSONAL. accion: ACEPTADA, RECHAZADA, EN_NEGOCIACION o null (solo comentario). */
    public record ComentarioDto(LocalDateTime fecha, String autorTipo, String autor, String mensaje, String accion,
                                String cotizacion) {
    }

    // ------------------------------------------------------------ seguimiento de un trabajo

    /**
     * Todo lo que el cliente puede ver de un trabajo: la solicitud, sus cotizaciones (sin costos ni márgenes),
     * la conversación con Ventas, las visitas e instalaciones con su informe, y una línea de tiempo.
     */
    public record SeguimientoDto(Integer solicitudId, String solicitudCodigo, String categoria, String titulo, LocalDateTime fecha, String etapa,
                                 String siguientePaso, List<EventoDto> lineaTiempo,
                                 List<CotizacionPortalDto> cotizaciones, List<ServicioPortalDto> servicios,
                                 String horarioAtencion, String telefonoSugerido) {
    }

    /** realizado = ya ocurrió; false = está programado a futuro o pendiente. */
    public record EventoDto(LocalDateTime fecha, String titulo, String detalle, boolean realizado) {
    }

    public record CotizacionPortalDto(Integer id, String codigo, String estado, String estadoEtiqueta,
                                      LocalDateTime fechaEmision, LocalDateTime vence, boolean vencida,
                                      BigDecimal subtotal, BigDecimal igv, BigDecimal total, String observaciones,
                                      String asesor, List<LineaPortalDto> lineas, List<ComentarioDto> comentarios,
                                      boolean puedeResponder, boolean puedeComentar,
                                      boolean preliminar, boolean visitaPorAprobar) {
    }

    public record LineaPortalDto(int nro, String tipo, String descripcion, String unidad, BigDecimal cantidad,
                                 BigDecimal precioUnitario, BigDecimal importe) {
    }

    public record ServicioPortalDto(Integer id, String tipo, String tipoEtiqueta, String estado, String estadoEtiqueta,
                                    String descripcion, String direccion, LocalDateTime fechaProgramada,
                                    LocalDateTime fechaEstimadaFin, LocalDateTime inicioReal, LocalDateTime finReal,
                                    String tecnico, String cotizacion, LocalDateTime aprobadoCliente,
                                    InformePortalDto informe, ServicioDtos.DisponibilidadCliente disponibilidad,
                                    LocalDateTime confirmadoCliente, List<ActaDtos.ActaDto> actas) {
    }

    public record InformePortalDto(String actividades, String datosLugar, String observaciones, LocalDateTime fecha,
                                   List<MaterialPortalDto> materiales, List<FotoPortalDto> fotos) {
    }

    public record MaterialPortalDto(String descripcion, String unidad, BigDecimal cantidad) {
    }

    public record FotoPortalDto(Integer id, String nombre) {
    }
}
