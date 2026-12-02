package pe.tisolutions.repositorio;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import pe.tisolutions.dominio.EquipoSerie;

import java.util.List;

public interface EquipoSerieRepository extends JpaRepository<EquipoSerie, Integer> {

    /** Busca una serie (sin distinguir mayúsculas) entre los equipos comprados. */
    @Query("""
            select s from EquipoSerie s join fetch s.detalle d join fetch d.orden o join fetch o.proveedor
            join fetch o.cotizacion c join fetch c.cliente
            where upper(s.serie) = upper(:serie) and o.estado = pe.tisolutions.dominio.EstadoOrdenCompra.RECIBIDA
            """)
    List<EquipoSerie> buscar(@Param("serie") String serie);

    boolean existsByProductoIdAndSerieIgnoreCase(Integer productoId, String serie);
}
