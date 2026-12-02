package pe.tisolutions.repositorio;

import org.springframework.data.jpa.repository.JpaRepository;
import pe.tisolutions.dominio.InformeMaterial;

public interface InformeMaterialRepository extends JpaRepository<InformeMaterial, Integer> {

    boolean existsByProductoId(Integer productoId);
}
