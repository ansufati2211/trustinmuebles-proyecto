package pe.trustinmuebles.interes;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import pe.trustinmuebles.interes.ReporteAsesorDtos.FilaReporte;
import pe.trustinmuebles.interes.ReporteAsesorDtos.Resultado;

/** v2.0 (tanda 3): reglas puras del reporte por asesor (RF34): código del interesado, resultado, rango y CSV. */
class ReporteAsesorUnidadTest {

    private static SeparacionLote sep(long id, SeparacionLote.Estado estado) {
        SeparacionLote s = new SeparacionLote();
        s.setId(id);
        s.setEstado(estado);
        return s;
    }

    @Test
    @DisplayName("El código del interesado sale del id, con seis dígitos y el prefijo IN- (no INT-, que es de partidas)")
    void codigo() {
        assertThat(ReporteAsesorDtos.codigo(7L)).isEqualTo("IN-000007");
        assertThat(ReporteAsesorDtos.codigo(123456L)).isEqualTo("IN-123456");
        assertThat(ReporteAsesorDtos.codigo(1234567L)).isEqualTo("IN-1234567");
        assertThat(ReporteAsesorDtos.codigo(1L)).doesNotStartWith("INT-");
    }

    @Test
    @DisplayName("Resultado: separado, vendido, liberado, descartado sin separación o en seguimiento")
    void resultado() {
        assertThat(ReporteAsesorService.resultado(EtapaInteres.CONTACTADO, List.of())).isEqualTo(Resultado.EN_SEGUIMIENTO);
        assertThat(ReporteAsesorService.resultado(EtapaInteres.DESCARTADO, List.of())).isEqualTo(Resultado.DESCARTADO);
        assertThat(ReporteAsesorService.resultado(EtapaInteres.SEPARACION, List.of(sep(1, SeparacionLote.Estado.ACTIVA))))
                .isEqualTo(Resultado.SEPARADO);
        assertThat(ReporteAsesorService.resultado(EtapaInteres.VENTA, List.of(sep(1, SeparacionLote.Estado.VENDIDA))))
                .isEqualTo(Resultado.VENDIDO);
        // Liberada: liberado, aunque después lo hayan descartado (tuvo separación).
        assertThat(ReporteAsesorService.resultado(EtapaInteres.DESCARTADO, List.of(sep(1, SeparacionLote.Estado.LIBERADA))))
                .isEqualTo(Resultado.LIBERADO);
        // Una liberada y después otra activa: separado.
        assertThat(ReporteAsesorService.resultado(EtapaInteres.SEPARACION,
                List.of(sep(1, SeparacionLote.Estado.LIBERADA), sep(2, SeparacionLote.Estado.ACTIVA))))
                .isEqualTo(Resultado.SEPARADO);
    }

    @Test
    @DisplayName("Rango: hasta no puede ser anterior a desde ni pasar de 366 días")
    void rango() {
        LocalDate d = LocalDate.of(2026, 11, 1);
        ReporteAsesorService.validarRango(d, d);
        ReporteAsesorService.validarRango(d, d.plusDays(365));
        assertThatThrownBy(() -> ReporteAsesorService.validarRango(d, d.minusDays(1)))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> ReporteAsesorService.validarRango(d, d.plusDays(366)))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    @DisplayName("CSV del reporte: BOM, punto y coma, encabezado fijo y escape anti-fórmula de una celda que empieza con =")
    void csv() {
        byte[] b = ReporteAsesorService.csv(List.of(
                new FilaReporte("=HYPERLINK(\"x\")", "IN-000001", EtapaInteres.ACUERDO, "Acuerdo",
                        LocalDate.of(2026, 11, 28), Resultado.LIBERADO, "Liberado", 2),
                new FilaReporte("asesor-02", "IN-000002", EtapaInteres.REVISADO, "Revisado", null,
                        Resultado.EN_SEGUIMIENTO, "En seguimiento", 0)));
        assertThat(b[0]).isEqualTo((byte) 0xEF);
        assertThat(b[1]).isEqualTo((byte) 0xBB);
        assertThat(b[2]).isEqualTo((byte) 0xBF);
        String[] l = new String(b, 3, b.length - 3, StandardCharsets.UTF_8).split("\r\n");
        assertThat(l[0]).isEqualTo("Asesor;Código de interesado;Etapa actual;Fecha de última acción;Resultado;Citas realizadas");
        assertThat(l[1]).isEqualTo("\"'=HYPERLINK(\"\"x\"\")\";IN-000001;Acuerdo;2026-11-28;Liberado;2");
        assertThat(l[2]).isEqualTo("asesor-02;IN-000002;Revisado;;En seguimiento;0");
        assertThat(ReporteAsesorService.COLUMNAS_REPORTE).doesNotContain("Nombre", "Contacto", "DNI", "Teléfono");
    }
}
