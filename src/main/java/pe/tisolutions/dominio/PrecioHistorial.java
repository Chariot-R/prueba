package pe.tisolutions.dominio;

import jakarta.persistence.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/** Cada cambio de precio o de disponibilidad de un producto (para consultar cómo fue variando). */
@Entity
@Table(name = "producto_precio_historial")
public class PrecioHistorial {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "producto_id", nullable = false)
    private Producto producto;

    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal precio;

    @Enumerated(EnumType.STRING)
    @Column(length = 15)
    private DisponibilidadProducto disponibilidad;

    @Column(nullable = false)
    private LocalDateTime fecha;

    protected PrecioHistorial() {
    }

    public PrecioHistorial(Producto producto) {
        this.producto = producto;
        this.precio = producto.getPrecio();
        this.disponibilidad = producto.getDisponibilidad();
        this.fecha = LocalDateTime.now();
    }

    public Integer getId() { return id; }
    public BigDecimal getPrecio() { return precio; }
    public DisponibilidadProducto getDisponibilidad() { return disponibilidad; }
    public LocalDateTime getFecha() { return fecha; }
}
