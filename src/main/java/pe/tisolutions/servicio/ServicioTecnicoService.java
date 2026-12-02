package pe.tisolutions.servicio;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pe.tisolutions.dominio.*;
import pe.tisolutions.dto.ServicioDtos.*;
import pe.tisolutions.excepcion.*;
import pe.tisolutions.repositorio.ServicioTecnicoRepository;
import pe.tisolutions.repositorio.TecnicoRepository;

import java.time.Duration;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Objects;

/**
 * Programación de servicios técnicos (HU-05, HU-06): asignar técnico y horario, reprogramar y anular.
 * Un técnico no puede tener dos servicios que se crucen en el tiempo.
 */
@Service
public class ServicioTecnicoService {

    private static final DateTimeFormatter HORA = DateTimeFormatter.ofPattern("dd/MM HH:mm");
    private static final EnumSet<EstadoServicio> ACTIVOS =
            EnumSet.of(EstadoServicio.PENDIENTE, EstadoServicio.PROGRAMADO, EstadoServicio.EN_PROCESO);

    private final ServicioTecnicoRepository servicios;
    private final TecnicoRepository tecnicos;
    private final HorarioAtencion horario;

    public ServicioTecnicoService(ServicioTecnicoRepository servicios, TecnicoRepository tecnicos,
                                  HorarioAtencion horario) {
        this.servicios = servicios;
        this.tecnicos = tecnicos;
        this.horario = horario;
    }

    public String horarioTexto() {
        return horario.texto();
    }

    /** Horario para armar en pantalla solo las horas válidas de cada día. */
    public java.util.Map<String, Object> horarioPantalla() {
        return java.util.Map.of("texto", horario.texto(), "dias", horario.porDiaJs(),
                "anticipacionMinutos", horario.getAnticipacionMinutos());
    }

    @Transactional(readOnly = true)
    public List<ServicioFila> listar(EstadoServicio estado, TipoServicio tipo, Integer tecnicoId, Integer cotizacionId,
                                     boolean incluirCerrados) {
        return servicios.buscar(estado, tipo, tecnicoId, cotizacionId, incluirCerrados || estado != null || cotizacionId != null)
                .stream().map(ServicioTecnicoService::fila).toList();
    }

    @Transactional(readOnly = true)
    public ServicioDetalle obtener(Integer id) {
        return detalle(buscar(id));
    }

