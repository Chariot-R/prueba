package pe.tisolutions.dominio;

import jakarta.persistence.*;

/** Técnico de campo. Se enlaza a su cuenta de usuario para que vea sus órdenes en el celular. */
@Entity
@Table(name = "tecnico")
public class Tecnico {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    @Column(nullable = false, length = 100)
    private String nombre;

    @Column(length = 60)
    private String especialidad;

    @Column(length = 60)
    private String zona;

    @Column(length = 15)
    private String telefono;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "usuario_id")
    private Usuario usuario;

    @Column(nullable = false)
    private boolean activo = true;

    protected Tecnico() {
    }

    public Tecnico(String nombre, String especialidad, String zona, String telefono, Usuario usuario) {
        actualizar(nombre, especialidad, zona, telefono, usuario);
    }

    public void actualizar(String nombre, String especialidad, String zona, String telefono, Usuario usuario) {
        this.nombre = nombre;
        this.especialidad = especialidad;
        this.zona = zona;
        this.telefono = telefono;
        this.usuario = usuario;
    }

    public Integer getId() { return id; }
    public String getNombre() { return nombre; }
    public String getEspecialidad() { return especialidad; }
    public String getZona() { return zona; }
    public String getTelefono() { return telefono; }
    public Usuario getUsuario() { return usuario; }
    public boolean isActivo() { return activo; }
    public void setActivo(boolean activo) { this.activo = activo; }
}
