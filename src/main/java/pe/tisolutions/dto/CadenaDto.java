package pe.tisolutions.dto;

import java.util.List;

/**
 * Cadena de documentos de una cotización: la solicitud que la originó, sus versiones, sus órdenes de
 * servicio (OS), sus órdenes de compra (OC) y las actas de equipo (AR). Cada código tiene su propio
 * correlativo; lo que los une es la cotización.
 */
public record CadenaDto(Eslabon solicitud, List<Eslabon> cotizaciones, List<Eslabon> servicios,
                        List<Eslabon> compras, List<Eslabon> actas) {

    /** cerrado: anulado, reemplazado o rechazado (se muestra tachado o atenuado). */
    public record Eslabon(Integer id, String codigo, String detalle, String estado, boolean cerrado) {
    }
}
