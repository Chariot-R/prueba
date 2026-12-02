package pe.tisolutions.dominio;

import jakarta.persistence.*;

import java.time.LocalDateTime;

/** Fotografía de evidencia. El archivo se guarda en disco con un nombre aleatorio; aquí solo los datos. */
@Entity
@Table(name = "informe_foto")
public class InformeFoto {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "informe_id", nullable = false)
    private InformeTecnico informe;

    @Column(nullable = false, length = 80)
    private String archivo;

    @Column(name = "nombre_original", nullable = false, length = 150)
    private String nombreOriginal;

    @Column(name = "tipo_mime", nullable = false, length = 30)
    private String tipoMime;

    @Column(name = "tamano_bytes", nullable = false)
    private Integer tamanoBytes;

    @Column(nullable = false)
    private LocalDateTime fecha = LocalDateTime.now();

    protected InformeFoto() {
    }

    public InformeFoto(String archivo, String nombreOriginal, String tipoMime, int tamanoBytes) {
        this.archivo = archivo;
        this.nombreOriginal = nombreOriginal;
        this.tipoMime = tipoMime;
        this.tamanoBytes = tamanoBytes;
    }

    void asignarInforme(InformeTecnico informe) {
        this.informe = informe;
    }

    public Integer getId() { return id; }
    public InformeTecnico getInforme() { return informe; }
    public String getArchivo() { return archivo; }
    public String getNombreOriginal() { return nombreOriginal; }
    public String getTipoMime() { return tipoMime; }
    public Integer getTamanoBytes() { return tamanoBytes; }
    public LocalDateTime getFecha() { return fecha; }
}
