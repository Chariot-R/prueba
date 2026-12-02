package pe.tisolutions.servicio;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pe.tisolutions.dominio.*;
import pe.tisolutions.dto.PortalDtos.*;
import pe.tisolutions.excepcion.RecursoNoEncontradoException;
import pe.tisolutions.repositorio.CotizacionRepository;
import pe.tisolutions.repositorio.ServicioTecnicoRepository;
import pe.tisolutions.repositorio.SolicitudRepository;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;

/**
 * Seguimiento que ve el CLIENTE de cada trabajo: solicitud, visitas, cotizaciones, respuesta,
 * instalación e informe técnico. Todo se filtra por el cliente de la sesión y nunca se muestran
 * datos internos (costos del proveedor, márgenes, borradores, servicios anulados).
 */
@Service
public class PortalService {

    /**
     * Lo que el cliente puede ver: nunca borradores internos ni versiones reemplazadas.
     * Mientras se espera la visita técnica (REQUIERE_VISITA) el cliente ve la visita programada, no la cotización:
     * la visita es gratis y la fecha se acuerda por teléfono, así que no tiene nada que aprobar.
     */
    public static final EnumSet<EstadoCotizacion> VISIBLES = EnumSet.of(
            EstadoCotizacion.EMITIDA, EstadoCotizacion.EN_NEGOCIACION, EstadoCotizacion.ACEPTADA,
            EstadoCotizacion.RECHAZADA, EstadoCotizacion.SIN_RESPUESTA);

    private static final DateTimeFormatter FECHA_HORA = DateTimeFormatter.ofPattern("dd/MM/yyyy 'a las' HH:mm");

    private final SolicitudRepository solicitudes;
    private final CotizacionRepository cotizaciones;
    private final ServicioTecnicoRepository servicios;
    private final CotizacionService cotizacionService;
    private final HorarioAtencion horario;

    public PortalService(SolicitudRepository solicitudes, CotizacionRepository cotizaciones,
                         ServicioTecnicoRepository servicios, CotizacionService cotizacionService,
                         HorarioAtencion horario) {
        this.horario = horario;
        this.solicitudes = solicitudes;
        this.cotizaciones = cotizaciones;
        this.servicios = servicios;
        this.cotizacionService = cotizacionService;
    }

    // =====================================================================
    //  CONSULTAS
    // =====================================================================

    @Transactional(readOnly = true)
    public SeguimientoDto deSolicitud(Integer clienteId, Integer solicitudId) {
        Solicitud s = solicitudes.findById(solicitudId)
                .filter(x -> x.getCliente().getId().equals(clienteId))
                .orElseThrow(() -> new RecursoNoEncontradoException("La solicitud no existe."));
        return armar(s, cotizaciones.findBySolicitudIdOrderByFechaAscIdAsc(s.getId()));
    }

    @Transactional(readOnly = true)
    public SeguimientoDto deCotizacion(Integer clienteId, Integer cotizacionId) {
        Cotizacion c = cotizaciones.findById(cotizacionId)
                .filter(k -> k.getCliente().getId().equals(clienteId))
                .filter(k -> VISIBLES.contains(k.getEstado()) || k.getEstado() == EstadoCotizacion.REEMPLAZADA)
                .orElseThrow(() -> new RecursoNoEncontradoException("La cotización no existe."));
        if (c.getSolicitud() != null) {
            return deSolicitud(clienteId, c.getSolicitud().getId());
        }
        return armar(null, cotizaciones.findByCodigoOrderByNumeroVersionAsc(c.getCodigo()));
    }

    /** Etapa corta de cada solicitud para la tabla de "Mi cuenta". */
    @Transactional(readOnly = true)
    public List<SolicitudDto> solicitudesDe(Integer clienteId) {
        return solicitudes.findByClienteIdOrderByFechaCreacionDesc(clienteId).stream().map(s -> {
            List<Cotizacion> todas = cotizaciones.findBySolicitudIdOrderByFechaAscIdAsc(s.getId());
            Etapa e = etapa(s, visibles(todas), serviciosActivos(todas), motivoCierre(todas));
            boolean pendiente = visibles(todas).stream().anyMatch(this::pendienteDeCliente);
            return new SolicitudDto(s.getId(), s.getCodigo(), s.getFechaCreacion(), s.getCategoria().getEtiqueta(), s.getDescripcion(), s.getEstado().name(),
                    e.nombre(), pendiente);
        }).toList();
    }

