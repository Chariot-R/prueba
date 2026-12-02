package pe.tisolutions.servicio;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;
import pe.tisolutions.dominio.*;
import pe.tisolutions.dto.ServicioDtos.*;
import pe.tisolutions.excepcion.*;
import pe.tisolutions.repositorio.*;
import pe.tisolutions.seguridad.UsuarioActual;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

/**
 * Lo que hace el técnico desde su celular (HU-07, HU-08): ver sus órdenes, registrar el informe
 * (actividades, datos del lugar, materiales, observaciones), subir fotos y finalizar.
 * No hay pasos de "confirmar" ni "iniciar": desde el día de la cita el técnico llena el informe,
 * sube fotos y finaliza. Antes de ese día la orden solo se puede ver.
 * Cada técnico solo ve y modifica SUS órdenes.
 */
@Service
public class OrdenesTecnicoService {

    private static final int MAX_FOTOS = 10;

    private final ServicioTecnicoRepository servicios;
    private final TecnicoRepository tecnicos;
    private final InformeTecnicoRepository informes;
    private final ProductoRepository productos;
    private final AlmacenFotos almacen;
    private final UsuarioActual usuarioActual;
    private final ServicioTecnicoService programacion;
    private final NotificacionService avisos;
    private final EstadoSolicitudService estadoSolicitud;

    public OrdenesTecnicoService(ServicioTecnicoRepository servicios, TecnicoRepository tecnicos,
                                 InformeTecnicoRepository informes, ProductoRepository productos, AlmacenFotos almacen,
                                 UsuarioActual usuarioActual, ServicioTecnicoService programacion,
                                 NotificacionService avisos, EstadoSolicitudService estadoSolicitud) {
        this.avisos = avisos;
        this.estadoSolicitud = estadoSolicitud;
        this.servicios = servicios;
        this.tecnicos = tecnicos;
        this.informes = informes;
        this.productos = productos;
        this.almacen = almacen;
        this.usuarioActual = usuarioActual;
        this.programacion = programacion;
    }

    @Transactional(readOnly = true)
    public List<ServicioFila> misOrdenes() {
        return servicios.deTecnico(yo().getId()).stream().map(ServicioTecnicoService::fila).toList();
    }

    @Transactional(readOnly = true)
    public ServicioDetalle orden(Integer id) {
        return ServicioTecnicoService.detalle(mia(id));
    }

    @Transactional
    public ServicioDetalle guardarInforme(Integer id, InformeRequest r) {
        ServicioTecnico s = mia(id);
        enCurso(s, "registrar el informe de");
        List<ErrorCampo> e = new ArrayList<>();
        largo(r.actividades(), "actividades", e);
        largo(r.datosLugar(), "datosLugar", e);
        largo(r.observaciones(), "observaciones", e);

        List<InformeMaterial> lista = new ArrayList<>();
        List<MaterialRequest> pedidos = r.materiales() == null ? List.of() : r.materiales();
        if (pedidos.size() > 50) e.add(new ErrorCampo("materiales", "Máximo 50 materiales."));
        for (int i = 0; i < pedidos.size() && i < 50; i++) {
            MaterialRequest m = pedidos.get(i);
            String p = "materiales[" + i + "].";
            Producto producto = m.productoId() == null ? null : productos.findById(m.productoId()).orElse(null);
            String desc = producto != null ? producto.getNombre() : texto(m.descripcion());
            String unidad = producto != null ? producto.getUnidad() : texto(m.unidad()).toUpperCase();
            if (desc.isEmpty() || desc.length() > 150) e.add(new ErrorCampo(p + "descripcion", "Describe el material."));
            if (unidad.isEmpty() || unidad.length() > 10) e.add(new ErrorCampo(p + "unidad", "Indica la unidad."));
            BigDecimal cant = m.cantidad();
            if (cant == null || cant.signum() <= 0 || cant.scale() > 2 || cant.compareTo(new BigDecimal("99999999")) > 0) {
                e.add(new ErrorCampo(p + "cantidad", "Cantidad mayor a 0 (máx. 2 decimales)."));
            }
            if (e.isEmpty()) lista.add(new InformeMaterial(producto, desc, unidad, cant));
        }
        if (!e.isEmpty()) throw new ValidacionException(e);

        InformeTecnico informe = informeDe(s);
        informe.actualizar(nulo(r.actividades()), nulo(r.datosLugar()), nulo(r.observaciones()), lista);
        informes.saveAndFlush(informe);
        return ServicioTecnicoService.detalle(servicios.findById(id).orElseThrow());
    }

    @Transactional
    public ServicioDetalle subirFoto(Integer id, MultipartFile archivo) {
        ServicioTecnico s = mia(id);
        enCurso(s, "agregar fotos a");
        InformeTecnico informe = informeDe(s);
        if (informe.getFotos().size() >= MAX_FOTOS) {
            throw new ReglaNegocioException("Máximo " + MAX_FOTOS + " fotos por servicio. Elimina alguna para subir otra.");
        }
        AlmacenFotos.Guardada g = almacen.guardar(archivo);
        String original = archivo.getOriginalFilename() == null ? "foto" : archivo.getOriginalFilename();
        original = original.replaceAll("[\\\\/:*?\"<>|]", "_");
        if (original.length() > 150) original = original.substring(original.length() - 150);
        informe.agregarFoto(new InformeFoto(g.archivo(), original, g.tipoMime(), g.tamano()));
        informes.saveAndFlush(informe);
        return ServicioTecnicoService.detalle(servicios.findById(id).orElseThrow());
    }

