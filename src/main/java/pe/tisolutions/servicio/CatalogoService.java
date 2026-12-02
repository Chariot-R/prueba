package pe.tisolutions.servicio;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pe.tisolutions.dominio.CategoriaProducto;
import pe.tisolutions.dominio.DisponibilidadProducto;
import pe.tisolutions.dominio.PrecioHistorial;
import pe.tisolutions.dominio.Producto;
import pe.tisolutions.dominio.Proveedor;
import pe.tisolutions.dto.CatalogoDtos.*;
import pe.tisolutions.excepcion.ErrorCampo;
import pe.tisolutions.excepcion.RecursoNoEncontradoException;
import pe.tisolutions.excepcion.ReglaNegocioException;
import pe.tisolutions.excepcion.ValidacionException;
import pe.tisolutions.repositorio.*;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Catálogo de productos y proveedores (HU-03, HU-04).
 * Cada cambio de precio o de disponibilidad queda en el historial. La disponibilidad es
 * referencial (la empresa no tiene almacén): solo dice si el proveedor tiene el producto. Un producto que ya se usó en cotizaciones o
 * informes no se borra: se desactiva, para no romper documentos anteriores.
 */
@Service
public class CatalogoService {

    private static final BigDecimal PRECIO_MAXIMO = new BigDecimal("999999.99");

    private final ProductoRepository productos;
    private final ProveedorRepository proveedores;
    private final PrecioHistorialRepository historial;
    private final DetalleCotizacionRepository detalles;
    private final InformeMaterialRepository materiales;

    public CatalogoService(ProductoRepository productos, ProveedorRepository proveedores, PrecioHistorialRepository historial,
                           DetalleCotizacionRepository detalles, InformeMaterialRepository materiales) {
        this.productos = productos;
        this.proveedores = proveedores;
        this.historial = historial;
        this.detalles = detalles;
        this.materiales = materiales;
    }

    // ------------------------------------------------------------------ productos

    @Transactional(readOnly = true)
    public List<ProductoFila> listar(String texto, String categoria, Integer proveedorId, boolean incluirInactivos) {
        String t = texto == null || texto.isBlank() ? null : texto.trim();
        String c = categoria == null || categoria.isBlank() ? null : categoria;
        List<Producto> lista = productos.catalogo(t, c, proveedorId, incluirInactivos ? 1 : 0);
        Map<Integer, Proveedor> provs = proveedores.findAll().stream()
                .collect(Collectors.toMap(Proveedor::getId, Function.identity()));
        return lista.stream().map(p -> fila(p, provs.get(p.getProveedor().getId()))).toList();
    }

    @Transactional
    public ProductoFila crear(ProductoRequest req) {
        Datos d = validar(req, 0);
        Producto p = productos.save(new Producto(d.proveedor, d.categoria, d.nombre, d.marca, d.modelo, d.unidad,
                req.precio(), d.disponibilidad, d.conSerie));
        historial.save(new PrecioHistorial(p));
        return fila(p, d.proveedor);
    }

    @Transactional
    public ProductoFila editar(Integer id, ProductoRequest req) {
        Producto p = buscar(id);
        Datos d = validar(req, id);
        if (p.actualizar(d.proveedor, d.categoria, d.nombre, d.marca, d.modelo, d.unidad, req.precio(), d.disponibilidad, d.conSerie)) {
            historial.save(new PrecioHistorial(p));   // HU-04: "guardará los nuevos precios y disponibilidad"
        }
        return fila(p, d.proveedor);
    }

    @Transactional
    public void cambiarActivo(Integer id, boolean activo) {
        buscar(id).setActivo(activo);
    }

    @Transactional
    public void eliminar(Integer id) {
        Producto p = buscar(id);
        if (detalles.existsByProductoId(id) || materiales.existsByProductoId(id)) {
            throw new ReglaNegocioException("\"" + p.getNombre() + "\" ya se usó en cotizaciones o informes técnicos, "
                    + "por eso no se puede eliminar. Desactívalo para que no aparezca en las nuevas cotizaciones.");
        }
        historial.borrarDeProducto(id);
        productos.delete(p);
    }

    @Transactional(readOnly = true)
    public List<HistorialFila> historial(Integer id) {
        buscar(id);
        return historial.findTop30ByProductoIdOrderByFechaDescIdDesc(id).stream()
                .map(h -> new HistorialFila(h.getFecha(), h.getPrecio(),
                        h.getDisponibilidad() == null ? null : h.getDisponibilidad().getEtiqueta())).toList();
    }

    private record Datos(Proveedor proveedor, CategoriaProducto categoria, String nombre, String marca, String modelo,
                         String unidad, DisponibilidadProducto disponibilidad, boolean conSerie) {
    }

