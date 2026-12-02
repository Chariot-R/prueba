package pe.tisolutions.dominio;

import jakarta.persistence.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/** Catálogo de productos del proveedor. El precio es referencial, con IGV incluido, y puede cambiar. */
@Entity
@Table(name = "producto")
public class Producto {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "proveedor_id", nullable = false)
    private Proveedor proveedor;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private CategoriaProducto categoria = CategoriaProducto.ACCESORIOS;

    @Column(nullable = false, length = 150)
    private String nombre;

    @Column(length = 60)
    private String marca;

    @Column(length = 60)
    private String modelo;

    @Column(nullable = false, length = 10)
    private String unidad;

    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal precio;

    /** Si el proveedor lo tiene (dato referencial, no es stock). */
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 15)
    private DisponibilidadProducto disponibilidad = DisponibilidadProducto.CONSULTAR;

    /** Equipo con número de serie (cámara, grabador...): la serie se anota al recibir la compra y sirve para la garantía. */
    @Column(name = "con_serie", nullable = false)
    private boolean conSerie;

    @Column(name = "fecha_actualizacion", nullable = false)
    private LocalDateTime fechaActualizacion;

    @Column(nullable = false)
    private Boolean activo = true;

    protected Producto() {
    }

    public Producto(Proveedor proveedor, CategoriaProducto categoria, String nombre, String marca, String modelo,
                    String unidad, BigDecimal precio, DisponibilidadProducto disponibilidad, boolean conSerie) {
        this.fechaActualizacion = LocalDateTime.now();
        actualizar(proveedor, categoria, nombre, marca, modelo, unidad, precio, disponibilidad, conSerie);
    }

    /**
     * Cambia los datos del producto.
     * @return true si cambió el precio o la disponibilidad (hay que guardarlo en el historial).
     */
    public boolean actualizar(Proveedor proveedor, CategoriaProducto categoria, String nombre, String marca,
                              String modelo, String unidad, BigDecimal precio, DisponibilidadProducto disponibilidad,
                              boolean conSerie) {
        boolean cambioPrecioODisp = this.precio == null || this.precio.compareTo(precio) != 0
                || this.disponibilidad != disponibilidad;
        this.proveedor = proveedor;
        this.categoria = categoria;
        this.nombre = nombre;
        this.marca = marca;
        this.modelo = modelo;
        this.unidad = unidad;
        this.precio = precio;
        this.disponibilidad = disponibilidad;
        this.conSerie = conSerie;
        if (cambioPrecioODisp) {
            this.fechaActualizacion = LocalDateTime.now();
        }
        return cambioPrecioODisp;
    }

    public boolean esUnidadEntera() {
        return "UND".equalsIgnoreCase(unidad);
    }

    public Integer getId() { return id; }
    public Proveedor getProveedor() { return proveedor; }
    public CategoriaProducto getCategoria() { return categoria; }
    public String getNombre() { return nombre; }
    public String getMarca() { return marca; }
    public String getModelo() { return modelo; }
    public String getUnidad() { return unidad; }
    public BigDecimal getPrecio() { return precio; }
    public DisponibilidadProducto getDisponibilidad() { return disponibilidad; }
    public boolean isConSerie() { return conSerie; }
    public LocalDateTime getFechaActualizacion() { return fechaActualizacion; }
    public Boolean getActivo() { return activo; }
    public void setActivo(boolean activo) { this.activo = activo; }
}
