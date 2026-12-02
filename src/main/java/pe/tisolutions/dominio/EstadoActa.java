package pe.tisolutions.dominio;

/**
 * Recorrido de un equipo retirado del cliente: RETIRADO -> DEVUELTO.
 * El equipo se cambia con el proveedor (o se repara) y se reinstala: al devolverlo se anota qué se hizo.
 */
public enum EstadoActa {
    RETIRADO("Retirado"),
    DEVUELTO("Devuelto");

    private final String etiqueta;

    EstadoActa(String etiqueta) {
        this.etiqueta = etiqueta;
    }

    public String getEtiqueta() {
        return etiqueta;
    }
}
