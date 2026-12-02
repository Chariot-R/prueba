package pe.tisolutions.servicio;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pe.tisolutions.dominio.*;
import pe.tisolutions.dto.CompraDtos.*;
import pe.tisolutions.excepcion.ErrorCampo;
import pe.tisolutions.excepcion.RecursoNoEncontradoException;
import pe.tisolutions.excepcion.ReglaNegocioException;
import pe.tisolutions.excepcion.ValidacionException;
import pe.tisolutions.repositorio.EquipoSerieRepository;
import pe.tisolutions.repositorio.OrdenCompraRepository;

import java.util.*;

/**
 * Órdenes de compra al proveedor (OC-001).
 *
 * TI Solutions es una empresa pequeña SIN almacén: el catálogo es referencial y la compra se hace
 * recién cuando el cliente ACEPTA la cotización. En ese momento se genera una orden por cada proveedor
 * con los productos y materiales de la cotización (la mano de obra no se compra).
 *   PENDIENTE -> RECIBIDA (se anota la serie de cada equipo, para la garantía). Los equipos se
 *   recogen o llegan en 1-2 días, así que no hay un paso aparte de "pedido".
 * Si la cotización se anula, sus órdenes no recibidas se anulan.
 */
@Service
public class OrdenCompraService {

    private final OrdenCompraRepository ordenes;
    private final EquipoSerieRepository series;

    public OrdenCompraService(OrdenCompraRepository ordenes, EquipoSerieRepository series) {
        this.ordenes = ordenes;
        this.series = series;
    }

    // =====================================================================
    //  AUTOMÁTICO (lo llama CotizacionService)
    // =====================================================================

    /** Al aceptar la cotización: una orden por proveedor. Devuelve los códigos generados (OC-001, OC-002...). */
    @Transactional
    public List<String> generar(Cotizacion c) {
        boolean yaTiene = ordenes.findByCotizacionIdOrderByIdAsc(c.getId()).stream()
                .anyMatch(o -> o.getEstado() != EstadoOrdenCompra.ANULADA);
        if (yaTiene) return List.of();

        // Agrupar las líneas con producto del catálogo por proveedor (en el orden de la cotización)
        Map<Integer, OrdenCompra> porProveedor = new LinkedHashMap<>();
        for (DetalleCotizacion d : c.getDetalles()) {
            Producto p = d.getProducto();
            if (p == null || d.getTipoItem() == TipoItem.MANO_OBRA) continue;   // mano de obra o material fuera de catálogo
            OrdenCompra oc = porProveedor.computeIfAbsent(p.getProveedor().getId(),
                    k -> new OrdenCompra(c, p.getProveedor()));
            oc.agregar(new OrdenCompraDetalle(p, d.getDescripcion(), d.getUnidad(), d.getCantidad(),
                    d.getCostoUnitario() != null ? d.getCostoUnitario() : p.getPrecio()));
        }
        List<String> codigos = new ArrayList<>();
        for (OrdenCompra oc : porProveedor.values()) {
            codigos.add(ordenes.saveAndFlush(oc).getCodigo());
        }
        return codigos;
    }

    /** Al anular la cotización. Si ya se recibieron equipos no se puede anular (ya se compraron). */
    @Transactional
    public void anularDeCotizacion(Cotizacion c) {
        List<OrdenCompra> lista = ordenes.findByCotizacionIdOrderByIdAsc(c.getId());
        Optional<OrdenCompra> recibida = lista.stream().filter(o -> o.getEstado() == EstadoOrdenCompra.RECIBIDA).findFirst();
        if (recibida.isPresent()) {
            throw new ReglaNegocioException("No se puede anular: ya se recibieron los equipos de la orden de compra "
                    + recibida.get().getCodigo() + ".");
        }
        lista.stream().filter(o -> o.getEstado().abierta())
                .forEach(o -> o.anular("Anulada junto con la cotización " + c.getCodigoCompleto()));
    }

    /** Hay compras sin recibir: la instalación se puede programar, pero se avisa que faltan equipos. */
    @Transactional(readOnly = true)
    public boolean faltanEquipos(Integer cotizacionId) {
        return ordenes.findByCotizacionIdOrderByIdAsc(cotizacionId).stream().anyMatch(o -> o.getEstado().abierta());
    }

    // =====================================================================
    //  VENTAS / ADMINISTRADOR
    // =====================================================================

    @Transactional(readOnly = true)
    public List<OrdenFila> listar(String estado, Integer cotizacionId) {
        List<OrdenCompra> lista;
        if (cotizacionId != null) {
            lista = ordenes.findByCotizacionIdOrderByIdAsc(cotizacionId);
        } else {
            EstadoOrdenCompra e = null;
            if (estado != null && !estado.isBlank()) {
                try {
                    e = EstadoOrdenCompra.valueOf(estado);
                } catch (IllegalArgumentException ex) {
                    throw new ValidacionException(List.of(new ErrorCampo("estado", "Estado no válido.")));
                }
            }
            lista = ordenes.listar(e);
        }
        return lista.stream().map(OrdenCompraService::fila).toList();
    }

