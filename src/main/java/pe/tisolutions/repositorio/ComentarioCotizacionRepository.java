package pe.tisolutions.repositorio;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import pe.tisolutions.dominio.ComentarioCotizacion;

import java.util.List;

public interface ComentarioCotizacionRepository extends JpaRepository<ComentarioCotizacion, Integer> {

    /** Conversación completa de una cotización, juntando todas sus versiones (mismo código). */
    @Query("""
            select m from ComentarioCotizacion m join fetch m.cotizacion c
            where c.codigo = :codigo
            order by m.fecha, m.id
            """)
    List<ComentarioCotizacion> deCodigo(@Param("codigo") String codigo);
}
