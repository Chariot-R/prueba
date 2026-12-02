package pe.tisolutions.dto;

import java.math.BigDecimal;

/** Producto para elegir en la cotización. La disponibilidad es referencial (lo que dijo el proveedor). */
public record ProductoOpcion(Integer id, String nombre, String proveedor, String proveedorTelefono, String unidad,
                             BigDecimal precio, String disponibilidad, String disponibilidadEtiqueta) {
}
