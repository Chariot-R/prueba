package pe.tisolutions.web.api;

import org.springframework.web.bind.annotation.*;
import pe.tisolutions.dto.CompraDtos.*;
import pe.tisolutions.servicio.OrdenCompraService;

import java.util.List;

/** Órdenes de compra al proveedor (Ventas y Administrador). */
@RestController
@RequestMapping("/api/intranet/compras")
public class ComprasController {

    private final OrdenCompraService compras;

    public ComprasController(OrdenCompraService compras) {
        this.compras = compras;
    }

    @GetMapping
    public List<OrdenFila> listar(@RequestParam(required = false) String estado,
                                  @RequestParam(required = false) Integer cotizacionId) {
        return compras.listar(estado, cotizacionId);
    }

    @GetMapping("/{id}")
    public OrdenDto ver(@PathVariable Integer id) {
        return compras.ver(id);
    }

    @PostMapping("/{id}/recibida")
    public OrdenDto recibida(@PathVariable Integer id, @RequestBody RecepcionRequest req) {
        return compras.recibir(id, req);
    }
}
