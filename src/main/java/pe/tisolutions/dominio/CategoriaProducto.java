package pe.tisolutions.dominio;

/** Categorías del catálogo, según los servicios de TI Solutions. */
public enum CategoriaProducto {
    CCTV("CCTV / videovigilancia"),
    REDES("Redes"),
    CABLEADO("Cableado"),
    CANALIZACION("Canalización (Conduit, cajas, canaletas)"),
    CERCO("Cerco eléctrico"),
    INCENDIO("Detección de incendios (DACI)"),
    INTRUSION("Intrusión / alarmas"),
    ENERGIA("Energía"),
    ACCESORIOS("Accesorios");

    private final String etiqueta;

    CategoriaProducto(String etiqueta) {
        this.etiqueta = etiqueta;
    }

    public String getEtiqueta() {
        return etiqueta;
    }
}