    private Datos validar(ProductoRequest r, Integer id) {
        List<ErrorCampo> e = new ArrayList<>();
        String nombre = texto(r.nombre());
        String unidad = texto(r.unidad()).toUpperCase(Locale.ROOT);
        CategoriaProducto categoria = null;
        DisponibilidadProducto disponibilidad = null;
        Proveedor proveedor = null;

        if (nombre.isEmpty() || nombre.length() > 150) e.add(new ErrorCampo("nombre", "Ingresa el nombre (máximo 150 caracteres)."));
        if (texto(r.marca()).length() > 60) e.add(new ErrorCampo("marca", "Máximo 60 caracteres."));
        if (texto(r.modelo()).length() > 60) e.add(new ErrorCampo("modelo", "Máximo 60 caracteres."));
        if (unidad.isEmpty() || unidad.length() > 10) e.add(new ErrorCampo("unidad", "Indica la unidad (UND, M, ROL...)."));
        try {
            categoria = CategoriaProducto.valueOf(r.categoria());
        } catch (RuntimeException ex) {
            e.add(new ErrorCampo("categoria", "Elige una categoría."));
        }
        if (r.proveedorId() == null) {
            e.add(new ErrorCampo("proveedorId", "Elige un proveedor."));
        } else {
            proveedor = proveedores.findById(r.proveedorId()).orElse(null);
            if (proveedor == null || !proveedor.isActivo()) e.add(new ErrorCampo("proveedorId", "El proveedor no existe o está inactivo."));
        }
        if (r.precio() == null || r.precio().signum() < 0 || r.precio().compareTo(PRECIO_MAXIMO) > 0 || r.precio().scale() > 2) {
            e.add(new ErrorCampo("precio", "Ingresa un precio válido (máximo 2 decimales)."));
        }
        try {
            disponibilidad = DisponibilidadProducto.valueOf(r.disponibilidad());
        } catch (RuntimeException ex) {
            e.add(new ErrorCampo("disponibilidad", "Indica si el proveedor lo tiene."));
        }
        boolean conSerie = Boolean.TRUE.equals(r.conSerie());
        if (conSerie && !"UND".equals(unidad)) {
            e.add(new ErrorCampo("conSerie", "Solo los productos por unidad (UND) llevan número de serie."));
        }
        if (e.isEmpty() && productos.existsByNombreIgnoreCaseAndProveedorIdAndIdNot(nombre, proveedor.getId(), id)) {
            e.add(new ErrorCampo("nombre", "Ese proveedor ya tiene un producto con ese nombre."));
        }
        if (!e.isEmpty()) throw new ValidacionException(e);
        return new Datos(proveedor, categoria, nombre, nulo(r.marca()), nulo(r.modelo()), unidad, disponibilidad, conSerie);
    }

    private Producto buscar(Integer id) {
        return productos.findById(id).orElseThrow(() -> new RecursoNoEncontradoException("El producto no existe."));
    }

    private static ProductoFila fila(Producto p, Proveedor pr) {
        return new ProductoFila(p.getId(), p.getNombre(), p.getMarca(), p.getModelo(), p.getCategoria().name(),
                p.getCategoria().getEtiqueta(), pr.getId(), pr.getNombre(), pr.getContacto(), pr.getTelefono(), p.getUnidad(),
                p.getPrecio(), p.getDisponibilidad().name(), p.getDisponibilidad().getEtiqueta(), p.isConSerie(),
                Boolean.TRUE.equals(p.getActivo()), p.getFechaActualizacion());
    }

    // ------------------------------------------------------------------ proveedores

    @Transactional(readOnly = true)
    public List<ProveedorFila> proveedores() {
        Map<Integer, Long> cuenta = productos.findAll().stream()
                .collect(Collectors.groupingBy(p -> p.getProveedor().getId(), Collectors.counting()));
        return proveedores.findAllByOrderByNombreAsc().stream()
                .map(p -> new ProveedorFila(p.getId(), p.getNombre(), p.getRuc(), p.getContacto(), p.getTelefono(),
                        p.isActivo(), cuenta.getOrDefault(p.getId(), 0L)))
                .toList();
    }

    @Transactional
    public void crearProveedor(ProveedorRequest r) {
        validarProveedor(r, 0);
        proveedores.save(new Proveedor(texto(r.nombre()), nulo(r.ruc()), nulo(r.contacto()), nulo(r.telefono())));
    }

    @Transactional
    public void editarProveedor(Integer id, ProveedorRequest r) {
        Proveedor p = proveedores.findById(id).orElseThrow(() -> new RecursoNoEncontradoException("El proveedor no existe."));
        validarProveedor(r, id);
        p.actualizar(texto(r.nombre()), nulo(r.ruc()), nulo(r.contacto()), nulo(r.telefono()));
    }

    @Transactional
    public void activarProveedor(Integer id, boolean activo) {
        proveedores.findById(id).orElseThrow(() -> new RecursoNoEncontradoException("El proveedor no existe."))
                .setActivo(activo);
    }

    private void validarProveedor(ProveedorRequest r, Integer id) {
        List<ErrorCampo> e = new ArrayList<>();
        String nombre = texto(r.nombre());
        String ruc = texto(r.ruc());
        if (nombre.isEmpty() || nombre.length() > 100) e.add(new ErrorCampo("nombre", "Ingresa el nombre (máximo 100 caracteres)."));
        else if (proveedores.existsByNombreIgnoreCaseAndIdNot(nombre, id)) e.add(new ErrorCampo("nombre", "Ya existe un proveedor con ese nombre."));
        if (!ruc.isEmpty() && !ruc.matches("\\d{11}")) e.add(new ErrorCampo("ruc", "El RUC debe tener 11 dígitos."));
        if (texto(r.contacto()).length() > 150) e.add(new ErrorCampo("contacto", "Máximo 150 caracteres."));
        if (!texto(r.telefono()).isEmpty() && !texto(r.telefono()).matches("[0-9 +]{6,15}")) {
            e.add(new ErrorCampo("telefono", "Ingresa un teléfono válido."));
        }
        if (!e.isEmpty()) throw new ValidacionException(e);
    }

    // ------------------------------------------------------------------

    private static String texto(String s) {
        return s == null ? "" : s.trim().replaceAll("\\s+", " ");
    }

    private static String nulo(String s) {
        String t = texto(s);
        return t.isEmpty() ? null : t;
    }
}
