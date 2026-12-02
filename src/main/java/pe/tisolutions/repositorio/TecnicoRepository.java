package pe.tisolutions.repositorio;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import pe.tisolutions.dominio.Tecnico;

import java.util.List;
import java.util.Optional;

public interface TecnicoRepository extends JpaRepository<Tecnico, Integer> {

    @Query("select t from Tecnico t left join fetch t.usuario order by t.activo desc, t.nombre")
    List<Tecnico> listar();

    List<Tecnico> findByActivoTrueOrderByNombreAsc();

    Optional<Tecnico> findByUsuarioId(Integer usuarioId);

    boolean existsByUsuarioIdAndIdNot(Integer usuarioId, Integer id);
}
