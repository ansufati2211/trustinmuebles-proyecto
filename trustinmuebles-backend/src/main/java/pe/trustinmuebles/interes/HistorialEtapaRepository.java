package pe.trustinmuebles.interes;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

interface HistorialEtapaRepository extends JpaRepository<HistorialEtapa, Long> {
    List<HistorialEtapa> findByInteresIdOrderByIdAsc(Long interesId);

    /** v2.0 (tanda 3): cambios de etapa en el intervalo [desde, hasta), para el reporte por asesor (RF34). */
    List<HistorialEtapa> findByRegistradoEnGreaterThanEqualAndRegistradoEnLessThan(java.time.Instant desde,
            java.time.Instant hasta);
}
