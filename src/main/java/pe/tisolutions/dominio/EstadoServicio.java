package pe.tisolutions.dominio;

/**
 * PENDIENTE (sin técnico) --> PROGRAMADO (técnico y fecha) --> FINALIZADO (el técnico cerró su informe).
 * Se puede ANULAR (con motivo) mientras no esté finalizado. Reprogramar mantiene PROGRAMADO.
 */
public enum EstadoServicio {
    PENDIENTE("Pendiente de programar"),
    PROGRAMADO("Programado"),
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
