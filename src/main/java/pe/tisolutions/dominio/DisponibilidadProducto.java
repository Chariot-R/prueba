package pe.tisolutions.dominio;

/**
 * Inventario REFERENCIAL: TI Solutions no tiene almacén ni lleva stock.
 * Solo se anota si el proveedor tiene el producto, para saber a quién consultar.
 * La compra real se hace con una orden de compra cuando el cliente acepta la cotización.
 */
public enum DisponibilidadProducto {
    DISPONIBLE("Disponible"),
    CONSULTAR("Consultar al proveedor"),
    NO_DISPONIBLE("No disponible");

    private final String etiqueta;

    DisponibilidadProducto(String etiqueta) {
        this.etiqueta = etiqueta;
    }

    public String getEtiqueta() {
        return etiqueta;
    }
}
