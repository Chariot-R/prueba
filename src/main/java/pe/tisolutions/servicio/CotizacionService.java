package pe.tisolutions.servicio;

import jakarta.persistence.EntityManager;
import jakarta.persistence.LockModeType;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pe.tisolutions.dominio.*;
import pe.tisolutions.dto.*;
import pe.tisolutions.excepcion.*;
import pe.tisolutions.repositorio.*;
import pe.tisolutions.seguridad.UsuarioActual;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Capa de negocio del módulo de cotizaciones.
 *
 * Cada método público que escribe es UNA transacción (@Transactional): el maestro y todas sus
 * líneas se guardan juntos o no se guarda nada. Cualquier excepción (de validación, de regla de
 * negocio o de la base de datos) provoca ROLLBACK automático.
 */
@Service
public class CotizacionService {

    private final CotizacionRepository cotizaciones;
    private final ClienteRepository clientes;
    private final SolicitudRepository solicitudes;
    private final ProductoRepository productos;
    private final UsuarioRepository usuarios;
    private final ServicioTecnicoRepository servicios;
    private final EntityManager em;
    private final BigDecimal tasaIgv;
    private final UsuarioActual usuarioActual;
    private final ComentarioCotizacionRepository comentarios;
    private final OrdenCompraService compras;
    private final NotificacionService avisos;
    private final EstadoSolicitudService estadoSolicitud;

    public CotizacionService(CotizacionRepository cotizaciones, ClienteRepository clientes,
                             SolicitudRepository solicitudes, ProductoRepository productos,
                             UsuarioRepository usuarios, ServicioTecnicoRepository servicios,
                             EntityManager em,
                             @Value("${app.igv.tasa}") BigDecimal tasaIgv,
                             UsuarioActual usuarioActual, ComentarioCotizacionRepository comentarios,
                             OrdenCompraService compras,
                             NotificacionService avisos, EstadoSolicitudService estadoSolicitud) {
        this.cotizaciones = cotizaciones;
        this.clientes = clientes;
        this.solicitudes = solicitudes;
        this.productos = productos;
        this.usuarios = usuarios;
        this.servicios = servicios;
        this.em = em;
        this.tasaIgv = tasaIgv;
        this.usuarioActual = usuarioActual;
        this.comentarios = comentarios;
        this.compras = compras;
        this.avisos = avisos;
        this.estadoSolicitud = estadoSolicitud;
    }

    // =====================================================================
    //  CONSULTAR
    // =====================================================================

    @Transactional(readOnly = true)
    public Page<CotizacionResumen> listar(EstadoCotizacion estado, String texto, LocalDate desde,
                                          LocalDate hasta, boolean incluirCerradas, Pageable pageable) {
        String filtro = texto == null || texto.isBlank() ? null : texto.trim();
        return cotizaciones.buscar(estado, filtro,
                        desde == null ? null : desde.atStartOfDay(),
                        hasta == null ? null : hasta.plusDays(1).atStartOfDay(),
                        incluirCerradas, pageable)
                .map(c -> new CotizacionResumen(c.getId(), c.getCodigoCompleto(),
                        c.getCliente().getNombreRazonSocial(), c.getFecha(), c.getEstado().name(),
                        c.getEstado().getEtiqueta(), c.getMontoTotal()));
    }

    @Transactional(readOnly = true)
    public CotizacionResponse obtener(Integer id) {
        return aRespuesta(cargarConDetalles(id));
    }

    // =====================================================================
    //  REGISTRAR
    // =====================================================================

    @Transactional
    public CotizacionResponse crear(CotizacionRequest req) {
        List<ErrorCampo> errores = new ArrayList<>();
        Cliente cliente = validarCliente(req.clienteId(), errores);
        Solicitud solicitud = validarSolicitud(req.solicitudId(), req.clienteId(), null, errores);
        Map<Integer, Producto> catalogo = cargarProductos(req.lineas());
        validarLineas(req.lineas(), catalogo, Map.of(), errores);
        if (!errores.isEmpty()) {
            throw new ValidacionException(errores);          // nada se escribió todavía
        }

        Cotizacion c = new Cotizacion();
        c.setCodigo(String.format("C-%05d", cotizaciones.siguienteNumero()));
        c.setNumeroVersion(1);
        c.setUsuario(usuarios.getReferenceById(usuarioActual.idPersonal()));
        c.setEstado(EstadoCotizacion.BORRADOR);
        c.setTasaIgv(tasaIgv);
        aplicarCabecera(c, req, cliente, solicitud);
        sincronizarLineas(c, req.lineas(), catalogo);
        recalcularTotales(c);

        cotizaciones.saveAndFlush(c);   // flush: si la BD rechaza algo, falla aquí y se hace rollback
        estadoSolicitud.actualizar(solicitud);   // NUEVA -> EN_ATENCION
        return aRespuesta(c);
    }

    // =====================================================================
    //  EDITAR (cabecera + agregar / modificar / quitar líneas)
    // =====================================================================

