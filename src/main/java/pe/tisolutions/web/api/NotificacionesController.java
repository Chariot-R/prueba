package pe.tisolutions.web.api;

import org.springframework.web.bind.annotation.*;
import pe.tisolutions.dto.NotificacionDtos.*;
import pe.tisolutions.servicio.NotificacionService;

/** Notificaciones de la intranet (Ventas y Administrador). */
@RestController
@RequestMapping("/api/intranet/notificaciones")
public class NotificacionesController {

    private final NotificacionService avisos;

    public NotificacionesController(NotificacionService avisos) {
        this.avisos = avisos;
    }

    @GetMapping
    public BandejaDto bandeja() {
        return avisos.bandeja();
    }

    /** Solo el número de no leídas (la campana lo consulta cada cierto tiempo). */
    @GetMapping("/conteo")
    public ConteoDto conteo() {
        return avisos.conteo();
    }

    @PostMapping("/{id}/leida")
    public ConteoDto leida(@PathVariable Integer id) {
        return avisos.marcarLeida(id);
    }

    @PostMapping("/leer-todas")
    public ConteoDto leerTodas() {
        return avisos.marcarTodas();
    }
}
