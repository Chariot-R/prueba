package pe.tisolutions.servicio;

import org.junit.jupiter.api.Test;
import pe.tisolutions.dominio.EstadoCotizacion;

import static org.junit.jupiter.api.Assertions.*;
import static pe.tisolutions.dominio.EstadoCotizacion.*;

/** Cuándo el cliente puede aceptar/rechazar y cuándo puede seguir comentando. */
class RespuestaClienteTest {

    @Test
    void soloDecideSobreCotizacionesAbiertas() {
        for (EstadoCotizacion e : values()) {
            boolean esperado = e == EMITIDA || e == EN_NEGOCIACION || e == SIN_RESPUESTA;
            assertEquals(esperado, CotizacionService.esperaRespuesta(e), e.name());
        }
    }

    @Test
    void puedeComentarTambienDespuesDeAceptar() {
        assertTrue(CotizacionService.admiteComentarios(ACEPTADA));
        assertTrue(CotizacionService.admiteComentarios(EMITIDA));
        assertFalse(CotizacionService.admiteComentarios(BORRADOR));
        assertTrue(CotizacionService.admiteComentarios(REQUIERE_VISITA));
        assertFalse(CotizacionService.admiteComentarios(RECHAZADA));
        assertFalse(CotizacionService.admiteComentarios(ANULADA));
        assertFalse(CotizacionService.admiteComentarios(REEMPLAZADA));
    }

    @Test
    void elClienteNuncaVeBorradores() {
        assertFalse(PortalService.VISIBLES.contains(BORRADOR));
        assertFalse(PortalService.VISIBLES.contains(REQUIERE_VISITA));  // mientras tanto ve la visita programada
        assertFalse(PortalService.VISIBLES.contains(ANULADA));
    }
}