    @Transactional(readOnly = true)
    public OrdenDto ver(Integer id) {
        return dto(buscar(id));
    }

    /** Se recibieron los equipos: se anota la serie de cada unidad de los equipos que la llevan. */
    @Transactional
    public OrdenDto recibir(Integer id, RecepcionRequest r) {
        OrdenCompra o = buscar(id);
        if (!o.getEstado().abierta()) {
            throw new ReglaNegocioException("La orden " + o.getCodigo() + " ya está " + o.getEstado().getEtiqueta().toLowerCase() + ".");
        }
        List<ErrorCampo> errores = new ArrayList<>();
        String comprobante = texto(r.comprobante());
        if (comprobante.length() > 30) errores.add(new ErrorCampo("comprobante", "Máximo 30 caracteres."));
        Map<Integer, List<String>> recibidas = r.series() == null ? Map.of() : r.series();

        Map<OrdenCompraDetalle, List<String>> aGuardar = new LinkedHashMap<>();
        Set<String> enEstaOrden = new HashSet<>();
        for (OrdenCompraDetalle d : o.getDetalles()) {
            if (!d.isConSerie()) continue;
            String campo = "serie-" + d.getId();
            List<String> lista = recibidas.getOrDefault(d.getId(), List.of()).stream().map(OrdenCompraService::texto).toList();
            if (lista.size() != d.seriesEsperadas() || lista.stream().anyMatch(String::isEmpty)) {
                errores.add(new ErrorCampo(campo, d.seriesEsperadas() == 1 ? "Anota la serie del equipo."
                        : "Anota la serie de cada una de las " + d.seriesEsperadas() + " unidades."));
                continue;
            }
            String problema = null;
            for (String s : lista) {
                if (s.length() > 60) problema = "La serie " + s + " es muy larga (máximo 60 caracteres).";
                else if (!enEstaOrden.add(d.getProducto().getId() + "|" + s.toUpperCase(Locale.ROOT))) problema = "La serie " + s + " está repetida.";
                else if (series.existsByProductoIdAndSerieIgnoreCase(d.getProducto().getId(), s)) problema = "La serie " + s + " ya fue registrada en otra compra.";
                if (problema != null) break;
            }
            if (problema != null) errores.add(new ErrorCampo(campo, problema));
            else aGuardar.put(d, lista);
        }
        if (!errores.isEmpty()) throw new ValidacionException(errores);

        aGuardar.forEach((d, lista) -> lista.forEach(d::agregarSerie));
        o.marcarRecibida(comprobante.isEmpty() ? null : comprobante, nota(r.nota()));
        ordenes.saveAndFlush(o);
        return dto(o);
    }

    // =====================================================================
    //  APOYO
    // =====================================================================

    private OrdenCompra buscar(Integer id) {
        return ordenes.findById(id).orElseThrow(() -> new RecursoNoEncontradoException("La orden de compra no existe."));
    }

    private static OrdenFila fila(OrdenCompra o) {
        Cotizacion c = o.getCotizacion();
        int equipos = o.getDetalles().stream().mapToInt(OrdenCompraDetalle::seriesEsperadas).sum();
        return new OrdenFila(o.getId(), o.getCodigo(), c.getId(), c.getCodigoCompleto(), c.getCliente().getNombreRazonSocial(),
                o.getProveedor().getNombre(), o.getEstado().name(), o.getEstado().getEtiqueta(), o.getTotal(),
                o.getFechaCreacion(), o.getFechaRecepcion(), equipos);
    }

    private static OrdenDto dto(OrdenCompra o) {
        Cotizacion c = o.getCotizacion();
        Proveedor p = o.getProveedor();
        List<LineaOrden> lineas = o.getDetalles().stream()
                .map(d -> new LineaOrden(d.getId(), d.getDescripcion(), d.getUnidad(), d.getCantidad(), d.getCostoUnitario(),
                        d.getImporte(), d.isConSerie(), d.seriesEsperadas(),
                        d.getSeries().stream().map(EquipoSerie::getSerie).toList()))
                .toList();
        return new OrdenDto(o.getId(), o.getCodigo(), c.getId(), c.getCodigoCompleto(), c.getCliente().getNombreRazonSocial(),
                p.getNombre(), p.getRuc(), p.getContacto(), p.getTelefono(), o.getEstado().name(), o.getEstado().getEtiqueta(),
                o.getTotal(), o.getComprobante(), o.getNota(), o.getFechaCreacion(), o.getFechaPedido(), o.getFechaRecepcion(),
                lineas);
    }

    private static String texto(String s) {
        return s == null ? "" : s.trim();
    }

    private static String nota(String s) {
        String t = texto(s);
        if (t.length() > 300) throw new ValidacionException(List.of(new ErrorCampo("nota", "Máximo 300 caracteres.")));
        return t.isEmpty() ? null : t;
    }
}
