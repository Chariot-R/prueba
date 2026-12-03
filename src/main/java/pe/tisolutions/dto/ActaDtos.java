package pe.tisolutions.dto;

import java.time.LocalDateTime;

/** Objetos JSON del acta de retiro de equipo (AR-001). */
public final class ActaDtos {

    private ActaDtos() {
    }

    /** Lo mismo lo ven el técnico, Ventas y el cliente (no tiene costos ni datos internos). */
    public record ActaDto(Integer id, String codigo, Integer servicioId, String servicioTipo, String cotizacion,
                          String clienteNombre, String clienteDocumento, String clienteTelefono, String direccion,
                          String tecnico, Integer productoId, String descripcion, String marca, String modelo,
                          String serie, String estadoFisico, String accesorios, String falla,
                          boolean aplicaGarantia, String garantiaDetalle, String estado, String estadoEtiqueta,
                          LocalDateTime fechaRetiro, LocalDateTime fechaDevolucion, String observacionDevolucion) {
    }

    /** Lo que llena el técnico al llevarse el equipo. */
    public record ActaRequest(Integer productoId, String descripcion, String marca, String modelo, String serie,
                              String estadoFisico, String accesorios, String falla) {
    }

    public record DevolucionRequest(String observacion) {
    }
}
