package pe.tisolutions.servicio;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pe.tisolutions.dominio.*;
import pe.tisolutions.dto.ActaDtos.*;
import pe.tisolutions.dto.ServicioDtos.ServicioDetalle;
import pe.tisolutions.excepcion.*;
import pe.tisolutions.repositorio.*;
import pe.tisolutions.seguridad.UsuarioActual;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;

/**
 * Acta de retiro de equipo (AR-001).
 *  - El TÉCNICO la registra en su orden cuando se lleva un equipo del cliente al taller.
 *  - VENTAS / ADMINISTRADOR siguen el equipo: en taller -> en garantía (si aplica) -> listo -> devuelto.
 *  - El CLIENTE confirma la entrega y la devolución, y puede imprimir el acta o guardarla en PDF.
 */
@Service
public class ActaEquipoService {

    private static final int MAX_ACTAS_POR_ORDEN = 10;
    private static final DateTimeFormatter FECHA = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    private final ActaEquipoRepository actas;
    private final ServicioTecnicoRepository servicios;
    private final TecnicoRepository tecnicos;
    private final ProductoRepository productos;
    private final UsuarioActual usuarioActual;
    private final EquipoSerieRepository series;
    private final NotificacionService avisos;
    private final int mesesGarantia;

    public ActaEquipoService(ActaEquipoRepository actas, ServicioTecnicoRepository servicios, TecnicoRepository tecnicos,
                             ProductoRepository productos, UsuarioActual usuarioActual,
                             EquipoSerieRepository series, NotificacionService avisos,
                             @Value("${app.garantia.meses:12}") int mesesGarantia) {
        this.actas = actas;
        this.servicios = servicios;
        this.tecnicos = tecnicos;
        this.productos = productos;
        this.usuarioActual = usuarioActual;
        this.series = series;
        this.avisos = avisos;
        this.mesesGarantia = mesesGarantia;
    }

    // =====================================================================
    //  TÉCNICO
    // =====================================================================

    /** El técnico registra el equipo que se lleva. Solo en SU orden y mientras la está atendiendo. */
    @Transactional
    public ServicioDetalle registrar(Integer servicioId, ActaRequest r) {
        Tecnico yo = yo();
        ServicioTecnico s = ordenMia(servicioId, yo);
        OrdenesTecnicoService.enCurso(s, "registrar un equipo retirado en");
        if (actas.countByServicioId(s.getId()) >= MAX_ACTAS_POR_ORDEN) {
            throw new ReglaNegocioException("Máximo " + MAX_ACTAS_POR_ORDEN + " equipos retirados por orden.");
        }

        List<ErrorCampo> e = new ArrayList<>();
        Producto producto = r.productoId() == null ? null : productos.findById(r.productoId()).orElse(null);
        if (r.productoId() != null && producto == null) e.add(new ErrorCampo("descripcion", "El producto no existe."));
        String descripcion = producto != null ? producto.getNombre() : texto(r.descripcion());
        requerido(descripcion, 3, 150, "descripcion", "Indica qué equipo es (por ejemplo, Cámara bullet 4MP).", e);
        requerido(texto(r.serie()), 3, 60, "serie", "Anota el número de serie (está en la etiqueta del equipo).", e);
        requerido(texto(r.estadoFisico()), 5, 300, "estadoFisico", "Describe cómo lo recibes: golpes, rayones, si enciende...", e);
        requerido(texto(r.falla()), 5, 300, "falla", "Describe la falla que presenta.", e);
        opcional(r.marca(), 60, "marca", e);
        opcional(r.modelo(), 60, "modelo", e);
        opcional(r.accesorios(), 200, "accesorios", e);
        if (!e.isEmpty()) throw new ValidacionException(e);

        Garantia g = evaluarGarantia(s.getCotizacion().getCliente(), producto, texto(r.serie()));
        String marca = nulo(r.marca()) != null ? nulo(r.marca()) : producto == null ? null : producto.getMarca();
        String modelo = nulo(r.modelo()) != null ? nulo(r.modelo()) : producto == null ? null : producto.getModelo();
        ActaEquipo acta = new ActaEquipo(s, yo, producto, descripcion, marca, modelo, texto(r.serie()).toUpperCase(),
                texto(r.estadoFisico()), nulo(r.accesorios()), texto(r.falla()), g.aplica(), g.detalle());
        actas.saveAndFlush(acta);
        s.getActas().add(acta);
        avisos.avisar(NotificacionService.EQUIPO, yo.getNombre() + " retiró un equipo (" + acta.getCodigo() + ")",
                descripcion + ", serie " + acta.getSerie() + " · " + s.getCotizacion().getCliente().getNombreRazonSocial()
                        + (g.aplica() ? " · con garantía" : " · sin garantía"),
                NotificacionService.aServicio(s.getId()));
        return ServicioTecnicoService.detalle(s);
    }

