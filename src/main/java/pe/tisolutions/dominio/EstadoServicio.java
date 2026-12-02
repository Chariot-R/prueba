package pe.tisolutions.dominio;

/**
 * PENDIENTE (sin técnico) --> PROGRAMADO (técnico y fecha) --> EN_PROCESO --> FINALIZADO
 * Se puede ANULAR (con motivo) mientras no esté finalizado. Reprogramar mantiene PROGRAMADO.
 */
public enum EstadoServicio {
    PENDIENTE("Pendiente de programar"),
    PROGRAMADO("Programado"),
    EN_PROCESO("En proceso"),
    FINALIZADO("Finalizado"),
    ANULADO("Anulado");

    private final String etiqueta;

    EstadoServicio(String etiqueta) {
        this.etiqueta = etiqueta;
    }

    public String getEtiqueta() {
        return etiqueta;
    }

    public boolean esActivo() {
        return this != FINALIZADO && this != ANULADO;
    }
}