    @Transactional
    public CotizacionResponse actualizar(Integer id, CotizacionRequest req) {
        Cotizacion c = cargarConDetalles(id);
        if (!c.getEstado().esEditable()) {
            throw new ReglaNegocioException("La cotización " + c.getCodigoCompleto() + " está "
                    + c.getEstado().getEtiqueta().toLowerCase() + " y sus precios ya no se pueden cambiar. "
                    + "Si necesita modificarla, cree una nueva versión.");
        }
        verificarVersion(c, req.filaVersion());

        Map<Integer, DetalleCotizacion> actuales = c.getDetalles().stream()
                .collect(Collectors.toMap(DetalleCotizacion::getId, Function.identity()));

        List<ErrorCampo> errores = new ArrayList<>();
        Cliente cliente = validarCliente(req.clienteId(), errores);
        Solicitud solicitud = validarSolicitud(req.solicitudId(), req.clienteId(), c.getCodigo(), errores);
        Map<Integer, Producto> catalogo = cargarProductos(req.lineas());
        validarLineas(req.lineas(), catalogo, actuales, errores);
        if (!errores.isEmpty()) {
            throw new ValidacionException(errores);
        }

        // Bloquea la fila e incrementa fila_version YA (aunque solo cambien líneas), así una
        // edición simultánea de otro usuario se detecta y las dos no se mezclan.
        em.lock(c, LockModeType.PESSIMISTIC_FORCE_INCREMENT);

        Solicitud anterior = c.getSolicitud();
        aplicarCabecera(c, req, cliente, solicitud);
        sincronizarLineas(c, req.lineas(), catalogo);
        recalcularTotales(c);

        cotizaciones.saveAndFlush(c);
        // Si se cambió de solicitud, la anterior vuelve a quedar libre (NUEVA)
        if (anterior != null && anterior != solicitud) estadoSolicitud.actualizar(anterior);
        estadoSolicitud.actualizar(solicitud);
        return aRespuesta(c);
    }

    // =====================================================================
    //  CAMBIOS DE ESTADO (emitir, negociar, aceptar, rechazar, anular...)
    // =====================================================================

    @Transactional
    public CotizacionResponse cambiarEstado(Integer id, CambioEstadoRequest req) {
        Cotizacion c = cargarConDetalles(id);
        verificarVersion(c, req.filaVersion());
        transicionar(c, req.estado(), req.motivo());
        return aRespuesta(c);
    }

    /** Aplica un cambio de estado con sus efectos (orden de visita, de instalación...). Lo usan Ventas y el cliente. */
    private void transicionar(Cotizacion c, EstadoCotizacion destino, String motivoRecibido) {
        EstadoCotizacion actual = c.getEstado();
        if (!actual.puedeCambiarA(destino)) {
            throw new ReglaNegocioException("No se puede pasar una cotización de \"" + actual.getEtiqueta()
                    + "\" a \"" + destino.getEtiqueta() + "\".");
        }
        String motivo = motivoRecibido == null ? null : motivoRecibido.trim();
        if (destino.requiereMotivo() && (motivo == null || motivo.isEmpty())) {
            throw new ValidacionException(List.of(new ErrorCampo("motivo", "Indique el motivo")));
        }

        LocalDateTime ahora = LocalDateTime.now();
        switch (destino) {
            case EMITIDA -> emitir(c, ahora);
            case RECHAZADA, SIN_RESPUESTA -> c.setMotivoNoCierre(motivo);
            case ANULADA -> {
                // Una visita ya terminada no impide anular (caso garantía: se visitó, pero no se cobra nada)
                if (servicios.existsByCotizacionIdAndEstadoNot(c.getId(), EstadoServicio.ANULADO)
                        && !soloVisitasTerminadas(c)) {
                    throw new ReglaNegocioException("No se puede anular: la cotización tiene servicios técnicos "
                            + "programados. Anule primero los servicios.");
                }
                if (equiposSinDevolver(c) > 0) {
                    throw new ReglaNegocioException("No se puede cerrar: hay equipos del cliente retirados que "
                            + "todavía no se le devuelven. Registre primero la devolución.");
                }
                compras.anularDeCotizacion(c);   // sus órdenes de compra no recibidas se anulan
                c.setMotivoAnulacion(motivo);
                c.setFechaAnulacion(ahora);
            }
            case REQUIERE_VISITA -> {
                if (!c.getCliente().isActivo()) {
                    throw new ReglaNegocioException("El cliente está archivado; reactívelo antes de pedir una visita.");
                }
                // Orden de visita: el motivo dice qué debe revisar o medir el técnico
                servicios.save(new ServicioTecnico(c, TipoServicio.VISITA, motivo));
            }
            case ACEPTADA -> {
                // TO-BE: "Registra la venta y genera orden de servicio"
                if (!servicios.existsByCotizacionIdAndTipoAndEstadoIn(c.getId(), TipoServicio.INSTALACION,
                        List.of(EstadoServicio.PENDIENTE, EstadoServicio.PROGRAMADO))) {
                    String trabajo = c.getSolicitud() == null ? "Instalación" : c.getSolicitud().getCategoria().getEtiqueta();
                    ServicioTecnico inst = new ServicioTecnico(c, TipoServicio.INSTALACION,
                            trabajo + " según cotización " + c.getCodigoCompleto());
                    inst.sugerirDireccion(direccionDeLaVisita(c));
                    servicios.save(inst);
                }
                // No hay almacén: recién ahora se compra al proveedor (una orden de compra por proveedor)
                compras.generar(c);
            }
            default -> { /* EN_NEGOCIACION: sin datos adicionales */ }
        }
        c.setEstado(destino);
        cotizaciones.saveAndFlush(c);
        // La solicitud avanza con la cotización: cotizada, atendida (aceptada) o cerrada (rechazada / anulada)
        estadoSolicitud.actualizar(c.getSolicitud());
    }