    /** Foto de un informe: solo si el servicio es de una cotización del cliente y ya terminó. */
    @Transactional(readOnly = true)
    public InformeFoto foto(Integer clienteId, Integer servicioId, Integer fotoId) {
        ServicioTecnico s = servicios.findById(servicioId)
                .filter(x -> x.getCotizacion().getCliente().getId().equals(clienteId))
                .filter(x -> x.getEstado() == EstadoServicio.FINALIZADO)
                .orElseThrow(() -> new RecursoNoEncontradoException("La foto no existe."));
        InformeTecnico i = s.getInforme();
        return (i == null ? List.<InformeFoto>of() : i.getFotos()).stream()
                .filter(f -> f.getId().equals(fotoId)).findFirst()
                .orElseThrow(() -> new RecursoNoEncontradoException("La foto no existe."));
    }

    /** ¿El cliente tiene algo que hacer con esta cotización? Solo aceptarla o rechazarla (las fechas se acuerdan por teléfono). */
    public boolean pendienteDeCliente(Cotizacion c) {
        return esperaDecision(c);
    }

    public static boolean esperaDecision(Cotizacion c) {
        boolean vencida = c.getFechaVencimiento() != null && c.getFechaVencimiento().isBefore(LocalDateTime.now());
        return !vencida && (c.getEstado() == EstadoCotizacion.EMITIDA || c.getEstado() == EstadoCotizacion.SIN_RESPUESTA);
    }

    // =====================================================================
    //  ARMADO DEL SEGUIMIENTO
    // =====================================================================

    private SeguimientoDto armar(Solicitud s, List<Cotizacion> todas) {
        List<Cotizacion> visibles = visibles(todas);
        List<ServicioTecnico> servs = serviciosActivos(todas);

        // Conversaciones (una por código; juntan todas las versiones)
        Map<String, List<ComentarioDto>> conversaciones = new LinkedHashMap<>();
        for (Cotizacion c : todas) {
            if (VISIBLES.contains(c.getEstado()) || c.getEstado() == EstadoCotizacion.REEMPLAZADA) {
                conversaciones.computeIfAbsent(c.getCodigo(), cotizacionService::conversacionDe);
            }
        }

        List<CotizacionPortalDto> cotis = new ArrayList<>();
        for (int i = visibles.size() - 1; i >= 0; i--) {          // la más reciente primero
            cotis.add(cotizacion(visibles.get(i), conversaciones.getOrDefault(visibles.get(i).getCodigo(), List.of()), servs));
        }

        Etapa e = etapa(s, visibles, servs, motivoCierre(todas));
        String titulo = s != null ? s.getDescripcion()
                : "Cotización " + visibles.stream().reduce((a, b) -> b).map(Cotizacion::getCodigoCompleto).orElse("");
        LocalDateTime fecha = s != null ? s.getFechaCreacion()
                : todas.stream().map(Cotizacion::getFechaEmision).filter(Objects::nonNull).findFirst().orElse(null);

        Cliente cliente = s != null ? s.getCliente() : todas.isEmpty() ? null : todas.get(0).getCliente();
        return new SeguimientoDto(s == null ? null : s.getId(), s == null ? null : s.getCodigo(),
                s == null ? null : s.getCategoria().getEtiqueta(), titulo, fecha, e.nombre(), e.siguientePaso(),
                lineaTiempo(s, todas, servs, conversaciones), cotis, servs.stream().map(PortalService::servicio).toList(),
                horario.texto(), cliente == null ? null : cliente.getTelefono());
    }

    private static List<Cotizacion> visibles(List<Cotizacion> todas) {
        return todas.stream().filter(c -> VISIBLES.contains(c.getEstado())).toList();
    }

    /** Motivo con que Ventas cerró la última cotización anulada (el cliente lo ve en "En qué va"). */
    private static String motivoCierre(List<Cotizacion> todas) {
        String m = null;
        for (Cotizacion c : todas) {
            if (c.getEstado() == EstadoCotizacion.ANULADA && c.getMotivoAnulacion() != null) m = c.getMotivoAnulacion();
        }
        return m;
    }

    private List<ServicioTecnico> serviciosActivos(List<Cotizacion> todas) {
        if (todas.isEmpty()) {
            return List.of();
        }
        return servicios.deCotizaciones(todas.stream().map(Cotizacion::getId).toList()).stream()
                .filter(x -> x.getEstado() != EstadoServicio.ANULADO).toList();
    }

