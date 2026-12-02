package pe.tisolutions.repositorio;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import pe.tisolutions.dominio.EstadoServicio;
import pe.tisolutions.dominio.ServicioTecnico;
import pe.tisolutions.dominio.TipoServicio;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;

public interface ServicioTecnicoRepository extends JpaRepository<ServicioTecnico, Integer> {

    boolean existsByCotizacionId(Integer cotizacionId);

    /**
     * Instalaciones TERMINADAS de cotizaciones aceptadas de este cliente que incluyen este producto
     * (la más reciente primero). Sirve para saber si un equipo retirado está en garantía.
     */
    @Query("""
            select s from ServicioTecnico s join s.cotizacion c
            where c.cliente.id = :clienteId
              and c.estado = pe.tisolutions.dominio.EstadoCotizacion.ACEPTADA
              and s.tipo = pe.tisolutions.dominio.TipoServicio.INSTALACION
              and s.estado = pe.tisolutions.dominio.EstadoServicio.FINALIZADO
              and exists (select d from DetalleCotizacion d where d.cotizacion = c and d.producto.id = :productoId)
            order by s.fechaFinReal desc
            """)
    List<ServicioTecnico> instalacionesConProducto(@Param("clienteId") Integer clienteId,
                                                   @Param("productoId") Integer productoId);

    boolean existsByCotizacionIdAndEstadoNot(Integer cotizacionId, EstadoServicio estado);

    List<ServicioTecnico> findByCotizacionIdAndTipoAndEstadoIn(Integer cotizacionId, TipoServicio tipo, Collection<EstadoServicio> estados);

    boolean existsByCotizacionIdAndTipoAndEstadoIn(Integer cotizacionId, TipoServicio tipo, Collection<EstadoServicio> estados);

    @Query("""
            select s from ServicioTecnico s
              join fetch s.cotizacion c join fetch c.cliente
              left join fetch s.tecnico
            where (:estado is null or s.estado = :estado)
              and (:tipo is null or s.tipo = :tipo)
              and (:tecnicoId is null or s.tecnico.id = :tecnicoId)
              and (:cotizacionId is null or c.id = :cotizacionId)
              and (:incluirCerrados = true or s.estado in (pe.tisolutions.dominio.EstadoServicio.PENDIENTE,
                                                          pe.tisolutions.dominio.EstadoServicio.PROGRAMADO,
                                                          pe.tisolutions.dominio.EstadoServicio.EN_PROCESO))
            order by case when s.fechaProgramada is null then 0 else 1 end, s.fechaProgramada, s.id
            """)
    List<ServicioTecnico> buscar(@Param("estado") EstadoServicio estado, @Param("tipo") TipoServicio tipo,
                                 @Param("tecnicoId") Integer tecnicoId, @Param("cotizacionId") Integer cotizacionId,
                                 @Param("incluirCerrados") boolean incluirCerrados);

    /** Servicios del técnico que se cruzan con el horario [inicio, fin) (para no asignarle dos a la vez). */
    @Query("""
            select s from ServicioTecnico s
            where s.tecnico.id = :tecnicoId
              and s.id <> :excluirId
              and s.estado in (pe.tisolutions.dominio.EstadoServicio.PROGRAMADO, pe.tisolutions.dominio.EstadoServicio.EN_PROCESO)
              and s.fechaProgramada < :fin and s.fechaEstimadaFin > :inicio
            order by s.fechaProgramada
            """)
    List<ServicioTecnico> cruces(@Param("tecnicoId") Integer tecnicoId, @Param("excluirId") Integer excluirId,
                                 @Param("inicio") LocalDateTime inicio, @Param("fin") LocalDateTime fin);

    @Query("""
            select s from ServicioTecnico s join fetch s.cotizacion c join fetch c.cliente
            where s.tecnico.id = :tecnicoId and s.estado <> pe.tisolutions.dominio.EstadoServicio.ANULADO
            order by case when s.estado = pe.tisolutions.dominio.EstadoServicio.FINALIZADO then 1 else 0 end,
                     s.fechaProgramada
            """)
    List<ServicioTecnico> deTecnico(@Param("tecnicoId") Integer tecnicoId);

    /** Visitas e instalaciones de varias cotizaciones (seguimiento que ve el cliente). */
    @Query("""
            select s from ServicioTecnico s join fetch s.cotizacion c left join fetch s.tecnico
            where c.id in :ids
            order by s.fechaCreacion, s.id
            """)
    List<ServicioTecnico> deCotizaciones(@Param("ids") Collection<Integer> ids);
}