    /** El técnico puede quitar un acta mal registrada mientras la orden siga abierta. */
    @Transactional
    public ServicioDetalle eliminar(Integer servicioId, Integer actaId) {
        ServicioTecnico s = ordenMia(servicioId, yo());
        ActaEquipo a = s.getActas().stream().filter(x -> x.getId().equals(actaId)).findFirst()
                .orElseThrow(() -> new RecursoNoEncontradoException("El acta no existe."));
        if (s.getEstado() != EstadoServicio.EN_PROCESO || a.getEstado() != EstadoActa.RETIRADO) {
            throw new ReglaNegocioException("La orden ya terminó o el equipo ya fue devuelto; el acta ya no se puede quitar.");
        }
        s.getActas().remove(a);
        actas.delete(a);
        actas.flush();
        return ServicioTecnicoService.detalle(s);
    }

    @Transactional(readOnly = true)
    public ActaDto delTecnico(Integer actaId) {
        ActaEquipo a = buscar(actaId);
        ordenMia(a.getServicio().getId(), yo());
        return dto(a, false);
    }

    // =====================================================================
    //  VENTAS / ADMINISTRADOR
    // =====================================================================

    @Transactional(readOnly = true)
    public ActaDto paraIntranet(Integer actaId) {
        return dto(buscar(actaId), true);
    }

    @Transactional
    public ActaDto devolver(Integer actaId, DevolucionRequest r) {
        ActaEquipo a = buscar(actaId);
        if (a.getEstado() == EstadoActa.DEVUELTO) {
            throw new ReglaNegocioException("Este equipo ya fue devuelto.");
        }
        String obs = texto(r.observacion());
        if (obs.length() < 5 || obs.length() > 300) {
            throw new ValidacionException(List.of(new ErrorCampo("observacion",
                    "Indica qué se hizo (cambio por garantía, reparación...) y quién lo entregó (entre 5 y 300 caracteres).")));
        }
        a.devolver(obs);
        actas.saveAndFlush(a);
        return dto(a, true);
    }

    // =====================================================================
    //  CLIENTE
    // =====================================================================

    @Transactional(readOnly = true)
    public ActaDto delCliente(Integer clienteId, Integer actaId) {
        return dto(deCliente(clienteId, actaId), false);
    }

    // =====================================================================
    //  GARANTÍA
    // =====================================================================

    private record Garantia(boolean aplica, String detalle) {
    }

    /**
     * 1) Por NÚMERO DE SERIE: se busca en las órdenes de compra recibidas. Así se sabe a qué proveedor
     *    se le compró, en qué orden y para qué cliente. Aplica si es de este cliente y no pasaron más de
     *    app.garantia.meses desde la instalación (o desde la recepción, si aún no se instaló).
     * 2) Si la serie no está registrada (ventas anteriores al registro de series), se busca por producto:
     *    vendido E INSTALADO a este cliente (instalación terminada) dentro del plazo.
     */
    private Garantia evaluarGarantia(Cliente cliente, Producto producto, String serie) {
        List<EquipoSerie> encontrados = serie.isEmpty() ? List.of() : series.buscar(serie);
        if (producto != null) {
            List<EquipoSerie> mismoProducto = encontrados.stream()
                    .filter(x -> x.getProducto().getId().equals(producto.getId())).toList();
            if (!mismoProducto.isEmpty()) encontrados = mismoProducto;
        }
        if (!encontrados.isEmpty()) {
            EquipoSerie es = encontrados.stream()
                    .filter(x -> x.getDetalle().getOrden().getCotizacion().getCliente().getId().equals(cliente.getId()))
                    .findFirst().orElse(null);
            if (es == null) {
                return new Garantia(false, "La serie " + serie.toUpperCase() + " figura en una compra para otro cliente; "
                        + "se atiende como mantenimiento.");
            }
            OrdenCompra oc = es.getDetalle().getOrden();
            Cotizacion cot = oc.getCotizacion();
            LocalDateTime instalado = servicios.findByCotizacionIdAndTipoAndEstadoIn(cot.getId(), TipoServicio.INSTALACION,
                            List.of(EstadoServicio.FINALIZADO)).stream()
                    .map(ServicioTecnico::getFechaFinReal).filter(Objects::nonNull)
                    .max(Comparator.naturalOrder()).orElse(null);
            LocalDateTime desde = instalado != null ? instalado : oc.getFechaRecepcion();
            LocalDateTime vence = desde.plusMonths(mesesGarantia);
            String origen = "Serie comprada a " + oc.getProveedor().getNombre() + " (" + oc.getCodigo() + ", "
                    + cot.getCodigoCompleto() + (instalado != null ? ", instalado el " : ", recibido el ")
                    + desde.format(FECHA) + ")";
            if (vence.isBefore(LocalDateTime.now())) {
                return new Garantia(false, recortar(origen + "; la garantía venció el " + vence.format(FECHA) + "."));
            }
            return new Garantia(true, recortar(origen + "; garantía hasta el " + vence.format(FECHA) + "."));
        }
        if (producto == null) {
            return new Garantia(false, "Equipo fuera del catálogo: no fue vendido por TI Solutions; se atiende como mantenimiento.");
        }
        List<ServicioTecnico> instalaciones = servicios.instalacionesConProducto(cliente.getId(), producto.getId());
        ServicioTecnico inst = instalaciones.stream().filter(x -> x.getFechaFinReal() != null)
                .max(Comparator.comparing(ServicioTecnico::getFechaFinReal)).orElse(null);
        if (inst == null) {
            return new Garantia(false, "No figura como vendido e instalado por TI Solutions a este cliente; se atiende como mantenimiento.");
        }
        LocalDateTime vence = inst.getFechaFinReal().plusMonths(mesesGarantia);
        String origen = "Vendido e instalado por TI Solutions (" + inst.getCotizacion().getCodigoCompleto()
                + ", instalado el " + inst.getFechaFinReal().format(FECHA) + ")";
        if (vence.isBefore(LocalDateTime.now())) {
            return new Garantia(false, origen + "; la garantía venció el " + vence.format(FECHA) + ".");
        }
        return new Garantia(true, origen + "; garantía hasta el " + vence.format(FECHA) + ".");
    }

