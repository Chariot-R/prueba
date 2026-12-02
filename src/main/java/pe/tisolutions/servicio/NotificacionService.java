package pe.tisolutions.servicio;

import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pe.tisolutions.dominio.Notificacion;
import pe.tisolutions.dto.NotificacionDtos.*;
import pe.tisolutions.repositorio.NotificacionRepository;
import pe.tisolutions.seguridad.UsuarioActual;

import java.time.LocalDateTime;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Notificaciones para Ventas y el administrador.
 * Los demás servicios llaman a {@link #avisar} cuando un cliente o un técnico hace algo que el personal debe
 * ver: comenta, acepta, rechaza, aprueba una visita, confirma una fecha, crea una solicitud, termina un informe...
 * El aviso se guarda en la MISMA transacción que la acción (si la acción falla, no queda aviso).
 * Todas las ven Ventas y el administrador; cada usuario marca las suyas como leídas.
 */
@Service
public class NotificacionService {

    /** El contador solo cuenta los avisos de los últimos días (los más viejos ya no son novedad). */
    private static final int DIAS_NOVEDAD = 30;
    private static final int MAXIMO_LISTA = 50;

    // Tipos (sirven para el color o el filtro en la pantalla)
    public static final String COMENTARIO = "COMENTARIO";
    public static final String ACEPTADA = "ACEPTADA";
    public static final String RECHAZADA = "RECHAZADA";
    public static final String VISITA = "VISITA";
    public static final String FECHA = "FECHA";
    public static final String SOLICITUD = "SOLICITUD";
    public static final String INFORME = "INFORME";
    public static final String EQUIPO = "EQUIPO";

    private final NotificacionRepository notificaciones;
    private final UsuarioActual usuarioActual;

    public NotificacionService(NotificacionRepository notificaciones, UsuarioActual usuarioActual) {
        this.notificaciones = notificaciones;
        this.usuarioActual = usuarioActual;
    }

    @Transactional
    public void avisar(String tipo, String titulo, String detalle, String enlace) {
        notificaciones.save(new Notificacion(tipo, titulo, detalle, enlace));
    }

    // --------------------------------------------------------------- enlaces de la intranet

    public static String aCotizacion(Integer id) {
        return "/intranet/cotizaciones/" + id;
    }

    public static String aServicio(Integer id) {
        return "/intranet/servicios/" + id;
    }

    public static String codigoOrden(Integer servicioId) {
        return String.format("OS-%03d", servicioId);
    }

    // --------------------------------------------------------------- bandeja del usuario

    @Transactional(readOnly = true)
    public BandejaDto bandeja() {
        Integer yo = usuarioActual.idPersonal();
        List<Notificacion> lista = notificaciones.findByOrderByFechaDescIdDesc(PageRequest.of(0, MAXIMO_LISTA));
        Set<Integer> leidas = lista.isEmpty() ? Set.of()
                : new HashSet<>(notificaciones.leidas(yo, lista.stream().map(Notificacion::getId).toList()));
        LocalDateTime limite = desde();
        return new BandejaDto(conteo().noLeidas(), lista.stream()
                .map(n -> new NotificacionDto(n.getId(), n.getTipo(), n.getTitulo(), n.getDetalle(), n.getEnlace(),
                        n.getFecha(), leidas.contains(n.getId()) || n.getFecha().isBefore(limite)))
                .toList());
    }

    @Transactional(readOnly = true)
    public ConteoDto conteo() {
        return new ConteoDto(notificaciones.noLeidas(usuarioActual.idPersonal(), desde()));
    }

    @Transactional
    public ConteoDto marcarLeida(Integer id) {
        notificaciones.marcarLeida(id, usuarioActual.idPersonal());
        return conteo();
    }

    @Transactional
    public ConteoDto marcarTodas() {
        notificaciones.marcarTodas(usuarioActual.idPersonal());
        return conteo();
    }

    private static LocalDateTime desde() {
        return LocalDateTime.now().minusDays(DIAS_NOVEDAD);
    }
}