    @Transactional
    public ServicioDetalle programar(Integer id, ProgramacionRequest r) {
        ServicioTecnico s = buscar(id);
        if (r.filaVersion() != null && !r.filaVersion().equals(s.getFilaVersion())) {
            throw new ConflictoConcurrenciaException();
        }
        if (s.getEstado() != EstadoServicio.PENDIENTE && s.getEstado() != EstadoServicio.PROGRAMADO) {
            throw new ReglaNegocioException("Solo se programan servicios pendientes o ya programados (este está "
                    + s.getEstado().getEtiqueta().toLowerCase() + ").");
        }
        EstadoCotizacion ec = s.getCotizacion().getEstado();
        // Solo se asignan técnicos a trabajos ACEPTADOS o a VISITAS TÉCNICAS de cotizaciones abiertas
        if (s.getTipo() == TipoServicio.INSTALACION && ec != EstadoCotizacion.ACEPTADA) {
            throw new ReglaNegocioException("Solo se asignan técnicos a instalaciones de cotizaciones aceptadas (esta está "
                    + ec.getEtiqueta().toLowerCase() + ").");
        }
        if (s.getTipo() == TipoServicio.VISITA && EnumSet.of(EstadoCotizacion.ANULADA, EstadoCotizacion.RECHAZADA,
                EstadoCotizacion.REEMPLAZADA, EstadoCotizacion.SIN_RESPUESTA).contains(ec)) {
            throw new ReglaNegocioException("La cotización está " + ec.getEtiqueta().toLowerCase() + "; ya no se programan visitas.");
        }

        List<ErrorCampo> e = new ArrayList<>();
        Tecnico tecnico = r.tecnicoId() == null ? null : tecnicos.findById(r.tecnicoId()).orElse(null);
        if (tecnico == null || !tecnico.isActivo()) e.add(new ErrorCampo("tecnicoId", "Elige un técnico activo."));
        if (r.inicio() == null) e.add(new ErrorCampo("inicio", "Indica la fecha y hora de inicio."));
        if (r.fin() == null) e.add(new ErrorCampo("fin", "Indica la fecha y hora estimada de fin."));
        if (r.inicio() != null && r.inicio().isBefore(LocalDateTime.now().minusMinutes(5))) {
            e.add(new ErrorCampo("inicio", "La fecha de inicio no puede estar en el pasado."));
        }
        if (r.inicio() != null && r.fin() != null) {
            if (!r.fin().isAfter(r.inicio())) e.add(new ErrorCampo("fin", "El fin debe ser después del inicio."));
            else if (Duration.between(r.inicio(), r.fin()).toDays() > 30) e.add(new ErrorCampo("fin", "Máximo 30 días por servicio."));
        }
        // Horario de atención y anticipación: solo si cambia la fecha (editar solo la dirección no lo exige)
        boolean cambiaFecha = !Objects.equals(s.getFechaProgramada(), r.inicio()) || !Objects.equals(s.getFechaEstimadaFin(), r.fin());
        if (cambiaFecha && e.stream().noneMatch(x -> x.campo().equals("inicio") || x.campo().equals("fin"))) {
            e.addAll(horario.validar(r.inicio(), r.fin(), LocalDateTime.now()));
        }
        String direccion = r.direccion() == null ? "" : r.direccion().trim();
        if (direccion.isEmpty() || direccion.length() > 200) e.add(new ErrorCampo("direccion", "Indica la dirección del servicio (máximo 200 caracteres)."));

        boolean reprograma = s.getEstado() == EstadoServicio.PROGRAMADO && (
                !Objects.equals(s.getTecnico() == null ? null : s.getTecnico().getId(), r.tecnicoId())
                        || !Objects.equals(s.getFechaProgramada(), r.inicio())
                        || !Objects.equals(s.getFechaEstimadaFin(), r.fin()));
        String motivo = r.motivo() == null ? "" : r.motivo().trim();
        if (reprograma && motivo.isEmpty()) e.add(new ErrorCampo("motivo", "Indica el motivo de la reprogramación."));
        if (motivo.length() > 300) e.add(new ErrorCampo("motivo", "Máximo 300 caracteres."));
        if (!e.isEmpty()) throw new ValidacionException(e);

        // HU-06 escenario 2: el técnico ya tiene otro servicio en ese horario
        List<ServicioTecnico> cruces = servicios.cruces(tecnico.getId(), s.getId(), r.inicio(), r.fin());
        if (!cruces.isEmpty()) {
            throw new ReglaNegocioException(tecnico.getNombre() + " no está disponible: ya tiene "
                    + describir(cruces.get(0)) + ". Elige otro horario u otro técnico.");
        }

        s.programar(tecnico, r.inicio(), r.fin(), direccion, reprograma ? motivo : null);
        servicios.saveAndFlush(s);
        return detalle(s);
    }

    @Transactional
    public ServicioDetalle anular(Integer id, String motivo) {
        ServicioTecnico s = buscar(id);
        if (!s.getEstado().esActivo()) {
            throw new ReglaNegocioException("El servicio ya está " + s.getEstado().getEtiqueta().toLowerCase() + ".");
        }
        String m = motivo == null ? "" : motivo.trim();
        if (m.isEmpty() || m.length() > 300) {
            throw new ValidacionException(List.of(new ErrorCampo("motivo", "Indica el motivo de la anulación (máximo 300 caracteres).")));
        }
        s.anular(m);
        servicios.saveAndFlush(s);
        devolverCotizacionABorrador(s);
        return detalle(s);
    }

    /** Horario libre u ocupado de cada técnico activo, para elegir al programar. */
    @Transactional(readOnly = true)
    public List<Disponibilidad> disponibilidad(LocalDateTime inicio, LocalDateTime fin, Integer excluirServicioId) {
        int excluir = excluirServicioId == null ? 0 : excluirServicioId;
        return tecnicos.findByActivoTrueOrderByNombreAsc().stream().map(t -> {
            List<ServicioTecnico> c = inicio == null || fin == null || !fin.isAfter(inicio)
                    ? List.of() : servicios.cruces(t.getId(), excluir, inicio, fin);
            return new Disponibilidad(t.getId(), t.getNombre(), t.getEspecialidad(), t.getZona(), c.isEmpty(),
                    c.isEmpty() ? null : describir(c.get(0)));
        }).toList();
    }