    /** Todos sus servicios (no anulados) son visitas técnicas ya terminadas: no hay trabajo pendiente ni instalación. */
    private boolean soloVisitasTerminadas(Cotizacion c) {
        List<EstadoServicio> vivos = List.of(EstadoServicio.PENDIENTE, EstadoServicio.PROGRAMADO, EstadoServicio.FINALIZADO);
        return !servicios.existsByCotizacionIdAndTipoAndEstadoIn(c.getId(), TipoServicio.INSTALACION, vivos)
                && !servicios.existsByCotizacionIdAndTipoAndEstadoIn(c.getId(), TipoServicio.VISITA, vivos.subList(0, 2));
    }

    /** Equipos retirados en los servicios de esta cotización que aún no vuelven al cliente. */
    private long equiposSinDevolver(Cotizacion c) {
        return em.createQuery("select count(a) from ActaEquipo a where a.servicio.cotizacion.id = :id "
                        + "and a.estado <> pe.tisolutions.dominio.EstadoActa.DEVUELTO", Long.class)
                .setParameter("id", c.getId()).getSingleResult();
    }

    private void emitir(Cotizacion c, LocalDateTime ahora) {
        if (c.getDetalles().isEmpty()) {
            throw new ReglaNegocioException("No se puede emitir una cotización sin líneas.");
        }
        if (c.getMontoTotal().signum() <= 0) {
            throw new ReglaNegocioException("No se puede emitir una cotización con total S/ 0.00.");
        }
        if (!c.getCliente().isActivo()) {
            throw new ReglaNegocioException("El cliente está archivado; reactívelo antes de emitir.");
        }
        c.setFechaEmision(ahora);

        // Si es una nueva versión, la versión anterior queda reemplazada
        Cotizacion origen = c.getCotizacionOrigen();
        if (origen != null) {
            if (!origen.getEstado().permiteNuevaVersion()) {
                throw new ReglaNegocioException("La versión anterior (" + origen.getCodigoCompleto() + ") ya está "
                        + origen.getEstado().getEtiqueta().toLowerCase() + "; esta versión ya no puede emitirse.");
            }
            origen.setEstado(EstadoCotizacion.REEMPLAZADA);
        }
    }

    /** Dirección de la última visita terminada (en esta cotización o en sus versiones anteriores), para no volver a pedirla. */
    private String direccionDeLaVisita(Cotizacion c) {
        for (Cotizacion x = c; x != null; x = x.getCotizacionOrigen()) {
            String dir = servicios.findByCotizacionIdAndTipoAndEstadoIn(x.getId(), TipoServicio.VISITA, List.of(EstadoServicio.FINALIZADO))
                    .stream().map(ServicioTecnico::getDireccion).filter(d -> d != null && !d.isBlank())
                    .reduce((p, q) -> q).orElse(null);
            if (dir != null) return dir;
        }
        return null;
    }

    // =====================================================================
    //  RESPUESTA DEL CLIENTE Y CONVERSACIÓN CON VENTAS
    // =====================================================================

    /** Estados en los que el cliente todavía puede decidir sobre la cotización. */
    public static boolean esperaRespuesta(EstadoCotizacion e) {
        return e == EstadoCotizacion.EMITIDA || e == EstadoCotizacion.EN_NEGOCIACION
                || e == EstadoCotizacion.SIN_RESPUESTA;
    }

    /** Estados en los que se puede seguir conversando (también a la espera de la visita y después de aceptar). */
    public static boolean admiteComentarios(EstadoCotizacion e) {
        return esperaRespuesta(e) || e == EstadoCotizacion.ACEPTADA || e == EstadoCotizacion.REQUIERE_VISITA;
    }

    /** Visitas de la cotización que siguen activas (pendientes o programadas). */
    public static final List<EstadoServicio> VISITA_ACTIVA = List.of(EstadoServicio.PENDIENTE, EstadoServicio.PROGRAMADO);

