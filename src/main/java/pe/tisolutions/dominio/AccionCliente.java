package pe.tisolutions.dominio;

/** Lo que el cliente puede hacer con una cotización desde su cuenta. */
public enum AccionCliente {
    /** Pasa a ACEPTADA y se genera la orden de instalación. */
    ACEPTAR,
    /** Pasa a RECHAZADA; el mensaje es el motivo. */
    RECHAZAR,
    /** Pide cambios o pregunta algo: pasa a EN_NEGOCIACION (si estaba emitida o sin respuesta). */
    COMENTAR
}
