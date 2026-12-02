package pe.tisolutions.dominio;

import java.util.Set;

/**
 * Recorrido de un equipo retirado del cliente: RETIRADO -> DEVUELTO.
 * En la práctica el equipo se cambia con el proveedor (o se repara) y se reinstala, así que no se
 * sigue paso por paso: al devolverlo se anota qué se hizo. EN_TALLER, EN_GARANTIA y LISTO quedan
 * solo para leer actas antiguas que los usaron.
 */
public enum EstadoActa {
    RETIRADO("Retirado"),
    EN_TALLER("En taller"),
    EN_GARANTIA("En garantía con el proveedor"),
    LISTO("Listo para devolver"),
    DEVUELTO("Devuelto");

    private final String etiqueta;

    EstadoActa(String etiqueta) {
        this.etiqueta = etiqueta;
    }

    public String getEtiqueta() {
        return etiqueta;
    }

    /** Ya no hay estados intermedios que elegir: lo único que sigue es registrar la devolución. */
    public Set<EstadoActa> siguientes() {
        return Set.of();
    }
}
