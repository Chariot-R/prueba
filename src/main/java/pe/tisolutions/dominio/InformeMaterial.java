package pe.tisolutions.dominio;

import jakarta.persistence.*;

import java.math.BigDecimal;

/** Material que el técnico estimó (en una visita) o usó (en una instalación). */
@Entity
@Table(name = "informe_material")
public class InformeMaterial {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "informe_id", nullable = false)
    private InformeTecnico informe;

    /** Opcional: si el material está en el catálogo. */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "producto_id")
    private Producto producto;

    @Column(nullable = false, length = 150)
    private String descripcion;

    @Column(nullable = false, length = 10)
    private String unidad;

    @Column(nullable = false, precision = 10, scale = 2)
    private BigDecimal cantidad;

    protected InformeMaterial() {
    }

    public InformeMaterial(Producto producto, String descripcion, String unidad, BigDecimal cantidad) {
        this.producto = producto;
        this.descripcion = descripcion;
        this.unidad = unidad;
        this.cantidad = cantidad;
    }

    void asignarInforme(InformeTecnico informe) {
        this.informe = informe;
    }

    public Integer getId() { return id; }
    public Producto getProducto() { return producto; }
    public String getDescripcion() { return descripcion; }
    public String getUnidad() { return unidad; }
    public BigDecimal getCantidad() { return cantidad; }
}
