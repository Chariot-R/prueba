package pe.tisolutions.repositorio;

import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import pe.tisolutions.dominio.Producto;

import java.util.Collection;
import java.util.List;

public interface ProductoRepository extends JpaRepository<Producto, Integer> {

    /**
     * Búsqueda sin distinguir mayúsculas NI tildes: "camara" encuentra "Cámara".
     * (La base usa Modern_Spanish_CI_AS, que sí distingue tildes; por eso el COLLATE ..._AI.)
     */
    @Query(value = """
            SELECT p.* FROM producto p JOIN proveedor pr ON pr.id = p.proveedor_id
            WHERE p.activo = 1 AND pr.activo = 1
              AND (p.nombre COLLATE Latin1_General_CI_AI LIKE '%' + :q + '%' COLLATE Latin1_General_CI_AI
                   OR pr.nombre COLLATE Latin1_General_CI_AI LIKE '%' + :q + '%' COLLATE Latin1_General_CI_AI
                   OR p.marca  COLLATE Latin1_General_CI_AI LIKE '%' + :q + '%' COLLATE Latin1_General_CI_AI
                   OR p.modelo COLLATE Latin1_General_CI_AI LIKE '%' + :q + '%' COLLATE Latin1_General_CI_AI)
            ORDER BY p.nombre
            """, nativeQuery = true)
    List<Producto> buscarActivos(@Param("q") String q, Pageable pageable);

    @Query("select p from Producto p join fetch p.proveedor where p.id in :ids")
    List<Producto> buscarPorIds(@Param("ids") Collection<Integer> ids);

    /** Catálogo completo para la pantalla de gestión (también sin distinguir tildes). */
    @Query(value = """
            SELECT p.* FROM producto p JOIN proveedor pr ON pr.id = p.proveedor_id
            WHERE (:incluirInactivos = 1 OR p.activo = 1)
              AND (:categoria IS NULL OR p.categoria = :categoria)
              AND (:proveedorId IS NULL OR p.proveedor_id = :proveedorId)
              AND (:texto IS NULL
                   OR p.nombre COLLATE Latin1_General_CI_AI LIKE '%' + :texto + '%' COLLATE Latin1_General_CI_AI
                   OR p.marca  COLLATE Latin1_General_CI_AI LIKE '%' + :texto + '%' COLLATE Latin1_General_CI_AI
                   OR p.modelo COLLATE Latin1_General_CI_AI LIKE '%' + :texto + '%' COLLATE Latin1_General_CI_AI)
            ORDER BY p.categoria, p.nombre
            """, nativeQuery = true)
    List<Producto> catalogo(@Param("texto") String texto, @Param("categoria") String categoria,
                            @Param("proveedorId") Integer proveedorId, @Param("incluirInactivos") int incluirInactivos);

    boolean existsByNombreIgnoreCaseAndProveedorIdAndIdNot(String nombre, Integer proveedorId, Integer id);
}
