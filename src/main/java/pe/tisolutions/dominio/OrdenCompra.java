package pe.tisolutions.dominio;

import jakarta.persistence.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * Orden de compra (OC-001) a UN proveedor, generada al aceptar la cotización.
 * La empresa no tiene almacén: compra recién cuando el cliente acepta.
 */
@Entity
@Table(name = "orden_compra")
public class OrdenCompra {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "cotizacion_id", nullable = false, updatable = false)
    private Cotizacion cotizacion;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "proveedor_id", nullable = false, updatable = false)
    private Proveedor proveedor;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private EstadoOrdenCompra estado = EstadoOrdenCompra.PENDIENTE;

    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal total = BigDecimal.ZERO;

    @Column(length = 30)
    private String comprobante;

    @Column(length = 300)
    private String nota;

    @Column(name = "fecha_creacion", nullable = false, updatable = false)
    private LocalDateTime fechaCreacion = LocalDateTime.now();

    @Column(name = "fecha_pedido")
    private LocalDateTime fechaPedido;

    @Column(name = "fecha_recepcion")
    private LocalDateTime fechaRecepcion;

    @OneToMany(mappedBy = "orden", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("id")
    private List<OrdenCompraDetalle> detalles = new ArrayList<>();

    protected OrdenCompra() {
    }

    public OrdenCompra(Cotizacion cotizacion, Proveedor proveedor) {
        this.cotizacion = cotizacion;
        this.proveedor = proveedor;
    }

    public void agregar(OrdenCompraDetalle d) {
        d.setOrden(this);
        detalles.add(d);
        total = total.add(d.getImporte());
    }

    public String getCodigo() {
        return String.format("OC-%03d", id);
    }

    public void marcarRecibida(String comprobante, String nota) {
        if (fechaPedido == null) fechaPedido = LocalDateTime.now();
        estado = EstadoOrdenCompra.RECIBIDA;
        fechaRecepcion = LocalDateTime.now();
        this.comprobante = comprobante;
        if (nota != null) this.nota = nota;
    }

    public void anular(String nota) {
        estado = EstadoOrdenCompra.ANULADA;
        this.nota = nota;
    }

    public boolean tieneEquiposConSerie() {
        return detalles.stream().anyMatch(OrdenCompraDetalle::isConSerie);
    }

    public Integer getId() { return id; }
    public Cotizacion getCotizacion() { return cotizacion; }
    public Proveedor getProveedor() { return proveedor; }
    public EstadoOrdenCompra getEstado() { return estado; }
    public BigDecimal getTotal() { return total; }
    public String getComprobante() { return comprobante; }
    public String getNota() { return nota; }
    public LocalDateTime getFechaCreacion() { return fechaCreacion; }
    public LocalDateTime getFechaPedido() { return fechaPedido; }
    public LocalDateTime getFechaRecepcion() { return fechaRecepcion; }
    public List<OrdenCompraDetalle> getDetalles() { return detalles; }
}