    @Transactional
    public ServicioDetalle borrarFoto(Integer id, Integer fotoId) {
        ServicioTecnico s = mia(id);
        enCurso(s, "quitar fotos de");
        InformeTecnico informe = informeDe(s);
        InformeFoto foto = informe.getFotos().stream().filter(f -> f.getId().equals(fotoId)).findFirst()
                .orElseThrow(() -> new RecursoNoEncontradoException("La foto no existe."));
        informe.getFotos().remove(foto);
        informes.saveAndFlush(informe);
        almacen.borrar(foto.getArchivo());
        return ServicioTecnicoService.detalle(servicios.findById(id).orElseThrow());
    }

    /** HU-07 escenario 2: no se finaliza con datos incompletos. */
    @Transactional
    public ServicioDetalle finalizar(Integer id) {
        ServicioTecnico s = mia(id);
        enCurso(s, "finalizar");
        InformeTecnico i = s.getInforme();
        List<ErrorCampo> e = new ArrayList<>();
        if (i == null || texto(i.getActividades()).length() < 10) {
            e.add(new ErrorCampo("actividades", "Describe las actividades realizadas (al menos 10 caracteres) y guarda el informe."));
        }
        if (s.getTipo() == TipoServicio.VISITA && (i == null || texto(i.getDatosLugar()).length() < 10)) {
            e.add(new ErrorCampo("datosLugar", "En una visita técnica, registra los datos del lugar (medidas, recorridos...)."));
        }
        if (i == null || i.getFotos().isEmpty()) {
            e.add(new ErrorCampo("fotos", "Adjunta al menos una foto como evidencia."));
        }
        if (!e.isEmpty()) throw new ValidacionException(e);
        s.finalizar();
        servicios.saveAndFlush(s);
        programacion.devolverCotizacionABorrador(s);
        estadoSolicitud.actualizar(s.getCotizacion().getSolicitud());   // instalación terminada: solicitud CERRADA
        avisos.avisar(NotificacionService.INFORME, s.getTecnico().getNombre() + " terminó "
                        + NotificacionService.codigoOrden(s.getId()) + " (" + s.getEtiqueta().toLowerCase() + ")",
                s.getCotizacion().getCliente().getNombreRazonSocial() + " · " + s.getCotizacion().getCodigoCompleto()
                        + (s.getTipo() == TipoServicio.VISITA ? ": la cotización volvió a borrador con los datos de la visita." : ": informe listo para revisar."),
                NotificacionService.aServicio(s.getId()));
        return ServicioTecnicoService.detalle(s);
    }

    /** Foto de un servicio, comprobando que el técnico sea el asignado. */
    @Transactional(readOnly = true)
    public InformeFoto fotoMia(Integer id, Integer fotoId) {
        return buscarFoto(mia(id), fotoId);
    }

    @Transactional(readOnly = true)
    public InformeFoto foto(Integer servicioId, Integer fotoId) {
        ServicioTecnico s = servicios.findById(servicioId)
                .orElseThrow(() -> new RecursoNoEncontradoException("El servicio no existe."));
        return buscarFoto(s, fotoId);
    }

    // ------------------------------------------------------------------

    private InformeFoto buscarFoto(ServicioTecnico s, Integer fotoId) {
        InformeTecnico i = s.getInforme();
        return (i == null ? List.<InformeFoto>of() : i.getFotos()).stream().filter(f -> f.getId().equals(fotoId))
                .findFirst().orElseThrow(() -> new RecursoNoEncontradoException("La foto no existe."));
    }

    private Tecnico yo() {
        return tecnicos.findByUsuarioId(usuarioActual.idPersonal()).orElseThrow(() -> new ReglaNegocioException(
                "Tu cuenta todavía no está registrada como técnico. Pide al administrador que la enlace en Técnicos."));
    }

    private ServicioTecnico mia(Integer id) {
        ServicioTecnico s = servicios.findById(id).orElse(null);
        if (s == null || s.getTecnico() == null || !s.getTecnico().getId().equals(yo().getId())
                || s.getEstado() == EstadoServicio.ANULADO) {
            // Mismo mensaje si no existe o si es de otro técnico: no se revela nada ajeno
            throw new RecursoNoEncontradoException("La orden no existe o no está asignada a ti.");
        }
        return s;
    }

    private InformeTecnico informeDe(ServicioTecnico s) {
        return informes.findByServicioId(s.getId()).orElseGet(() -> {
            InformeTecnico nuevo = informes.save(new InformeTecnico(s));
            s.vincularInforme(nuevo);
            return nuevo;
        });
    }

    /**
     * El técnico trabaja la orden desde el día de la cita: así no se puede cerrar una visita sin haber ido.
     * Solo una orden "Programada" se trabaja (pendiente o finalizada no se tocan).
     */
    static void enCurso(ServicioTecnico s, String accion) {
        if (s.getEstado() != EstadoServicio.PROGRAMADO) {
            throw new ReglaNegocioException("No se puede " + accion + " la orden: su estado es \""
                    + s.getEstado().getEtiqueta() + "\".");
        }
        LocalDate dia = s.getFechaProgramada().toLocalDate();
        if (LocalDate.now().isBefore(dia)) {
            throw new ReglaNegocioException("La orden está programada para el " + dia.format(DIA)
                    + ": podrás llenar el informe y finalizarla desde ese día.");
        }
    }

    private static final DateTimeFormatter DIA = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    private static void largo(String valor, String campo, List<ErrorCampo> e) {
        if (valor != null && valor.length() > 1000) e.add(new ErrorCampo(campo, "Máximo 1000 caracteres."));
    }

    private static String texto(String s) {
        return s == null ? "" : s.trim();
    }

    private static String nulo(String s) {
        String t = texto(s);
        return t.isEmpty() ? null : t;
    }
}
