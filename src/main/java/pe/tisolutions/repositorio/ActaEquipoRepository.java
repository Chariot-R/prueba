package pe.tisolutions.repositorio;

import org.springframework.data.jpa.repository.JpaRepository;
import pe.tisolutions.dominio.ActaEquipo;

public interface ActaEquipoRepository extends JpaRepository<ActaEquipo, Integer> {

    long countByServicioId(Integer servicioId);
}