    private record Etapa(String nombre, String siguientePaso) {
    }

    /** En qué va el trabajo y qué sigue, en palabras del cliente. */
    private static Etapa etapa(Solicitud s, List<Cotizacion> visibles, List<ServicioTecnico> servs, String motivoCierre) {
        ServicioTecnico instalacion = ultimo(servs, TipoServicio.INSTALACION);
        if (instalacion != null) {
            String trabajo = instalacion.getEtiqueta();          // Instalación, Mantenimiento o Soporte técnico
            return switch (instalacion.getEstado()) {
                case FINALIZADO -> new Etapa("Trabajo terminado",
                        "El trabajo se completó. Puedes revisar el informe técnico y las fotos más abajo.");
                case EN_PROCESO -> new Etapa(trabajo + " en curso",
                        "El técnico " + nombreTecnico(instalacion) + " está realizando el trabajo.");
                case PROGRAMADO -> new Etapa(trabajo + (femenino(trabajo) ? " programada" : " programado"),
                        "El trabajo está programado para el " + instalacion.getFechaProgramada().format(FECHA_HORA)
                                + " con el técnico " + nombreTecnico(instalacion) + "." + NOTA_OTRO_DIA);
                default -> new Etapa("Aceptada, por programar",
                        "Aceptaste la cotización. Estamos coordinando la fecha del trabajo; te contactaremos.");
            };
        }
        Cotizacion vigente = visibles.isEmpty() ? null : visibles.get(visibles.size() - 1);
        if (vigente != null) {
            boolean vencida = vigente.getFechaVencimiento() != null
                    && vigente.getFechaVencimiento().isBefore(LocalDateTime.now());
            return switch (vigente.getEstado()) {
                case EMITIDA, SIN_RESPUESTA -> vencida
                        ? new Etapa("Cotización vencida",
                                "La cotización venció. Envíanos un comentario si deseas una versión actualizada.")
                        : new Etapa("Esperando tu respuesta",
                                "Revisa la cotización y acéptala, recházala o envíanos tus comentarios.");
                case EN_NEGOCIACION -> new Etapa("En negociación",
                        "Recibimos tus comentarios. Un asesor te responderá en esta misma página.");
                case ACEPTADA -> new Etapa("Aceptada",
                        "Aceptaste la cotización. Estamos coordinando la fecha del trabajo.");
                case RECHAZADA -> new Etapa("Rechazada",
                        "Rechazaste esta cotización. Si necesitas algo más, envía una nueva solicitud.");
                default -> new Etapa(vigente.getEstado().getEtiqueta(), "");
            };
        }
        // Cerrada sin venta después de la visita (por ejemplo, la falla la cubrió la garantía)
        if (s != null && s.getEstado() == EstadoSolicitud.CERRADA && motivoCierre != null) {
            return new Etapa("Cerrada", "Tu solicitud quedó cerrada: " + motivoCierre);
        }
        ServicioTecnico visita = ultimo(servs, TipoServicio.VISITA);
        if (visita != null) {
            return switch (visita.getEstado()) {
                case PROGRAMADO -> new Etapa("Visita técnica programada",
                        "El técnico " + nombreTecnico(visita) + " visitará el lugar el "
                                + visita.getFechaProgramada().format(FECHA_HORA) + " para tomar medidas." + NOTA_OTRO_DIA);
                case EN_PROCESO -> new Etapa("Visita técnica en curso",
                        "El técnico " + nombreTecnico(visita) + " está revisando el lugar.");
                case FINALIZADO -> new Etapa("Preparando cotización",
                        "La visita técnica terminó. Estamos preparando tu cotización con los datos tomados.");
                default -> new Etapa("Visita técnica por programar",
                        "Necesitamos visitar el lugar para tomar medidas. Te llamaremos para acordar el día.");
            };
        }
        if (s != null && s.getEstado() == EstadoSolicitud.CERRADA) {
            return new Etapa("Cerrada", "Esta solicitud fue cerrada.");
        }
        if (s != null && s.getEstado() == EstadoSolicitud.NUEVA) {
            return new Etapa("Recibida", "Recibimos tu solicitud. Un asesor de ventas la revisará y te contactará.");
        }
        return new Etapa("En preparación", "Nuestro equipo está preparando tu cotización.");
    }

