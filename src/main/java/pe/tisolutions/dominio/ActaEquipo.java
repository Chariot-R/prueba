package pe.tisolutions.dominio;

import jakarta.persistence.*;

import java.time.LocalDateTime;

/**
 * Acta de retiro de equipo (AR-001): constancia de que el técnico se llevó un equipo del cliente
 * (para repararlo o enviarlo a garantía), en qué estado lo recibió y con qué accesorios.
 * El cliente confirma la entrega y, al final, la devolución.
 */
@Entity
@Table(name = "acta_equipo")
public class ActaEquipo {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "servicio_id", nullable = false, updatable = false)
    private ServicioTecnico servicio;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "tecnico_id", nullable = false, updatable = false)
    private Tecnico tecnico;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "producto_id", updatable = false)
    private Producto producto;

    @Column(nullable = false, length = 150)
    private String descripcion;

    @Column(length = 60)
    private String marca;

    @Column(length = 60)
    private String modelo;

    @Column(nullable = false, length = 60)
    private String serie;

    @Column(name = "estado_fisico", nullable = false, length = 300)
    private String estadoFisico;

    @Column(length = 200)
    private String accesorios;

    @Column(nullable = false, length = 300)
    private String falla;

    @Column(name = "aplica_garantia", nullable = false)
    private boolean aplicaGarantia;

    @Column(name = "garantia_detalle", nullable = false, length = 200)
    private String garantiaDetalle;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 12)
    private EstadoActa estado = EstadoActa.RETIRADO;

    @Column(length = 300)
    private String nota;

    @Column(name = "fecha_retiro", nullable = false, updatable = false)
    private LocalDateTime fechaRetiro = LocalDateTime.now();

    @Column(name = "confirmado_retiro")
    private LocalDateTime confirmadoRetiro;

    @Column(name = "fecha_taller")
    private LocalDateTime fechaTaller;

    @Column(name = "fecha_garantia")
    private LocalDateTime fechaGarantia;

    @Column(name = "fecha_listo")
    private LocalDateTime fechaListo;

    @Column(name = "fecha_devolucion")
    private LocalDateTime fechaDevolucion;

    @Column(name = "observacion_devolucion", length = 300)
    private String observacionDevolucion;

    @Column(name = "confirmado_devolucion")
    private LocalDateTime confirmadoDevolucion;

    protected ActaEquipo() {
    }

    public ActaEquipo(ServicioTecnico servicio, Tecnico tecnico, Producto producto, String descripcion, String marca,
                      String modelo, String serie, String estadoFisico, String accesorios, String falla,
                      boolean aplicaGarantia, String garantiaDetalle) {
        this.servicio = servicio;
        this.tecnico = tecnico;
        this.producto = producto;
        this.descripcion = descripcion;
        this.marca = marca;
        this.modelo = modelo;
        this.serie = serie;
        this.estadoFisico = estadoFisico;
        this.accesorios = accesorios;
        this.falla = falla;
        this.aplicaGarantia = aplicaGarantia;
        this.garantiaDetalle = garantiaDetalle;
    }

    /** Código para mostrar: AR-001, AR-002... */
    public String getCodigo() {
        return String.format("AR-%03d", id);
    }

    public void devolver(String observacion) {
        this.estado = EstadoActa.DEVUELTO;
        this.fechaDevolucion = LocalDateTime.now();
        this.observacionDevolucion = observacion;
    }

    public Integer getId() { return id; }
    public ServicioTecnico getServicio() { return servicio; }
    public Tecnico getTecnico() { return tecnico; }
    public Producto getProducto() { return producto; }
    public String getDescripcion() { return descripcion; }
    public String getMarca() { return marca; }
    public String getModelo() { return modelo; }
    public String getSerie() { return serie; }
    public String getEstadoFisico() { return estadoFisico; }
    public String getAccesorios() { return accesorios; }
    public String getFalla() { return falla; }
    public boolean isAplicaGarantia() { return aplicaGarantia; }
    public String getGarantiaDetalle() { return garantiaDetalle; }
    public EstadoActa getEstado() { return estado; }
    public String getNota() { return nota; }
    public LocalDateTime getFechaRetiro() { return fechaRetiro; }
    public LocalDateTime getConfirmadoRetiro() { return confirmadoRetiro; }
    public LocalDateTime getFechaTaller() { return fechaTaller; }
    public LocalDateTime getFechaGarantia() { return fechaGarantia; }
    public LocalDateTime getFechaListo() { return fechaListo; }
    public LocalDateTime getFechaDevolucion() { return fechaDevolucion; }
    public String getObservacionDevolucion() { return observacionDevolucion; }
    public LocalDateTime getConfirmadoDevolucion() { return confirmadoDevolucion; }
}
