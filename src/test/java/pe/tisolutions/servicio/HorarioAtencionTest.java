package pe.tisolutions.servicio;

import org.junit.jupiter.api.Test;

import java.time.DayOfWeek;
import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.*;

/** Lunes a viernes 08:00-18:00, sábado 08:00-13:00, domingo cerrado, 2 horas de anticipación. */
class HorarioAtencionTest {

    private final HorarioAtencion h = new HorarioAtencion("08:00-18:00", "08:00-13:00", "", 120);
    // Lunes 10/11/2026 a las 07:00
    private final LocalDateTime ahora = LocalDateTime.of(2026, 11, 10, 7, 0);

    @Test
    void dentroDelHorario() {
        assertTrue(h.validar(LocalDateTime.of(2026, 11, 11, 9, 0), LocalDateTime.of(2026, 11, 11, 12, 0), ahora).isEmpty());
        // Sábado por la mañana
        assertTrue(h.validar(LocalDateTime.of(2026, 11, 14, 9, 0), LocalDateTime.of(2026, 11, 14, 13, 0), ahora).isEmpty());
    }

    @Test
    void sabadoSoloHastaMediodia() {
        var e = h.validar(LocalDateTime.of(2026, 11, 14, 15, 0), LocalDateTime.of(2026, 11, 14, 17, 0), ahora);
        assertEquals(2, e.size());
        assertTrue(e.get(0).mensaje().contains("sábado"));
        assertFalse(h.atiendeTarde(DayOfWeek.SATURDAY));
        assertTrue(h.atiendeTarde(DayOfWeek.MONDAY));
    }

    @Test
    void domingoNoSeAtiende() {
        var e = h.validar(LocalDateTime.of(2026, 11, 15, 9, 0), LocalDateTime.of(2026, 11, 15, 11, 0), ahora);
        assertFalse(e.isEmpty());
        assertNull(h.de(DayOfWeek.SUNDAY));
    }

    @Test
    void mismoDiaConAnticipacion() {
        // Hoy a las 08:30: menos de 2 horas desde las 07:00 -> no
        assertFalse(h.validar(LocalDateTime.of(2026, 11, 10, 8, 30), LocalDateTime.of(2026, 11, 10, 10, 0), ahora).isEmpty());
        // Hoy a las 10:00: sí
        assertTrue(h.validar(LocalDateTime.of(2026, 11, 10, 10, 0), LocalDateTime.of(2026, 11, 10, 12, 0), ahora).isEmpty());
    }

    @Test
    void finDespuesDelCierre() {
        var e = h.validar(LocalDateTime.of(2026, 11, 11, 16, 0), LocalDateTime.of(2026, 11, 11, 19, 0), ahora);
        assertEquals(1, e.size());
        assertEquals("fin", e.get(0).campo());
    }
}