    /**
     * El cliente acepta, rechaza o comenta (pide cambios) una cotización suya.
     * Aceptar genera la orden de instalación igual que cuando lo registra Ventas.
     */
    @Transactional
    public void responderComoCliente(Integer cotizacionId, Integer clienteId, String nombreCliente,
                                     AccionCliente accion, String mensajeRecibido) {
        Cotizacion c = cotizaciones.buscarConDetalles(cotizacionId)
                .filter(k -> k.getCliente().getId().equals(clienteId))
                .orElseThrow(() -> new RecursoNoEncontradoException("La cotización no existe."));
        if (accion == null) {
            throw new ValidacionException(List.of(new ErrorCampo("accion", "Indica qué deseas hacer")));
        }
        String mensaje = mensajeRecibido == null ? "" : mensajeRecibido.trim();
        if (mensaje.length() > 500) {
            throw new ValidacionException(List.of(new ErrorCampo("mensaje", "Máximo 500 caracteres")));
        }
        EstadoCotizacion e = c.getEstado();

        switch (accion) {
            case ACEPTAR -> {
                exigirRespuestaPendiente(c);
                if (c.getFechaVencimiento() != null && c.getFechaVencimiento().isBefore(LocalDateTime.now())) {
                    throw new ReglaNegocioException("Esta cotización venció el "
                            + c.getFechaVencimiento().toLocalDate().format(java.time.format.DateTimeFormatter.ofPattern("dd/MM/yyyy"))
                            + ". Envíanos un comentario para que te enviemos una versión actualizada.");
                }
                // La fecha del trabajo se acuerda luego por teléfono: aceptar es un solo clic
                transicionar(c, EstadoCotizacion.ACEPTADA, null);
                comentarios.save(ComentarioCotizacion.delCliente(c, nombreCliente,
                        mensaje.isEmpty() ? "Acepto la cotización." : mensaje, EstadoCotizacion.ACEPTADA));
                String ocs = compras.listar(null, c.getId()).stream().filter(o -> !"ANULADA".equals(o.estado()))
                        .map(o -> o.codigo()).collect(Collectors.joining(", "));
                avisos.avisar(NotificacionService.ACEPTADA, cliente(c) + " aceptó la cotización " + c.getCodigoCompleto(),
                        (mensaje.isEmpty() ? "" : "“" + mensaje + "” ")
                                + (ocs.isEmpty() ? "Programar la instalación." : "Órdenes de compra generadas: " + ocs + "."),
                        NotificacionService.aCotizacion(c.getId()));
            }
            case RECHAZAR -> {
                exigirRespuestaPendiente(c);
                if (mensaje.length() < 5) {
                    throw new ValidacionException(List.of(new ErrorCampo("mensaje",
                            "Cuéntanos brevemente por qué la rechazas (al menos 5 caracteres).")));
                }
                String motivo = "Rechazada por el cliente: " + mensaje;
                transicionar(c, EstadoCotizacion.RECHAZADA, motivo.length() > 300 ? motivo.substring(0, 300) : motivo);
                comentarios.save(ComentarioCotizacion.delCliente(c, nombreCliente, mensaje, EstadoCotizacion.RECHAZADA));
                avisos.avisar(NotificacionService.RECHAZADA, cliente(c) + " rechazó la cotización " + c.getCodigoCompleto(),
                        "Motivo: " + mensaje, NotificacionService.aCotizacion(c.getId()));
            }
            case COMENTAR -> {
                if (!admiteComentarios(e)) {
                    throw new ReglaNegocioException("Esta cotización ya está " + e.getEtiqueta().toLowerCase()
                            + " y no admite comentarios.");
                }
                if (mensaje.length() < 5) {
                    throw new ValidacionException(List.of(new ErrorCampo("mensaje",
                            "Escribe tu comentario (al menos 5 caracteres).")));
                }
                EstadoCotizacion accionRegistrada = null;
                if (e == EstadoCotizacion.EMITIDA || e == EstadoCotizacion.SIN_RESPUESTA) {
                    transicionar(c, EstadoCotizacion.EN_NEGOCIACION, null);   // el cliente pide cambios
                    accionRegistrada = EstadoCotizacion.EN_NEGOCIACION;
                }
                comentarios.save(ComentarioCotizacion.delCliente(c, nombreCliente, mensaje, accionRegistrada));
                avisos.avisar(NotificacionService.COMENTARIO, cliente(c)
                                + (accionRegistrada != null ? " pide cambios en " : " comentó en ") + c.getCodigoCompleto(),
                        mensaje, NotificacionService.aCotizacion(c.getId()));
            }
        }
        comentarios.flush();
    }

    private static String cliente(Cotizacion c) {
        return c.getCliente().getNombreRazonSocial();
    }

    private static void exigirRespuestaPendiente(Cotizacion c) {
        if (c.getEstado() == EstadoCotizacion.REQUIERE_VISITA) {
            throw new ReglaNegocioException("Todavía falta la visita técnica: después recibirás la cotización "
                    + "para aceptarla o rechazarla.");
        }
        if (!esperaRespuesta(c.getEstado())) {
            throw new ReglaNegocioException("Esta cotización ya está " + c.getEstado().getEtiqueta().toLowerCase()
                    + "; ya no se puede aceptar ni rechazar.");
        }
    }

    @Transactional(readOnly = true)
    public List<PortalDtos.ComentarioDto> conversacion(Integer cotizacionId) {
        Cotizacion c = cotizaciones.findById(cotizacionId)
                .orElseThrow(() -> new RecursoNoEncontradoException("La cotización no existe."));
        return conversacionDe(c.getCodigo());
    }

    @Transactional(readOnly = true)
    public List<PortalDtos.ComentarioDto> conversacionDe(String codigo) {
        return comentarios.deCodigo(codigo).stream().map(m -> new PortalDtos.ComentarioDto(
                m.getFecha(), m.getAutorTipo(), m.getAutorNombre(), m.getMensaje(),
                m.getAccion() == null ? null : m.getAccion().name(),
                m.getCotizacion().getCodigoCompleto())).toList();
    }

