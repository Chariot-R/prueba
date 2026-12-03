package pe.tisolutions.dominio;

import jakarta.persistence.*;

/** Proveedor externo (SEGO, DIGICORP...). TI Solutions no tiene almacén propio: compra según requerimiento. */
@Entity
@Table(name = "proveedor")
public class Proveedor {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    @Column(nullable = false, length = 100)
    private String nombre;

    @Column(length = 150)
    private String contacto;

    @Column(length = 11)
    private String ruc;

    @Column(length = 15)
    private String telefono;

    @Column(nullable = false)
    private boolean activo = true;

    protected Proveedor() {
    }

    public Proveedor(String nombre, String ruc, String contacto, String telefono) {
        actualizar(nombre, ruc, contacto, telefono);
    }

    public void actualizar(String nombre, String ruc, String contacto, String telefono) {
        this.nombre = nombre;
        this.ruc = ruc;
        this.contacto = contacto;
        this.telefono = telefono;
    }

    public Integer getId() { return id; }
    public String getNombre() { return nombre; }
    public String getContacto() { return contacto; }
    public String getRuc() { return ruc; }
    public String getTelefono() { return telefono; }
    public boolean isActivo() { return activo; }
    public void setActivo(boolean activo) { this.activo = activo; }
}
