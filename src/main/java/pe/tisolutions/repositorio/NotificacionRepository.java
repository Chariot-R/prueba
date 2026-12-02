package pe.tisolutions.repositorio;

import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import pe.tisolutions.dominio.Notificacion;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;

public interface NotificacionRepository extends JpaRepository<Notificacion, Integer> {

    List<Notificacion> findByOrderByFechaDescIdDesc(Pageable pageable);

    /** Cuáles de estas notificaciones ya leyó el usuario. */
    @Query(value = "SELECT notificacion_id FROM notificacion_leida WHERE usuario_id = :usuario AND notificacion_id IN :ids",
            nativeQuery = true)
    List<Integer> leidas(@Param("usuario") Integer usuarioId, @Param("ids") Collection<Integer> ids);

    @Query(value = """
            SELECT COUNT(*) FROM notificacion n
            WHERE n.fecha >= :desde
              AND NOT EXISTS (SELECT 1 FROM notificacion_leida l WHERE l.notificacion_id = n.id AND l.usuario_id = :usuario)
            """, nativeQuery = true)
    long noLeidas(@Param("usuario") Integer usuarioId, @Param("desde") LocalDateTime desde);

    @Modifying
    @Query(value = """
            INSERT INTO notificacion_leida (notificacion_id, usuario_id)
            SELECT n.id, :usuario FROM notificacion n
            WHERE n.id = :id
              AND NOT EXISTS (SELECT 1 FROM notificacion_leida l WHERE l.notificacion_id = n.id AND l.usuario_id = :usuario)
            """, nativeQuery = true)
    int marcarLeida(@Param("id") Integer id, @Param("usuario") Integer usuarioId);

    @Modifying
    @Query(value = """
            INSERT INTO notificacion_leida (notificacion_id, usuario_id)
            SELECT n.id, :usuario FROM notificacion n
            WHERE NOT EXISTS (SELECT 1 FROM notificacion_leida l WHERE l.notificacion_id = n.id AND l.usuario_id = :usuario)
            """, nativeQuery = true)
    int marcarTodas(@Param("usuario") Integer usuarioId);
}
