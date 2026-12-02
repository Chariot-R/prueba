package pe.tisolutions.dominio;

/**
 * Orden de compra al proveedor:
 * PENDIENTE (se generó al aceptar la cotización) -> RECIBIDA (llegaron los equipos, con su serie).
 * PEDIDA queda solo para leer órdenes antiguas.
 * Si la cotización se anula antes de recibirla, pasa a ANULADA.
 */
public enum EstadoOrdenCompra {
    PENDIENTE("Por recibir"),
    PEDIDA("Pedida al proveedor"),
    RECIBIDA("Recibida"),
    ANULADA("Anulada");

    private final String etiqueta;

    EstadoOrdenCompra(String etiqueta) {
        this.etiqueta = etiqueta;
    }

    public String getEtiqueta() {
        return etiqueta;
    }

    public boolean abierta() {
        return this == PENDIENTE || this == PEDIDA;
    }
}
