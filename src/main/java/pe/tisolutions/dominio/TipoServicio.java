package pe.tisolutions.dominio;

public enum TipoServicio {
    /** Antes de cotizar: el técnico va a medir y revisar el lugar (p. ej. metros de Conduit). */
    VISITA("Visita técnica"),
    /** Cotización aceptada: instalación o trabajo contratado. */
    INSTALACION("Instalación");

    private final String etiqueta;

    TipoServicio(String etiqueta) {
        this.etiqueta = etiqueta;
    }

    public String getEtiqueta() {
        return etiqueta;
    }
}
