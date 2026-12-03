package pe.tisolutions.repositorio;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import pe.tisolutions.dominio.PrecioHistorial;

import java.util.List;

public interface PrecioHistorialRepository extends JpaRepository<PrecioHistorial, Integer> {

    List<PrecioHistorial> findTop30ByProductoIdOrderByFechaDescIdDesc(Integer productoId);

    @Modifying
    @Query("delete from PrecioHistorial h where h.producto.id = :productoId")
    void borrarDeProducto(@Param("productoId") Integer productoId);
}
