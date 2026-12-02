package pe.tisolutions.dominio;

import jakarta.persistence.*;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.List;

/** Una línea de la orden de compra. Si es un equipo con serie, al recibirlo se anota una serie por unidad. */
@Entity
@Table(name = "orden_compra_detalle")
public class OrdenCompraDetalle {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "orden_id", nullable = false, updatable = false)
    private OrdenCompra orden;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "producto_id", nullable = false, updatable = false)
    private Producto producto;

    @Column(nullable = false, length = 200)
    private String descripcion;

    @Column(nullable = false, length = 10)
    private String unidad;

    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal cantidad;

    @Column(name = "costo_unitario", nullable = false, precision = 12, scale = 2)
    private BigDecimal costoUnitario;

    @Column(name = "con_serie", nullable = false)
    private boolean conSerie;

    @OneToMany(mappedBy = "detalle", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("id")
    private List<EquipoSerie> series = new ArrayList<>();

    protected OrdenCompraDetalle() {
    }

    public OrdenCompraDetalle(Producto producto, String descripcion, String unidad, BigDecimal cantidad,
                              BigDecimal costoUnitario) {
        this.producto = producto;
        this.descripcion = descripcion;
        this.unidad = unidad;
        this.cantidad = cantidad;
        this.costoUnitario = costoUnitario;
        this.conSerie = producto.isConSerie();
    }

    void setOrden(OrdenCompra orden) {
        this.orden = orden;
    }

    public BigDecimal getImporte() {
        return cantidad.multiply(costoUnitario).setScale(2, RoundingMode.HALF_UP);
    }

    /** Cuántas series hay que anotar al recibir (una por unidad). */
    public int seriesEsperadas() {
        return conSerie ? cantidad.setScale(0, RoundingMode.UP).intValue() : 0;
    }

    public void agregarSerie(String serie) {
        series.add(new EquipoSerie(this, producto, serie));
    }

    public Integer getId() { return id; }
    public OrdenCompra getOrden() { return orden; }
    public Producto getProducto() { return producto; }
    public String getDescripcion() { return descripcion; }
    public String getUnidad() { return unidad; }
    public BigDecimal getCantidad() { return cantidad; }
    public BigDecimal getCostoUnitario() { return costoUnitario; }
    public boolean isConSerie() { return conSerie; }
    public List<EquipoSerie> getSeries() { return series; }
}
