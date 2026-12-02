package pe.tisolutions.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/** Objetos JSON del catálogo (productos y proveedores, módulo 4.2). */
public final class CatalogoDtos {

    private CatalogoDtos() {
    }

    public record ProductoFila(Integer id, String nombre, String marca, String modelo, String categoria,
                               String categoriaEtiqueta, Integer proveedorId, String proveedorNombre,
                               String proveedorContacto, String proveedorTelefono, String unidad, BigDecimal precio,
                               String disponibilidad, String disponibilidadEtiqueta, boolean conSerie, boolean activo,
                               LocalDateTime fechaActualizacion) {
    }

    public record ProductoRequest(Integer proveedorId, String categoria, String nombre, String marca, String modelo,
                                  String unidad, BigDecimal precio, String disponibilidad, Boolean conSerie) {
    }

    public record HistorialFila(LocalDateTime fecha, BigDecimal precio, String disponibilidad) {
    }

    public record ProveedorFila(Integer id, String nombre, String ruc, String contacto, String telefono,
                                boolean activo, long productos) {
    }

    public record ProveedorRequest(String nombre, String ruc, String contacto, String telefono) {
    }

    public record ActivoRequest(boolean activo) {
    }
}
