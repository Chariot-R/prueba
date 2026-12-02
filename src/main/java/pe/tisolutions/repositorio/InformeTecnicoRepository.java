package pe.tisolutions.repositorio;

import org.springframework.data.jpa.repository.JpaRepository;
import pe.tisolutions.dominio.InformeTecnico;

import java.util.Optional;

public interface InformeTecnicoRepository extends JpaRepository<InformeTecnico, Integer> {

    Optional<InformeTecnico> findByServicioId(Integer servicioId);
}
