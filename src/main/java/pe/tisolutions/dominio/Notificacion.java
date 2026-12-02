package pe.tisolutions.dominio;

import jakarta.persistence.*;

import java.time.LocalDateTime;

/**
 * Aviso para Ventas y el administrador: algo que hizo un cliente o un técnico
 * (comentó, aceptó, rechazó, terminó un informe...).
 * Quién la leyó se guarda aparte (notificacion_leida), porque cada usuario marca las suyas.
 */
@Entity
@Table(name = "notificacion")
public class Notificacion {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    @Column(nullable = false, length = 20, updatable = false)
    private String tipo;

    @Column(nullable = false, length = 100, updatable = false)
    private String titulo;

    @Column(length = 300, updatable = false)
    private String detalle;

    @Column(nullable = false, length = 100, updatable = false)
    private String enlace;

    @Column(nullable = false, updatable = false)
    private LocalDateTime fecha = LocalDateTime.now();

    protected Notificacion() {
    }

    public Notificacion(String tipo, String titulo, String detalle, String enlace) {
        this.tipo = tipo;
        this.titulo = recortar(titulo, 100);
        this.detalle = detalle == null ? null : recortar(detalle, 300);
        this.enlace = enlace;
    }

    private static String recortar(String s, int max) {
        return s.length() <= max ? s : s.substring(0, max - 3) + "...";
    }

    public Integer getId() { return id; }
    public String getTipo() { return tipo; }
    public String getTitulo() { return titulo; }
    public String getDetalle() { return detalle; }
    public String getEnlace() { return enlace; }
    public LocalDateTime getFecha() { return fecha; }
}
