package pe.tisolutions.repositorio;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import pe.tisolutions.dominio.EstadoOrdenCompra;
import pe.tisolutions.dominio.OrdenCompra;

import java.util.List;

public interface OrdenCompraRepository extends JpaRepository<OrdenCompra, Integer> {

    List<OrdenCompra> findByCotizacionIdOrderByIdAsc(Integer cotizacionId);

    @Query("""
            select o from OrdenCompra o join fetch o.proveedor join fetch o.cotizacion c join fetch c.cliente
            where (:estado is null or o.estado = :estado)
            order by o.id desc
            """)
    List<OrdenCompra> listar(@Param("estado") EstadoOrdenCompra estado);

    long countByEstadoIn(List<EstadoOrdenCompra> estados);
}
