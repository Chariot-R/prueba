package pe.tisolutions.web.api;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import pe.tisolutions.dominio.CategoriaProducto;
import pe.tisolutions.dominio.DisponibilidadProducto;
import pe.tisolutions.dto.CatalogoDtos.*;
import pe.tisolutions.dto.ConfigCotizacionDto.Opcion;
import pe.tisolutions.servicio.CatalogoService;

import java.util.Arrays;
import java.util.List;

/** Gestión del catálogo: productos y proveedores (Ventas y Administrador). */
@RestController
@RequestMapping("/api/intranet")
public class CatalogoGestionController {

    private final CatalogoService catalogo;

    public CatalogoGestionController(CatalogoService catalogo) {
        this.catalogo = catalogo;
    }

    @GetMapping("/productos/categorias")
    public List<Opcion> categorias() {
        return Arrays.stream(CategoriaProducto.values()).map(c -> new Opcion(c.name(), c.getEtiqueta())).toList();
    }

    /** Disponible / Consultar al proveedor / No disponible (inventario referencial, no es stock). */
    @GetMapping("/productos/disponibilidades")
    public List<Opcion> disponibilidades() {
        return Arrays.stream(DisponibilidadProducto.values()).map(d -> new Opcion(d.name(), d.getEtiqueta())).toList();
    }

    @GetMapping("/productos")
    public List<ProductoFila> listar(@RequestParam(required = false) String texto,
                                     @RequestParam(required = false) String categoria,
                                     @RequestParam(required = false) Integer proveedorId,
                                     @RequestParam(defaultValue = "false") boolean incluirInactivos) {
        return catalogo.listar(texto, categoria, proveedorId, incluirInactivos);
    }

    @PostMapping("/productos")
    @ResponseStatus(HttpStatus.CREATED)
    public ProductoFila crear(@RequestBody ProductoRequest req) {
        return catalogo.crear(req);
    }

    @PutMapping("/productos/{id}")
    public ProductoFila editar(@PathVariable Integer id, @RequestBody ProductoRequest req) {
        return catalogo.editar(id, req);
    }

    @PutMapping("/productos/{id}/activo")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void activo(@PathVariable Integer id, @RequestBody ActivoRequest req) {
        catalogo.cambiarActivo(id, req.activo());
    }

    @DeleteMapping("/productos/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void eliminar(@PathVariable Integer id) {
        catalogo.eliminar(id);
    }

    @GetMapping("/productos/{id}/historial")
    public List<HistorialFila> historial(@PathVariable Integer id) {
        return catalogo.historial(id);
    }

    @GetMapping("/proveedores")
    public List<ProveedorFila> proveedores() {
        return catalogo.proveedores();
    }

    @PostMapping("/proveedores")
    @ResponseStatus(HttpStatus.CREATED)
    public void crearProveedor(@RequestBody ProveedorRequest req) {
        catalogo.crearProveedor(req);
    }

    @PutMapping("/proveedores/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void editarProveedor(@PathVariable Integer id, @RequestBody ProveedorRequest req) {
        catalogo.editarProveedor(id, req);
    }

    @PutMapping("/proveedores/{id}/activo")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void activoProveedor(@PathVariable Integer id, @RequestBody ActivoRequest req) {
        catalogo.activarProveedor(id, req.activo());
    }
}
