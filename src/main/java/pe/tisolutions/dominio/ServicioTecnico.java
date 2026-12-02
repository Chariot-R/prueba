package pe.tisolutions.dominio;

import jakarta.persistence.*;

import java.time.LocalDateTime;

/**
 * Orden de servicio técnico ligada a una cotización:
 *  - VISITA: antes de cotizar, para medir el lugar.
 *  - INSTALACION: cuando la cotización fue aceptada.
 * Mientras exista un servicio no anulado, la cotización no se puede borrar ni anular.
 */
@Entity
@Table(name = "servicio_tecnico")
public class ServicioTecnico {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "cotizacion_id", nullable = false, updatable = false)
    private Cotizacion cotizacion;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 12, updatable = false)
    private TipoServicio tipo;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "tecnico_id")
    private Tecnico tecnico;

    @Column(length = 300)
    private String descripcion;

    @Column(length = 200)
    private String direccion;

    @Column(name = "fecha_programada")
    private LocalDateTime fechaProgramada;

    @Column(name = "fecha_estimada_fin")
    private LocalDateTime fechaEstimadaFin;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 15)
    private EstadoServicio estado = EstadoServicio.PENDIENTE;

    @Column(nullable = false)
    private boolean confirmado;

    @Column(name = "motivo_reprogramacion", length = 300)
    private String motivoReprogramacion;

    @Column(name = "motivo_anulacion", length = 300)
    private String motivoAnulacion;

    @Column(name = "fecha_creacion", nullable = false, updatable = false)
    private LocalDateTime fechaCreacion = LocalDateTime.now();

    @Column(name = "fecha_inicio_real")
    private LocalDateTime fechaInicioReal;

    @Column(name = "fecha_fin_real")
    private LocalDateTime fechaFinReal;

    // ---- Columnas del proceso anterior (aprobación de visita, disponibilidad y confirmación del cliente).
    //      Desde el 01/12/2026 ya no se llenan: la fecha se acuerda por teléfono. Se conservan para no perder datos antiguos. ----
    /** Cuándo el cliente dio su visto bueno a la visita técnica (solo datos antiguos). */
    @Column(name = "aprobado_cliente")
    private LocalDateTime aprobadoCliente;

    // Disponibilidad que indicaba el cliente (solo datos antiguos)
    @Column(name = "disp_dias", length = 40)
    private String dispDias;

    @Column(name = "disp_franja", length = 12)
    private String dispFranja;

    @Column(name = "contacto_lugar", length = 100)
    private String contactoLugar;

    @Column(name = "telefono_lugar", length = 15)
    private String telefonoLugar;

    @Column(name = "nota_cliente", length = 300)
    private String notaCliente;

    @Column(name = "disp_fecha")
    private LocalDateTime dispFecha;

    /** El cliente confirmó la fecha programada (solo datos antiguos). */
    @Column(name = "confirmado_cliente")
    private LocalDateTime confirmadoCliente;

    /** Detecta cuando dos personas modifican el mismo servicio a la vez. */
    @Version
    @Column(name = "fila_version", nullable = false)
    private Integer filaVersion;

    @OneToOne(mappedBy = "servicio", fetch = FetchType.LAZY)
    private InformeTecnico informe;

    /** Actas de equipos que el técnico se llevó en esta orden (AR-001...). */
    @OneToMany(mappedBy = "servicio")
    @OrderBy("id")
    private java.util.List<ActaEquipo> actas = new java.util.ArrayList<>();

    protected ServicioTecnico() {
    }

    public ServicioTecnico(Cotizacion cotizacion, TipoServicio tipo, String descripcion) {
        this.cotizacion = cotizacion;
        this.tipo = tipo;
        this.descripcion = descripcion;
    }

    /** Asigna técnico y horario (fecha ya acordada con el cliente por teléfono). Si ya estaba programado es una reprogramación. */
    public void programar(Tecnico tecnico, LocalDateTime inicio, LocalDateTime fin, String direccion, String motivo) {
        this.tecnico = tecnico;
        this.fechaProgramada = inicio;
        this.fechaEstimadaFin = fin;
        this.direccion = direccion;
        if (motivo != null) this.motivoReprogramacion = motivo;
        this.estado = EstadoServicio.PROGRAMADO;
    }

    public void iniciar() {
        this.estado = EstadoServicio.EN_PROCESO;
        this.fechaInicioReal = LocalDateTime.now();
    }

    public void finalizar() {
        this.estado = EstadoServicio.FINALIZADO;
        this.fechaFinReal = LocalDateTime.now();
    }

    /** Dirección sugerida al crear la orden (la de la visita técnica); Ventas la confirma al programar. */
    public void sugerirDireccion(String direccion) {
        if (this.direccion == null) this.direccion = direccion;
    }

    public void anular(String motivo) {
        this.estado = EstadoServicio.ANULADO;
        this.motivoAnulacion = motivo;
    }

    /** Enlaza el informe recién creado (para que esté disponible en la misma transacción). */
    public void vincularInforme(InformeTecnico informe) {
        this.informe = informe;
    }

    public Integer getId() { return id; }
    public Cotizacion getCotizacion() { return cotizacion; }
    public TipoServicio getTipo() { return tipo; }

    /**
     * Nombre de la orden para mostrar: "Visita técnica", o el servicio que pidió el cliente
     * ("Instalación", "Mantenimiento", "Soporte técnico"). Así una orden de mantenimiento no dice "Instalación".
     */
    public String getEtiqueta() {
        if (tipo == TipoServicio.VISITA || cotizacion.getSolicitud() == null) {
            return tipo.getEtiqueta();
        }
        return cotizacion.getSolicitud().getCategoria().getEtiqueta();
    }
    public Tecnico getTecnico() { return tecnico; }
    public String getDescripcion() { return descripcion; }
    public String getDireccion() { return direccion; }
    public LocalDateTime getFechaProgramada() { return fechaProgramada; }
    public LocalDateTime getFechaEstimadaFin() { return fechaEstimadaFin; }
    public EstadoServicio getEstado() { return estado; }
    public boolean isConfirmado() { return confirmado; }
    public String getMotivoReprogramacion() { return motivoReprogramacion; }
    public String getMotivoAnulacion() { return motivoAnulacion; }
    public LocalDateTime getFechaCreacion() { return fechaCreacion; }
    public LocalDateTime getFechaInicioReal() { return fechaInicioReal; }
    public LocalDateTime getFechaFinReal() { return fechaFinReal; }
    public LocalDateTime getAprobadoCliente() { return aprobadoCliente; }
    public String getDispDias() { return dispDias; }
    public String getDispFranja() { return dispFranja; }
    public String getContactoLugar() { return contactoLugar; }
    public String getTelefonoLugar() { return telefonoLugar; }
    public String getNotaCliente() { return notaCliente; }
    public LocalDateTime getDispFecha() { return dispFecha; }
    public LocalDateTime getConfirmadoCliente() { return confirmadoCliente; }
    public Integer getFilaVersion() { return filaVersion; }
    public InformeTecnico getInforme() { return informe; }
    public java.util.List<ActaEquipo> getActas() { return actas; }
}