    /** Ventas o el administrador responden al cliente en la conversación de la cotización. */
    @Transactional
    public List<PortalDtos.ComentarioDto> comentarDesdeIntranet(Integer cotizacionId, String mensajeRecibido) {
        Cotizacion c = cotizaciones.findById(cotizacionId)
                .orElseThrow(() -> new RecursoNoEncontradoException("La cotización no existe."));
        if (!admiteComentarios(c.getEstado())) {
            throw new ReglaNegocioException("Solo se puede escribir al cliente en cotizaciones que él ya ve "
                    + "(a la espera de visita, emitidas, en negociación, sin respuesta o aceptadas).");
        }
        String mensaje = mensajeRecibido == null ? "" : mensajeRecibido.trim();
        if (mensaje.isEmpty() || mensaje.length() > 500) {
            throw new ValidacionException(List.of(new ErrorCampo("mensaje", "Escriba un mensaje (máximo 500 caracteres)")));
        }
        Integer idUsuario = usuarioActual.idPersonal();
        comentarios.saveAndFlush(ComentarioCotizacion.delPersonal(c, usuarios.getReferenceById(idUsuario),
                usuarioActual.cuenta().getNombre(), mensaje));
        return conversacionDe(c.getCodigo());
    }

    // =====================================================================
    //  CADENA DE DOCUMENTOS (S-001 > C-00001 > OS-004 · OC-001 · AR-001)
    // =====================================================================

    /** Todo lo relacionado con la cotización, incluidas sus otras versiones (mismo código C). */
    @Transactional(readOnly = true)
    public CadenaDto cadena(Integer id) {
        Cotizacion c = cotizaciones.findById(id)
                .orElseThrow(() -> new RecursoNoEncontradoException("La cotización no existe."));
        List<Cotizacion> versiones = cotizaciones.findByCodigoOrderByNumeroVersionAsc(c.getCodigo());
        Solicitud s = c.getSolicitud();
        CadenaDto.Eslabon solicitud = s == null ? null : new CadenaDto.Eslabon(s.getId(), s.getCodigo(),
                s.getCategoria().getEtiqueta() + ": " + Objects.toString(s.getDescripcion(), ""), s.getEstado().name(),
                s.getEstado() == EstadoSolicitud.CERRADA);
        List<CadenaDto.Eslabon> cots = versiones.stream().map(v -> new CadenaDto.Eslabon(v.getId(), v.getCodigoCompleto(),
                v.getEstado().getEtiqueta(), v.getEstado().name(), CERRADAS.contains(v.getEstado()))).toList();
        List<ServicioTecnico> servs = servicios.deCotizaciones(versiones.stream().map(Cotizacion::getId).toList());
        List<CadenaDto.Eslabon> os = servs.stream().map(x -> new CadenaDto.Eslabon(x.getId(),
                NotificacionService.codigoOrden(x.getId()), x.getEtiqueta() + " · " + x.getEstado().getEtiqueta(),
                x.getEstado().name(), x.getEstado() == EstadoServicio.ANULADO)).toList();
        List<CadenaDto.Eslabon> oc = versiones.stream().flatMap(v -> compras.listar(null, v.getId()).stream())
                .map(o -> new CadenaDto.Eslabon(o.id(), o.codigo(), o.proveedor() + " · " + o.estadoEtiqueta(), o.estado(),
                        "ANULADA".equals(o.estado()))).toList();
        List<CadenaDto.Eslabon> ar = servs.stream().flatMap(x -> x.getActas().stream())
                .map(a -> new CadenaDto.Eslabon(a.getId(), a.getCodigo(), a.getDescripcion() + " · " + a.getEstado().getEtiqueta(),
                        a.getEstado().name(), false)).toList();
        return new CadenaDto(solicitud, cots, os, oc, ar);
    }

    // =====================================================================
    //  NUEVA VERSIÓN (la forma de "editar" una cotización ya emitida)
    // =====================================================================

    @Transactional
    public CotizacionResponse nuevaVersion(Integer id) {
        Cotizacion origen = cargarConDetalles(id);
        if (!origen.getEstado().permiteNuevaVersion()) {
            throw new ReglaNegocioException("Solo se crean versiones de cotizaciones emitidas, en negociación "
                    + "o sin respuesta.");
        }
        if (cotizaciones.existsByCotizacionOrigenIdAndEstado(origen.getId(), EstadoCotizacion.BORRADOR)) {
            throw new ReglaNegocioException("Ya existe una nueva versión en borrador de esta cotización.");
        }

        Cotizacion nueva = new Cotizacion();
        nueva.setCodigo(origen.getCodigo());
        nueva.setNumeroVersion(cotizaciones.ultimaVersion(origen.getCodigo()) + 1);
        nueva.setCotizacionOrigen(origen);
        nueva.setUsuario(usuarios.getReferenceById(usuarioActual.idPersonal()));
        nueva.setEstado(EstadoCotizacion.BORRADOR);
        nueva.setTasaIgv(tasaIgv);
        nueva.setCliente(origen.getCliente());
        nueva.setSolicitud(origen.getSolicitud());
        nueva.setMargenAplicado(origen.getMargenAplicado());
        nueva.setDiasValidez(origen.getDiasValidez());
        nueva.setObservaciones(origen.getObservaciones());
        // Se copian las líneas con sus precios congelados; el usuario decide qué cambiar
        origen.getDetalles().forEach(d -> nueva.agregarDetalle(d.copiar()));
        recalcularTotales(nueva);

        cotizaciones.saveAndFlush(nueva);
        return aRespuesta(nueva);
    }

    // =====================================================================
    //  ELIMINAR (solo borradores; lo demás se anula = eliminación lógica)
    // =====================================================================

