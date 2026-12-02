package pe.tisolutions.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/** Objetos JSON de las órdenes de compra al proveedor. */
public final class CompraDtos {

    private CompraDtos() {
    }

    public record OrdenFila(Integer id, String codigo, Integer cotizacionId, String cotizacion, String cliente,
                            String proveedor, String estado, String estadoEtiqueta, BigDecimal total,
                            LocalDateTime fechaCreacion, LocalDateTime fechaRecepcion, int equiposConSerie) {
    }

    public record OrdenDto(Integer id, String codigo, Integer cotizacionId, String cotizacion, String cliente,
                           String proveedor, String proveedorRuc, String proveedorContacto, String proveedorTelefono,
                           String estado, String estadoEtiqueta, BigDecimal total, String comprobante, String nota,
                           LocalDateTime fechaCreacion, LocalDateTime fechaPedido, LocalDateTime fechaRecepcion,
                           List<LineaOrden> lineas) {
    }

    /** seriesEsperadas: cuántas series hay que anotar al recibir (una por unidad; 0 si no lleva serie). */
    public record LineaOrden(Integer id, String descripcion, String unidad, BigDecimal cantidad, BigDecimal costoUnitario,
                             BigDecimal importe, boolean conSerie, int seriesEsperadas, List<String> series) {
    }

    /** series: id de la línea -> números de serie de cada unidad recibida. */
    public record RecepcionRequest(String comprobante, String nota, Map<Integer, List<String>> series) {
    }
}
