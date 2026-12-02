package pe.tisolutions.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/** Objetos JSON de servicios técnicos, técnicos e informes (módulo 4.3). */
public final class ServicioDtos {

    private ServicioDtos() {
    }

    public record ServicioFila(Integer id, String tipo, String tipoEtiqueta, String estado, String estadoEtiqueta,
                               boolean confirmado, Integer cotizacionId, String cotizacionCodigo, String clienteNombre,
                               Integer tecnicoId, String tecnicoNombre, LocalDateTime inicio, LocalDateTime fin,
                               String direccion, String descripcion, LocalDateTime aprobadoCliente,
                               LocalDateTime confirmadoCliente) {
    }

    /**
     * Disponibilidad que indicó el cliente. dias: LUN..DOM o CUANTO_ANTES; franja: MANANA, TARDE o CUALQUIERA.
     * Se usa tanto para recibirla del cliente como para mostrarla a Ventas y al técnico.
     */
    public record DisponibilidadCliente(List<String> dias, String franja, String direccion, String contacto,
                                        String telefono, String nota, LocalDateTime fecha) {
    }

    public record ServicioDetalle(ServicioFila servicio, String clienteDocumento, String clienteTelefono,
                                  String clienteEmail, String motivoReprogramacion, String motivoAnulacion,
                                  LocalDateTime fechaCreacion, LocalDateTime inicioReal, LocalDateTime finReal,
                                  Integer filaVersion, InformeDto informe, DisponibilidadCliente disponibilidad,
                                  List<ActaDtos.ActaDto> actas) {
    }

    public record InformeDto(String actividades, String datosLugar, String observaciones, LocalDateTime fechaRegistro,
                             List<MaterialDto> materiales, List<FotoDto> fotos) {
    }

    public record MaterialDto(Integer productoId, String descripcion, String unidad, BigDecimal cantidad,
                              String proveedorNombre, BigDecimal precioActual) {
    }

    public record FotoDto(Integer id, String nombre, LocalDateTime fecha) {
    }

    /** Asignar técnico y horario (o reprogramar: entonces el motivo es obligatorio). */
    public record ProgramacionRequest(Integer tecnicoId, LocalDateTime inicio, LocalDateTime fin, String direccion,
                                      String motivo, Integer filaVersion) {
    }

    public record MotivoRequest(String motivo) {
    }

    public record InformeRequest(String actividades, String datosLugar, String observaciones,
                                 List<MaterialRequest> materiales) {
    }

    public record MaterialRequest(Integer productoId, String descripcion, String unidad, BigDecimal cantidad) {
    }

    // ------------------------------------------------------------------ técnicos

    public record TecnicoFila(Integer id, String nombre, String especialidad, String zona, String telefono,
                              boolean activo, Integer usuarioId, String usuarioEmail) {
    }

    public record TecnicoRequest(String nombre, String especialidad, String zona, String telefono, Integer usuarioId) {
    }

    /** Para elegir técnico al programar: si está libre en ese horario y, si no, con qué choca. */
    public record Disponibilidad(Integer id, String nombre, String especialidad, String zona, boolean libre,
                                 String cruce) {
    }

    public record UsuarioTecnicoOpcion(Integer id, String nombre, String email) {
    }
}