    @Transactional
    public void eliminar(Integer id) {
        Cotizacion c = cotizaciones.findById(id)
                .orElseThrow(() -> new RecursoNoEncontradoException("La cotización no existe."));
        if (c.getEstado() != EstadoCotizacion.BORRADOR) {
            throw new ReglaNegocioException("Solo se pueden eliminar borradores. Una cotización emitida se anula "
                    + "(queda registrada con su motivo).");
        }
        if (servicios.existsByCotizacionId(id)) {
            throw new ReglaNegocioException("No se puede eliminar: la cotización tiene servicios técnicos asociados.");
        }
        Solicitud s = c.getSolicitud();
        cotizaciones.delete(c);   // las líneas se eliminan en cascada
        cotizaciones.flush();
        estadoSolicitud.actualizar(s);   // sin cotización vuelve a NUEVA y se puede cotizar de nuevo
    }

    // =====================================================================
    //  VALIDACIONES DE NEGOCIO
    // =====================================================================

    private Cliente validarCliente(Integer clienteId, List<ErrorCampo> errores) {
        if (clienteId == null) {
            errores.add(new ErrorCampo("clienteId", "Seleccione un cliente"));
            return null;
        }
        Optional<Cliente> cliente = clientes.findById(clienteId);
        if (cliente.isEmpty()) {
            errores.add(new ErrorCampo("clienteId", "El cliente no existe"));
            return null;
        }
        if (!cliente.get().isActivo()) {
            errores.add(new ErrorCampo("clienteId", "El cliente está archivado"));
        }
        return cliente.get();
    }

    /** Cotizaciones que ya terminaron sin venta (o fueron reemplazadas por otra versión). */
    public static final Set<EstadoCotizacion> CERRADAS =
            EnumSet.of(EstadoCotizacion.RECHAZADA, EstadoCotizacion.ANULADA, EstadoCotizacion.REEMPLAZADA);

    /**
     * Una solicitud tiene UNA sola cotización en curso. Si ya tiene otra (en borrador, a la espera de
     * la visita, emitida, en negociación o aceptada), no se crea una segunda: los cambios se hacen con
     * "Nueva versión" de esa misma cotización. Solo si la anterior fue rechazada o anulada se puede
     * cotizar de nuevo. Así el cliente nunca ve dos cotizaciones distintas para el mismo trabajo.
     *
     * @param codigoPropio código de la cotización que se está editando (null si es nueva)
     */
    public Optional<Cotizacion> cotizacionEnCurso(Integer solicitudId, String codigoPropio) {
        return cotizaciones.findBySolicitudIdOrderByFechaAscIdAsc(solicitudId).stream()
                .filter(k -> !CERRADAS.contains(k.getEstado()))
                .filter(k -> !k.getCodigo().equals(codigoPropio))
                .findFirst();
    }

    private Solicitud validarSolicitud(Integer solicitudId, Integer clienteId, String codigoPropio,
                                       List<ErrorCampo> errores) {
        if (solicitudId == null) {
            return null;                                   // la solicitud es opcional
        }
        Optional<Solicitud> s = solicitudes.findById(solicitudId);
        if (s.isEmpty()) {
            errores.add(new ErrorCampo("solicitudId", "La solicitud no existe"));
            return null;
        }
        if (!s.get().getCliente().getId().equals(clienteId)) {
            errores.add(new ErrorCampo("solicitudId", "La solicitud pertenece a otro cliente"));
        }
        boolean propia = codigoPropio != null && cotizaciones.findBySolicitudIdOrderByFechaAscIdAsc(solicitudId).stream()
                .anyMatch(k -> k.getCodigo().equals(codigoPropio));
        if (!propia && s.get().getEstado() == EstadoSolicitud.CERRADA) {
            errores.add(new ErrorCampo("solicitudId", "La solicitud " + s.get().getCodigo()
                    + " está cerrada (trabajo terminado, o cotización rechazada o anulada)"));
        } else if (!propia && s.get().getEstado() == EstadoSolicitud.ATENDIDA) {
            errores.add(new ErrorCampo("solicitudId", "La solicitud " + s.get().getCodigo()
                    + " ya fue atendida: el cliente aceptó su cotización"));
        }
        cotizacionEnCurso(solicitudId, codigoPropio).ifPresent(otra -> errores.add(new ErrorCampo("solicitudId",
                "La solicitud " + s.get().getCodigo() + " ya tiene la cotización " + otra.getCodigoCompleto() + " ("
                        + otra.getEstado().getEtiqueta().toLowerCase() + "). Para cambiarla use \"Nueva versión\" "
                        + "en esa cotización.")));
        return s.get();
    }

