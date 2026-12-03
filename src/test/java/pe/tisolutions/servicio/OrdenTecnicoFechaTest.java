package pe.tisolutions.servicio;

import org.junit.jupiter.api.Test;
import pe.tisolutions.dominio.ServicioTecnico;
import pe.tisolutions.dominio.TipoServicio;
import pe.tisolutions.excepcion.ReglaNegocioException;

import java.time.LocalDate;
import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.*;

/** El técnico solo trabaja (informe, fotos, finalizar) una orden programada y desde el día de la cita. */
class OrdenTecnicoFechaTest {

    private static ServicioTecnico programadaPara(LocalDate dia) {
        ServicioTecnico s = new ServicioTecnico(null, TipoServicio.VISITA, "Revisar cámaras");
        LocalDateTime inicio = dia.atTime(9, 0);
        s.programar(null, inicio, inicio.plusHours(2), "Jr. Los Olivos 245", null);
        return s;
    }

    @Test
    void antesDelDiaProgramadoNoSePuedeFinalizar() {
        ServicioTecnico s = programadaPara(LocalDate.now().plusDays(5));
        ReglaNegocioException e = assertThrows(ReglaNegocioException.class, () -> OrdenesTecnicoService.enCurso(s, "finalizar"));
        assertTrue(e.getMessage().contains("desde ese día"), e.getMessage());
    }

    @Test
    void elDiaProgramadoOdespuesSiSePuede() {
        assertDoesNotThrow(() -> OrdenesTecnicoService.enCurso(programadaPara(LocalDate.now()), "finalizar"));
        assertDoesNotThrow(() -> OrdenesTecnicoService.enCurso(programadaPara(LocalDate.now().minusDays(1)), "finalizar"));
    }

    @Test
    void unaOrdenSinProgramarNoSeTrabaja() {
        ServicioTecnico s = new ServicioTecnico(null, TipoServicio.VISITA, "Revisar cámaras");
        assertThrows(ReglaNegocioException.class, () -> OrdenesTecnicoService.enCurso(s, "finalizar"));
    }
}