    /**
     * Al terminar (o anular) la visita técnica, la cotización vuelve a BORRADOR para que Ventas
     * la complete con lo que midió el técnico.
     */
    void devolverCotizacionABorrador(ServicioTecnico s) {
        Cotizacion c = s.getCotizacion();
        if (s.getTipo() == TipoServicio.VISITA && c.getEstado() == EstadoCotizacion.REQUIERE_VISITA
                && !servicios.existsByCotizacionIdAndTipoAndEstadoIn(c.getId(), TipoServicio.VISITA, ACTIVOS)) {
            c.setEstado(EstadoCotizacion.BORRADOR);
        }
    }

    private ServicioTecnico buscar(Integer id) {
        return servicios.findById(id).orElseThrow(() -> new RecursoNoEncontradoException("El servicio no existe."));
    }

    private static String describir(ServicioTecnico s) {
        return s.getEtiqueta().toLowerCase() + " OS-" + String.format("%03d", s.getId()) + " (" + s.getCotizacion().getCliente().getNombreRazonSocial()
                + ") del " + s.getFechaProgramada().format(HORA) + " al " + s.getFechaEstimadaFin().format(HORA);
    }

    // ------------------------------------------------------------------ conversión a JSON

    static ServicioFila fila(ServicioTecnico s) {
        Cotizacion c = s.getCotizacion();
        Tecnico t = s.getTecnico();
        return new ServicioFila(s.getId(), s.getTipo().name(), s.getEtiqueta(), s.getEstado().name(),
                s.getEstado().getEtiqueta(), s.isConfirmado(), c.getId(), c.getCodigoCompleto(),
                c.getCliente().getNombreRazonSocial(), t == null ? null : t.getId(), t == null ? null : t.getNombre(),
                s.getFechaProgramada(), s.getFechaEstimadaFin(), s.getDireccion(), s.getDescripcion(),
                s.getAprobadoCliente(), s.getConfirmadoCliente());
    }

    static ServicioDetalle detalle(ServicioTecnico s) {
        Cliente cl = s.getCotizacion().getCliente();
        InformeTecnico i = s.getInforme();
        InformeDto informe = i == null ? null : new InformeDto(i.getActividades(), i.getDatosLugar(), i.getObservaciones(),
                i.getFechaRegistro(),
                i.getMateriales().stream().map(m -> new MaterialDto(
                        m.getProducto() == null ? null : m.getProducto().getId(), m.getDescripcion(), m.getUnidad(),
                        m.getCantidad(),
                        m.getProducto() == null ? null : m.getProducto().getProveedor().getNombre(),
                        m.getProducto() == null ? null : m.getProducto().getPrecio())).toList(),
                i.getFotos().stream().map(f -> new FotoDto(f.getId(), f.getNombreOriginal(), f.getFecha())).toList());
        return new ServicioDetalle(fila(s), cl.getDocumento(), cl.getTelefono(), cl.getEmail(), s.getMotivoReprogramacion(),
                s.getMotivoAnulacion(), s.getFechaCreacion(), s.getFechaInicioReal(), s.getFechaFinReal(),
                s.getFilaVersion(), informe, disponibilidad(s),
                s.getActas().stream().map(a -> ActaEquipoService.dto(a, true)).toList());
    }

    /** Lo que indicó el cliente (null si todavía no la registró). */
    public static DisponibilidadCliente disponibilidad(ServicioTecnico s) {
        if (s.getDispFecha() == null) {
            return null;
        }
        return new DisponibilidadCliente(
                s.getDispDias() == null || s.getDispDias().isBlank() ? List.of() : List.of(s.getDispDias().split(",")),
                s.getDispFranja(), s.getDireccion(), s.getContactoLugar(), s.getTelefonoLugar(), s.getNotaCliente(),
                s.getDispFecha());
    }
}
