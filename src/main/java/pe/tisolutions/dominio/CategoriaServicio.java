package pe.tisolutions.dominio;

/**
 * Tipo de servicio que el cliente pide en su solicitud.
 * Son los mismos 3 servicios que la empresa ofrece en su página web.
 */
public enum CategoriaServicio {
    /** Equipos nuevos: cámaras, alarmas, cerco eléctrico, redes, videoporteros... */
    INSTALACION("Instalación"),
    /** Revisión y limpieza preventiva de un sistema que ya funciona. */
    MANTENIMIENTO("Mantenimiento"),
    /** Algo que falla o dejó de funcionar y hay que revisar o reparar. */
    SOPORTE_TECNICO("Soporte técnico");

    private final String etiqueta;

    CategoriaServicio(String etiqueta) {
        this.etiqueta = etiqueta;
    }

    public String getEtiqueta() {
        return etiqueta;
    }
}
