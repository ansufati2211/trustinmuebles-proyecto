package pe.trustinmuebles.interes;

import java.time.LocalDate;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import pe.trustinmuebles.interes.ReporteAsesorDtos.PanelAsesor;
import pe.trustinmuebles.interes.ReporteAsesorDtos.ReporteAsesor;
import pe.trustinmuebles.shared.EscritorCsv;

/**
 * v2.0 (tanda 3): panel visual del asesor (RF33) y reporte por asesor con su CSV para Excel (RF34). Van bajo
 * /api/v1/interesados, que SecurityConfig ya reserva al asesor y al gestor; el alcance por cuenta (RN28) lo valida el
 * servicio: un asesor común que pide {@code asesor} de otra cuenta recibe 403.
 */
@RestController
@RequestMapping("/api/v1/interesados")
class ReporteAsesorController {
    private final ReporteAsesorService servicio;

    ReporteAsesorController(ReporteAsesorService servicio) {
        this.servicio = servicio;
    }

    /** El tablero: de la cuenta que pide o, si coordina, el consolidado o el de {@code asesor}. */
    @GetMapping("/panel")
    PanelAsesor panel(@RequestParam(required = false) String asesor) {
        return servicio.panel(asesor);
    }

    /** El reporte de {@code desde} a {@code hasta} (ambos incluidos; hoy si faltan). Rango máximo: 366 días. */
    @GetMapping("/reporte")
    ReporteAsesor reporte(@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate desde,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate hasta,
            @RequestParam(required = false) String asesor) {
        return servicio.reporte(desde, hasta, asesor);
    }

    /** El mismo reporte en CSV para Excel (punto y coma, UTF-8 con BOM, escape anti-fórmula). */
    @GetMapping(value = "/reporte/exportar.csv", produces = "text/csv")
    ResponseEntity<byte[]> exportar(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate desde,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate hasta,
            @RequestParam(required = false) String asesor) {
        ReporteAsesorService.Exportado e = servicio.exportar(desde, hasta, asesor);
        return EscritorCsv.descarga(e.nombre(), e.cuerpo());
    }
}
