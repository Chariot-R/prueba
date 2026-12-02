package pe.tisolutions.dominio;

import java.util.EnumSet;
import java.util.Set;

/**
 * Estados de una cotización y transiciones permitidas.
 *
 * BORRADOR --> EMITIDA --> EN_NEGOCIACION --> ACEPTADA / RECHAZADA / SIN_RESPUESTA
 *    |
 *    +--> REQUIERE_VISITA (un técnico mide el lugar) --> vuelve a BORRADOR al terminar la visita
 *
 * Al pasar a ACEPTADA se genera la orden de instalación (servicio técnico).
 * BORRADOR y REQUIERE_VISITA son editables (se pueden seguir agregando materiales). Una vez emitida, los precios quedan congelados;
 * para cambiarlos se crea una nueva versión (que al emitirse deja a la original como REEMPLAZADA).
 */
public enum EstadoCotizacion {

    BORRADOR("Borrador"),
    REQUIERE_VISITA("Requiere visita técnica"),
    EMITIDA("Emitida"),
    EN_NEGOCIACION("En negociación"),
    ACEPTADA("Aceptada"),
    RECHAZADA("Rechazada"),
    SIN_RESPUESTA("Sin respuesta"),
    ANULADA("Anulada"),
    REEMPLAZADA("Reemplazada");

    private final String etiqueta;

    EstadoCotizacion(String etiqueta) {
        this.etiqueta = etiqueta;
    }

    public String getEtiqueta() {
        return etiqueta;
    }

    /** Estados a los que el usuario puede pasar manualmente desde el estado actual. */
    public Set<EstadoCotizacion> siguientes() {
        return switch (this) {
            // ANULADA desde borrador: cerrar sin cobrar (por ejemplo, la falla la cubre la garantía)
            case BORRADOR -> EnumSet.of(EMITIDA, REQUIERE_VISITA, ANULADA);
            // Sigue editable mientras se espera la visita; vuelve a BORRADOR sola cuando el técnico
            // termina (o se anula) la visita, o se puede emitir directamente si ya se tienen los datos
            case REQUIERE_VISITA -> EnumSet.of(EMITIDA, ANULADA);
            case EMITIDA -> EnumSet.of(EN_NEGOCIACION, ACEPTADA, RECHAZADA, SIN_RESPUESTA, ANULADA);
            case EN_NEGOCIACION -> EnumSet.of(ACEPTADA, RECHAZADA, SIN_RESPUESTA, ANULADA);
            case SIN_RESPUESTA -> EnumSet.of(EN_NEGOCIACION, ACEPTADA, RECHAZADA, ANULADA);
            case ACEPTADA -> EnumSet.of(ANULADA);
            case RECHAZADA, ANULADA, REEMPLAZADA -> EnumSet.noneOf(EstadoCotizacion.class);
        };
    }

    public boolean puedeCambiarA(EstadoCotizacion destino) {
        return siguientes().contains(destino);
    }

    public boolean esEditable() {
        return this == BORRADOR || this == REQUIERE_VISITA;
    }

    /** Se puede crear una nueva versión mientras la cotización siga abierta con el cliente. */
    public boolean permiteNuevaVersion() {
        return this == EMITIDA || this == EN_NEGOCIACION || this == SIN_RESPUESTA;
    }

    public boolean requiereMotivo() {
        return this == RECHAZADA || this == SIN_RESPUESTA || this == ANULADA || this == REQUIERE_VISITA;
    }
}