    // =====================================================================
    //  APOYO
    // =====================================================================

    public static ActaDto dto(ActaEquipo a, boolean conSiguientes) {
        ServicioTecnico s = a.getServicio();
        Cliente c = s.getCotizacion().getCliente();
        List<OpcionEstado> siguientes = !conSiguientes ? List.of() : a.getEstado().siguientes().stream()
                .filter(e -> e != EstadoActa.EN_GARANTIA || a.isAplicaGarantia())
                .sorted().map(e -> new OpcionEstado(e.name(), e.getEtiqueta())).toList();
        return new ActaDto(a.getId(), a.getCodigo(), s.getId(), s.getEtiqueta(), s.getCotizacion().getCodigoCompleto(),
                c.getNombreRazonSocial(), c.getDocumento(), c.getTelefono(), s.getDireccion(), a.getTecnico().getNombre(),
                a.getProducto() == null ? null : a.getProducto().getId(), a.getDescripcion(), a.getMarca(), a.getModelo(),
                a.getSerie(), a.getEstadoFisico(), a.getAccesorios(), a.getFalla(), a.isAplicaGarantia(),
                a.getGarantiaDetalle(), a.getEstado().name(), a.getEstado().getEtiqueta(), a.getNota(),
                a.getFechaRetiro(), a.getConfirmadoRetiro(), a.getFechaTaller(), a.getFechaGarantia(), a.getFechaListo(),
                a.getFechaDevolucion(), a.getObservacionDevolucion(), a.getConfirmadoDevolucion(), siguientes);
    }

    private ActaEquipo buscar(Integer id) {
        return actas.findById(id).orElseThrow(() -> new RecursoNoEncontradoException("El acta no existe."));
    }

    private ActaEquipo deCliente(Integer clienteId, Integer actaId) {
        return actas.findById(actaId)
                .filter(a -> a.getServicio().getCotizacion().getCliente().getId().equals(clienteId))
                .orElseThrow(() -> new RecursoNoEncontradoException("El acta no existe."));
    }

    private Tecnico yo() {
        return tecnicos.findByUsuarioId(usuarioActual.idPersonal()).orElseThrow(() -> new ReglaNegocioException(
                "Tu cuenta todavía no está registrada como técnico. Pide al administrador que la enlace en Técnicos."));
    }

    private ServicioTecnico ordenMia(Integer id, Tecnico yo) {
        return servicios.findById(id)
                .filter(s -> s.getTecnico() != null && s.getTecnico().getId().equals(yo.getId())
                        && s.getEstado() != EstadoServicio.ANULADO)
                .orElseThrow(() -> new RecursoNoEncontradoException("La orden no existe o no está asignada a ti."));
    }

    private static void requerido(String v, int min, int max, String campo, String mensaje, List<ErrorCampo> e) {
        if (v.length() < min || v.length() > max) e.add(new ErrorCampo(campo, mensaje));
    }

    private static void opcional(String v, int max, String campo, List<ErrorCampo> e) {
        if (v != null && v.trim().length() > max) e.add(new ErrorCampo(campo, "Máximo " + max + " caracteres."));
    }

    private static String texto(String s) {
        return s == null ? "" : s.trim();
    }

    private static String nulo(String s) {
        String t = texto(s);
        return t.isEmpty() ? null : t;
    }

    private static String cliente(ActaEquipo a) {
        return a.getServicio().getCotizacion().getCliente().getNombreRazonSocial();
    }

    /** garantia_detalle admite 200 caracteres. */
    private static String recortar(String s) {
        return s.length() <= 200 ? s : s.substring(0, 197) + "...";
    }
}