    private void validarLineas(List<LineaRequest> lineas, Map<Integer, Producto> catalogo,
                               Map<Integer, DetalleCotizacion> actuales, List<ErrorCampo> errores) {
        // Un borrador puede no tener líneas todavía (por ejemplo, mientras se espera la visita técnica);
        // lo que no se puede es emitirlo así (se valida al emitir).
        if (lineas == null || lineas.isEmpty()) {
            return;
        }
        Set<Integer> idsVistos = new HashSet<>();
        for (int i = 0; i < lineas.size(); i++) {
            LineaRequest l = lineas.get(i);
            String p = "lineas[" + i + "].";
            if (l == null) {
                errores.add(new ErrorCampo("lineas[" + i + "]", "Línea vacía"));
                continue;
            }
            if (l.id() != null && (!actuales.containsKey(l.id()) || !idsVistos.add(l.id()))) {
                errores.add(new ErrorCampo(p + "id", "La línea no pertenece a esta cotización"));
                continue;
            }
            if (l.tipoItem() == null) {
                errores.add(new ErrorCampo(p + "tipoItem", "Indique el tipo de línea"));
                continue;
            }
            if (l.cantidad() == null || l.cantidad().signum() <= 0) {
                errores.add(new ErrorCampo(p + "cantidad", "La cantidad debe ser mayor a 0"));
            }

            DetalleCotizacion existente = l.id() == null ? null : actuales.get(l.id());
            switch (l.tipoItem()) {
                case PRODUCTO -> {
                    if (l.productoId() == null) {
                        errores.add(new ErrorCampo(p + "productoId", "Seleccione un producto"));
                    } else {
                        validarProducto(l, catalogo, existente, p, errores);
                    }
                }
                case MATERIAL -> {
                    if (l.productoId() != null) {
                        validarProducto(l, catalogo, existente, p, errores);
                    } else {
                        requerirTexto(l.descripcion(), p + "descripcion", "Describa el material", errores);
                        requerirTexto(l.unidad(), p + "unidad", "Indique la unidad", errores);
                        if (l.costoUnitario() == null) {
                            errores.add(new ErrorCampo(p + "costoUnitario", "Ingrese el costo del material"));
                        }
                    }
                }
                case MANO_OBRA -> {
                    if (l.productoId() != null) {
                        errores.add(new ErrorCampo(p + "productoId", "La mano de obra no lleva producto"));
                    }
                    requerirTexto(l.descripcion(), p + "descripcion", "Describa el trabajo", errores);
                    if (l.precioUnitario() == null) {
                        errores.add(new ErrorCampo(p + "precioUnitario", "Ingrese el precio de la mano de obra"));
                    }
                }
            }
        }
    }

    private void validarProducto(LineaRequest l, Map<Integer, Producto> catalogo, DetalleCotizacion existente,
                                 String p, List<ErrorCampo> errores) {
        Producto prod = catalogo.get(l.productoId());
        if (prod == null) {
            errores.add(new ErrorCampo(p + "productoId", "El producto no existe"));
            return;
        }
        boolean mismoProducto = existente != null && existente.getProducto() != null
                && existente.getProducto().getId().equals(prod.getId());
        // Un producto desactivado puede quedarse en una línea antigua, pero no agregarse de nuevo
        if (!mismoProducto && !Boolean.TRUE.equals(prod.getActivo())) {
            errores.add(new ErrorCampo(p + "productoId", "El producto \"" + prod.getNombre() + "\" está desactivado"));
        }
        if (prod.esUnidadEntera() && l.cantidad() != null
                && l.cantidad().stripTrailingZeros().scale() > 0) {
            errores.add(new ErrorCampo(p + "cantidad", "Este producto se vende por unidades enteras"));
        }
    }

    private static void requerirTexto(String valor, String campo, String mensaje, List<ErrorCampo> errores) {
        if (valor == null || valor.isBlank()) {
            errores.add(new ErrorCampo(campo, mensaje));
        }
    }

    private void verificarVersion(Cotizacion c, Integer filaVersionCliente) {
        if (filaVersionCliente == null || !filaVersionCliente.equals(c.getFilaVersion())) {
            throw new ConflictoConcurrenciaException();
        }
    }

    // =====================================================================
    //  ARMADO DEL AGREGADO Y CÁLCULOS
    // =====================================================================

    private void aplicarCabecera(Cotizacion c, CotizacionRequest req, Cliente cliente, Solicitud solicitud) {
        c.setCliente(cliente);
        c.setSolicitud(solicitud);
        c.setMargenAplicado(escala2(req.margenAplicado()));
        c.setDiasValidez(req.diasValidez());
        c.setObservaciones(textoONulo(req.observaciones()));
    }

    /**
     * Compara las líneas recibidas con las guardadas:
     * con id -> se actualiza, sin id -> se inserta, ids que faltan -> se eliminan (orphanRemoval).
     */
    private void sincronizarLineas(Cotizacion c, List<LineaRequest> lineas, Map<Integer, Producto> catalogo) {
        Map<Integer, DetalleCotizacion> actuales = c.getDetalles().stream()
                .filter(d -> d.getId() != null)
                .collect(Collectors.toMap(DetalleCotizacion::getId, Function.identity()));
        Set<Integer> conservadas = lineas.stream().map(LineaRequest::id)
                .filter(Objects::nonNull).collect(Collectors.toSet());

        c.getDetalles().removeIf(d -> d.getId() != null && !conservadas.contains(d.getId()));

        int nro = 1;
        for (LineaRequest l : lineas) {
            DetalleCotizacion d = l.id() == null ? null : actuales.get(l.id());
            boolean nueva = d == null;
            if (nueva) {
                d = new DetalleCotizacion();
            }
            llenarLinea(d, l, catalogo, c.getMargenAplicado());
            d.setNroLinea(nro++);
            if (nueva) {
                c.agregarDetalle(d);
            }
        }
        c.getDetalles().sort(Comparator.comparing(DetalleCotizacion::getNroLinea));
    }

