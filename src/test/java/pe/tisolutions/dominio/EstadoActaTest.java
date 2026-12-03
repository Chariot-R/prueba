package pe.tisolutions.dominio;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/** Recorrido del equipo retirado: RETIRADO -> DEVUELTO, anotando qué se hizo. */
class EstadoActaTest {

    @Test
    void soloHayRetiradoYDevuelto() {
        assertArrayEquals(new EstadoActa[]{EstadoActa.RETIRADO, EstadoActa.DEVUELTO}, EstadoActa.values());
    }

    @Test
    void alDevolverQuedaLaFechaYLoQueSeHizo() {
        ActaEquipo a = new ActaEquipo(null, null, null, "Grabador NVR", null, null, "J123", "Con rayones", null,
                "No graba", true, "Comprado a SEGO");
        assertEquals(EstadoActa.RETIRADO, a.getEstado());
        a.devolver("Cambiado por garantía con SEGO; reinstalado por Pedro Gómez");
        assertEquals(EstadoActa.DEVUELTO, a.getEstado());
        assertNotNull(a.getFechaDevolucion());
        assertEquals("Cambiado por garantía con SEGO; reinstalado por Pedro Gómez", a.getObservacionDevolucion());
    }
}
