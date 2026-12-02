package pe.tisolutions.dominio;

import jakarta.persistence.*;

import java.time.LocalDateTime;

/**
 * Mensaje de la conversación entre el cliente y Ventas sobre una cotización.
 * Si el cliente aceptó, rechazó o pidió cambios, la decisión queda en {@code accion}.
 */
@Entity
@Table(name = "cotizacion_comentario")
public class ComentarioCotizacion {

    public static final String CLIENTE = "CLIENTE";
    public static final String PERSONAL = "PERSONAL";

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "cotizacion_id", nullable = false, updatable = false)
    private Cotizacion cotizacion;

    @Column(name = "autor_tipo", nullable = false, length = 10, updatable = false)
    private String autorTipo;

    @Column(name = "autor_nombre", nullable = false, length = 100, updatable = false)
    private String autorNombre;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "usuario_id", updatable = false)
    private Usuario usuario;

    @Column(nullable = false, length = 500, updatable = false)
    private String mensaje;

    @Enumerated(EnumType.STRING)
    @Column(length = 15, updatable = false)
    private EstadoCotizacion accion;

    @Column(nullable = false, updatable = false)
    private LocalDateTime fecha = LocalDateTime.now();

    protected ComentarioCotizacion() {
    }

    public static ComentarioCotizacion delCliente(Cotizacion c, String nombre, String mensaje, EstadoCotizacion accion) {
        ComentarioCotizacion m = new ComentarioCotizacion();
        m.cotizacion = c;
        m.autorTipo = CLIENTE;
        m.autorNombre = recortar(nombre, 100);
        m.mensaje = mensaje;
        m.accion = accion;
        return m;
    }

    public static ComentarioCotizacion delPersonal(Cotizacion c, Usuario usuario, String nombre, String mensaje) {
        ComentarioCotizacion m = new ComentarioCotizacion();
        m.cotizacion = c;
        m.autorTipo = PERSONAL;
        m.usuario = usuario;
        m.autorNombre = recortar(nombre, 100);
        m.mensaje = mensaje;
        return m;
    }

    private static String recortar(String s, int max) {
        return s == null ? "" : s.length() <= max ? s : s.substring(0, max);
    }

    public Integer getId() { return id; }
    public Cotizacion getCotizacion() { return cotizacion; }
    public String getAutorTipo() { return autorTipo; }
    public String getAutorNombre() { return autorNombre; }
    public String getMensaje() { return mensaje; }
    public EstadoCotizacion getAccion() { return accion; }
    public LocalDateTime getFecha() { return fecha; }
}
