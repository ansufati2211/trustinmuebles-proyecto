package pe.trustinmuebles.expediente;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

interface DocumentoRespaldoRepository extends JpaRepository<DocumentoRespaldo, Long> {
    @Query("select d from DocumentoRespaldo d where d.proyecto.codigo = ?1 order by d.cargadoEn asc, d.id asc")
    List<DocumentoRespaldo> findDelProyecto(String codigo);

    @Query("select d from DocumentoRespaldo d where d.proyecto.codigo = ?1 and d.id = ?2")
    Optional<DocumentoRespaldo> findDelProyecto(String codigo, Long id);

    @Query("select count(d) from DocumentoRespaldo d where d.proyecto.codigo = ?1")
    long contarDelProyecto(String codigo);
}
