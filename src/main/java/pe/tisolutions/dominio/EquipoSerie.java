package pe.tisolutions.dominio;

import jakarta.persistence.*;

/**
 * Número de serie de un equipo comprado (se anota al recibir la orden de compra).
 * Con la serie se sabe, al retirar un equipo del cliente, a qué proveedor y en qué compra se adquirió (garantía).
 */
@Entity
@Table(name = "equipo_serie")
public class EquipoSerie {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "detalle_id", nullable = false, updatable = false)
    private OrdenCompraDetalle detalle;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "producto_id", nullable = false, updatable = false)
    private Producto producto;

    @Column(nullable = false, length = 60, updatable = false)
    private String serie;

    protected EquipoSerie() {
    }

    EquipoSerie(OrdenCompraDetalle detalle, Producto producto, String serie) {
        this.detalle = detalle;
        this.producto = producto;
        this.serie = serie;
    }

    public Integer getId() { return id; }
    public OrdenCompraDetalle getDetalle() { return detalle; }
    public Producto getProducto() { return producto; }
    public String getSerie() { return serie; }
}
