package pe.tisolutions.dominio;

import jakarta.persistence.*;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/** Lo que el técnico registra en el lugar: actividades, datos del lugar, observaciones, materiales y fotos. */
@Entity
@Table(name = "informe_tecnico")
public class InformeTecnico {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "servicio_id", nullable = false, updatable = false)
    private ServicioTecnico servicio;

    @Column(length = 1000)
    private String actividades;

    @Column(name = "datos_lugar", length = 1000)
    private String datosLugar;

    @Column(length = 1000)
    private String observaciones;

    @Column(name = "fecha_registro", nullable = false)
    private LocalDateTime fechaRegistro = LocalDateTime.now();

    @OneToMany(mappedBy = "informe", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("id")
    private List<InformeMaterial> materiales = new ArrayList<>();

    @OneToMany(mappedBy = "informe", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("id")
    private List<InformeFoto> fotos = new ArrayList<>();

    protected InformeTecnico() {
    }

    public InformeTecnico(ServicioTecnico servicio) {
        this.servicio = servicio;
    }

    public void actualizar(String actividades, String datosLugar, String observaciones, List<InformeMaterial> nuevos) {
        this.actividades = actividades;
        this.datosLugar = datosLugar;
        this.observaciones = observaciones;
        this.fechaRegistro = LocalDateTime.now();
        this.materiales.clear();
        for (InformeMaterial m : nuevos) {
            m.asignarInforme(this);
            this.materiales.add(m);
        }
    }

    public void agregarFoto(InformeFoto foto) {
        foto.asignarInforme(this);
        this.fotos.add(foto);
    }

    public Integer getId() { return id; }
    public ServicioTecnico getServicio() { return servicio; }
    public String getActividades() { return actividades; }
    public String getDatosLugar() { return datosLugar; }
    public String getObservaciones() { return observaciones; }
    public LocalDateTime getFechaRegistro() { return fechaRegistro; }
    public List<InformeMaterial> getMateriales() { return materiales; }
    public List<InformeFoto> getFotos() { return fotos; }
}
