package pe.tisolutions.dto;

import java.time.LocalDateTime;
import java.util.List;

/** Objetos JSON de las notificaciones de la intranet. */
public final class NotificacionDtos {

    private NotificacionDtos() {
    }

    public record NotificacionDto(Integer id, String tipo, String titulo, String detalle, String enlace,
                                  LocalDateTime fecha, boolean leida) {
    }

    public record BandejaDto(long noLeidas, List<NotificacionDto> lista) {
    }

    public record ConteoDto(long noLeidas) {
    }
}