    /** "Instalación" y "Visita técnica" son femeninos; "Mantenimiento" y "Soporte técnico", masculinos. */
    private static boolean femenino(String nombre) {
        return nombre.startsWith("Instalación") || nombre.startsWith("Visita");
    }

    /** La fecha se acordó por teléfono; si algo cambia, el cliente avisa. */
    private static final String NOTA_OTRO_DIA = " Si necesitas otro día, llámanos o escríbenos.";

    private static ServicioTecnico ultimo(List<ServicioTecnico> servs, TipoServicio tipo) {
        ServicioTecnico r = null;
        for (ServicioTecnico x : servs) {
            if (x.getTipo() == tipo) r = x;
        }
        return r;
    }

    private static String nombreTecnico(ServicioTecnico s) {
        return s.getTecnico() == null ? "asignado" : s.getTecnico().getNombre();
    }

    private static List<EventoDto> lineaTiempo(Solicitud s, List<Cotizacion> todas, List<ServicioTecnico> servs,
                                               Map<String, List<ComentarioDto>> conversaciones) {
        LocalDateTime ahora = LocalDateTime.now();
        List<EventoDto> ev = new ArrayList<>();
        if (s != null) {
            ev.add(new EventoDto(s.getFechaCreacion(), "Solicitud registrada", s.getCodigo() + " · " + s.getCategoria().getEtiqueta(), true));
        }
        for (Cotizacion c : todas) {
            if (c.getFechaEmision() != null && (VISIBLES.contains(c.getEstado()) || c.getEstado() == EstadoCotizacion.REEMPLAZADA)) {
                ev.add(new EventoDto(c.getFechaEmision(), "Cotización " + c.getCodigoCompleto() + " enviada",
                        "Total S/ " + String.format(java.util.Locale.US, "%,.2f", c.getMontoTotal()), true));
            }
        }
        conversaciones.values().forEach(lista -> lista.forEach(m -> {
            if (m.accion() == null) return;
            String titulo = switch (m.accion()) {
                case "ACEPTADA" -> "Aceptaste la cotización " + m.cotizacion();
                case "RECHAZADA" -> "Rechazaste la cotización " + m.cotizacion();
                default -> "Pediste cambios en la cotización " + m.cotizacion();
            };
            ev.add(new EventoDto(m.fecha(), titulo, m.mensaje(), true));
        }));
        // Los servicios van al final: si coinciden en el mismo segundo (p. ej. aceptar genera la orden), quedan después
        for (ServicioTecnico x : servs) {
            boolean visita = x.getTipo() == TipoServicio.VISITA;
            String nombre = x.getEtiqueta();                       // Visita técnica, Instalación, Mantenimiento...
            String a = femenino(nombre) ? "a" : "o";              // programada / programado
            ev.add(new EventoDto(x.getFechaCreacion(),
                    visita ? "Se ordenó una visita técnica" : "Se generó la orden de " + nombre.toLowerCase(),
                    visita ? "Un técnico tomará medidas del lugar antes de cotizar." : "Cotización " + x.getCotizacion().getCodigoCompleto(),
                    true));
            if (x.getConfirmadoCliente() != null) {
                ev.add(new EventoDto(x.getConfirmadoCliente(), "Confirmaste la fecha de" + (femenino(nombre) ? " la " : "l ") + nombre.toLowerCase(),
                        x.getFechaProgramada() == null ? null : x.getFechaProgramada().format(FECHA_HORA), true));
            }
            if (x.getAprobadoCliente() != null) {
                ev.add(new EventoDto(x.getAprobadoCliente(), "Diste el visto bueno a la visita técnica", null, true));
            }
            if (x.getFechaProgramada() != null && x.getFechaInicioReal() == null) {
                ev.add(new EventoDto(x.getFechaProgramada(), nombre + " programad" + a,
                        "Técnico: " + nombreTecnico(x) + (x.getDireccion() == null ? "" : " · " + x.getDireccion()),
                        !x.getFechaProgramada().isAfter(ahora)));
            }
            if (x.getFechaInicioReal() != null) {
                ev.add(new EventoDto(x.getFechaInicioReal(), nombre + " iniciad" + a, "Técnico: " + nombreTecnico(x), true));
            }
            if (x.getFechaFinReal() != null) {
                ev.add(new EventoDto(x.getFechaFinReal(), nombre + " finalizad" + a,
                        x.getInforme() != null ? "Informe técnico disponible" : null, true));
            }
            for (ActaEquipo ac : x.getActas()) {                     // equipos que se llevó el técnico
                String eq = ac.getDescripcion() + " (" + ac.getCodigo() + ")";
                ev.add(new EventoDto(ac.getFechaRetiro(), "Se retiró tu equipo para revisarlo", eq, true));
                if (ac.getConfirmadoRetiro() != null) ev.add(new EventoDto(ac.getConfirmadoRetiro(), "Confirmaste la entrega del equipo", eq, true));
                if (ac.getFechaTaller() != null) ev.add(new EventoDto(ac.getFechaTaller(), "Tu equipo está en el taller", eq, true));
                if (ac.getFechaGarantia() != null) ev.add(new EventoDto(ac.getFechaGarantia(), "Tu equipo se envió a garantía", eq, true));
                if (ac.getFechaListo() != null) ev.add(new EventoDto(ac.getFechaListo(), "Tu equipo está listo", ac.getNota(), true));
                if (ac.getFechaDevolucion() != null) ev.add(new EventoDto(ac.getFechaDevolucion(), "Te devolvimos tu equipo", eq, true));
                if (ac.getConfirmadoDevolucion() != null) ev.add(new EventoDto(ac.getConfirmadoDevolucion(), "Confirmaste que recibiste tu equipo", eq, true));
            }
        }
        ev.sort(Comparator.comparing(EventoDto::fecha, Comparator.nullsLast(Comparator.naturalOrder())));
        return ev;
    }