    private void llenarLinea(DetalleCotizacion d, LineaRequest l, Map<Integer, Producto> catalogo,
                             BigDecimal margenCabecera) {
        d.setTipoItem(l.tipoItem());
        d.setCantidad(escala2(l.cantidad()));

        if (l.tipoItem() == TipoItem.MANO_OBRA) {
            d.setProducto(null);
            d.setCostoUnitario(null);
            d.setMargenPct(null);
            d.setDescripcion(l.descripcion().trim());
            d.setUnidad(textoONulo(l.unidad()) == null ? "SERV" : l.unidad().trim().toUpperCase());
            d.setPrecioUnitario(escala2(l.precioUnitario()));
        } else {
            if (l.productoId() != null) {
                Producto prod = catalogo.get(l.productoId());
                boolean mismoProducto = d.getProducto() != null && d.getProducto().getId().equals(prod.getId());
                if (!mismoProducto) {
                    // FOTO del precio del proveedor en este momento. Si la línea ya tenía este
                    // producto, se conserva el costo original aunque el proveedor lo haya cambiado.
                    d.setProducto(prod);
                    d.setCostoUnitario(prod.getPrecio());
                    d.setDescripcion(prod.getNombre());
                    d.setUnidad(prod.getUnidad());
                }
            } else {
                d.setProducto(null);
                d.setCostoUnitario(escala2(l.costoUnitario()));
                d.setDescripcion(l.descripcion().trim());
                d.setUnidad(l.unidad().trim().toUpperCase());
            }
            d.setMargenPct(escala2(l.margenPct() != null ? l.margenPct() : margenCabecera));
            d.setPrecioUnitario(CalculadoraCotizacion.precioVenta(d.getCostoUnitario(), d.getMargenPct()));
        }
        d.setImporte(CalculadoraCotizacion.importe(d.getCantidad(), d.getPrecioUnitario()));
    }

    private void recalcularTotales(Cotizacion c) {
        CalculadoraCotizacion.Totales t = CalculadoraCotizacion.totales(
                c.getDetalles().stream().map(DetalleCotizacion::getImporte).toList(), c.getTasaIgv());
        c.setSubtotal(t.subtotal());
        c.setIgv(t.igv());
        c.setMontoTotal(t.total());
    }

    private Map<Integer, Producto> cargarProductos(List<LineaRequest> lineas) {
        if (lineas == null) {
            return Map.of();
        }
        Set<Integer> ids = lineas.stream().filter(Objects::nonNull).map(LineaRequest::productoId)
                .filter(Objects::nonNull).collect(Collectors.toSet());
        if (ids.isEmpty()) {
            return Map.of();
        }
        return productos.buscarPorIds(ids).stream()
                .collect(Collectors.toMap(Producto::getId, Function.identity()));
    }

    private Cotizacion cargarConDetalles(Integer id) {
        return cotizaciones.buscarConDetalles(id)
                .orElseThrow(() -> new RecursoNoEncontradoException("La cotización no existe."));
    }

    private static BigDecimal escala2(BigDecimal v) {
        return v == null ? null : v.setScale(2, RoundingMode.HALF_UP);
    }

    private static String textoONulo(String s) {
        return s == null || s.isBlank() ? null : s.trim();
    }

    // =====================================================================
    //  MAPEO A DTO
    // =====================================================================

    private CotizacionResponse aRespuesta(Cotizacion c) {
        EstadoCotizacion e = c.getEstado();
        List<CotizacionResponse.OpcionEstado> siguientes = e.siguientes().stream()
                .map(s -> new CotizacionResponse.OpcionEstado(s.name(), s.getEtiqueta(), s.requiereMotivo()))
                .toList();
        List<LineaResponse> lineas = c.getDetalles().stream().map(d -> new LineaResponse(
                d.getId(), d.getNroLinea(), d.getTipoItem().name(), d.getTipoItem().getEtiqueta(),
                d.getProducto() == null ? null : d.getProducto().getId(),
                d.getProducto() == null ? null : d.getProducto().getProveedor().getNombre(),
                d.getDescripcion(), d.getUnidad(), d.getCantidad(), d.getCostoUnitario(), d.getMargenPct(),
                d.getPrecioUnitario(), d.getImporte(),
                d.getProducto() == null ? null : d.getProducto().getPrecio())).toList();
        Cotizacion origen = c.getCotizacionOrigen();
        Solicitud s = c.getSolicitud();

        return new CotizacionResponse(
                c.getId(), c.getCodigo(), c.getCodigoCompleto(), c.getNumeroVersion(),
                origen == null ? null : origen.getCodigoCompleto(), origen == null ? null : origen.getId(),
                e.name(), e.getEtiqueta(),
                c.getCliente().getId(), c.getCliente().getNombreRazonSocial(), c.getCliente().getDocumento(),
                s == null ? null : s.getId(),
                s == null ? null : s.getCodigo() + " · " + s.getCategoria().getEtiqueta() + " · " + Objects.toString(s.getDescripcion(), ""),
                c.getUsuario().getNombre(),
                c.getFecha(), c.getFechaEmision(), c.getFechaVencimiento(), c.getDiasValidez(),
                c.getMargenAplicado(), c.getTasaIgv(), c.getSubtotal(), c.getIgv(), c.getMontoTotal(),
                c.getObservaciones(), c.getMotivoNoCierre(), c.getMotivoAnulacion(), c.getFilaVersion(),
                e.esEditable(), e == EstadoCotizacion.BORRADOR, e.permiteNuevaVersion(),
                siguientes, lineas);
    }
}