    private static CotizacionPortalDto cotizacion(Cotizacion c, List<ComentarioDto> comentarios, List<ServicioTecnico> servs) {
        boolean preliminar = c.getEstado() == EstadoCotizacion.REQUIERE_VISITA;
        boolean visitaPorAprobar = false;   // la visita ya no se aprueba: se acuerda por teléfono
        boolean vencida = c.getFechaVencimiento() != null && c.getFechaVencimiento().isBefore(LocalDateTime.now());
        List<LineaPortalDto> lineas = c.getDetalles().stream().map(d -> new LineaPortalDto(
                d.getNroLinea(), d.getTipoItem().getEtiqueta(), d.getDescripcion(), d.getUnidad(), d.getCantidad(),
                d.getPrecioUnitario(), d.getImporte())).toList();
        return new CotizacionPortalDto(c.getId(), c.getCodigoCompleto(), c.getEstado().name(), c.getEstado().getEtiqueta(),
                c.getFechaEmision(), c.getFechaVencimiento(), vencida, c.getSubtotal(), c.getIgv(), c.getMontoTotal(),
                c.getObservaciones(), c.getUsuario().getNombre(), lineas, comentarios,
                CotizacionService.esperaRespuesta(c.getEstado()),
                CotizacionService.admiteComentarios(c.getEstado()), preliminar, visitaPorAprobar);
    }

    private static ServicioPortalDto servicio(ServicioTecnico x) {
        InformePortalDto informe = null;
        InformeTecnico i = x.getInforme();
        if (i != null && x.getEstado() == EstadoServicio.FINALIZADO) {
            informe = new InformePortalDto(i.getActividades(), i.getDatosLugar(), i.getObservaciones(), i.getFechaRegistro(),
                    i.getMateriales().stream().map(m -> new MaterialPortalDto(m.getDescripcion(), m.getUnidad(), m.getCantidad())).toList(),
                    i.getFotos().stream().map(f -> new FotoPortalDto(f.getId(), f.getNombreOriginal())).toList());
        }
        return new ServicioPortalDto(x.getId(), x.getTipo().name(), x.getEtiqueta(), x.getEstado().name(),
                x.getEstado().getEtiqueta(), x.getTipo() == TipoServicio.INSTALACION ? x.getDescripcion() : null,
                x.getDireccion(), x.getFechaProgramada(), x.getFechaEstimadaFin(), x.getFechaInicioReal(), x.getFechaFinReal(),
                x.getTecnico() == null ? null : x.getTecnico().getNombre(), x.getCotizacion().getCodigoCompleto(),
                x.getAprobadoCliente(), informe, ServicioTecnicoService.disponibilidad(x), x.getConfirmadoCliente(),
                x.getActas().stream().map(a -> ActaEquipoService.dto(a, false)).toList());
    }
}
