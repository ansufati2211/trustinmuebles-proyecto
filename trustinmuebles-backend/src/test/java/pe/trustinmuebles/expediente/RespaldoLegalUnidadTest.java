package pe.trustinmuebles.expediente;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;
import java.time.LocalDate;
import org.junit.jupiter.api.Test;

/** v2.0 (tanda 4, RF48): reglas puras del respaldo legal (sin Spring). */
class RespaldoLegalUnidadTest {

    @Test
    void partidaDeOchoDigitos() {
        assertThat(RespaldoLegalService.partida(null)).isNull();
        assertThat(RespaldoLegalService.partida("  ")).isNull();
        assertThat(RespaldoLegalService.partida(" 1110 8196 ")).isEqualTo("11108196");
        assertThatThrownBy(() -> RespaldoLegalService.partida("1110819")).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> RespaldoLegalService.partida("P1108196")).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void areasPositivasYCoherentes() {
        assertThat(RespaldoLegalService.area("a", null, 2)).isNull();
        assertThat(RespaldoLegalService.area("a", new BigDecimal("644917.554"), 2)).isEqualByComparingTo("644917.55");
        assertThatThrownBy(() -> RespaldoLegalService.area("a", BigDecimal.ZERO, 2)).isInstanceOf(IllegalArgumentException.class);
        // Los datos reales de referencia: 64.4918 Has y 644,917.55 m² coinciden.
        RespaldoLegalService.validarAreas(new BigDecimal("64.4918"), new BigDecimal("644917.55"));
        RespaldoLegalService.validarAreas(null, new BigDecimal("10"));
        assertThatThrownBy(() -> RespaldoLegalService.validarAreas(new BigDecimal("64.4918"), new BigDecimal("600000")))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("no coinciden");
    }

    @Test
    void manzanasYFecha() {
        assertThat(RespaldoLegalService.manzanas(148)).isEqualTo(148);
        assertThatThrownBy(() -> RespaldoLegalService.manzanas(0)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> RespaldoLegalService.manzanas(10_001)).isInstanceOf(IllegalArgumentException.class);
        assertThat(RespaldoLegalService.fecha(LocalDate.of(2025, 6, 1))).isEqualTo(LocalDate.of(2025, 6, 1));
        assertThatThrownBy(() -> RespaldoLegalService.fecha(LocalDate.now().plusYears(1)))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void tieneDatosYEtiquetas() {
        Proyecto p = new Proyecto();
        assertThat(RespaldoLegalService.tieneDatos(p)).isFalse();
        p.setNumeroManzanas(3);
        assertThat(RespaldoLegalService.tieneDatos(p)).isTrue();
        assertThat(EstadoLegal.HABILITACION_APROBADA.etiqueta()).isEqualTo("Habilitación urbana aprobada");
        assertThat(TipoDocumentoRespaldo.PARTIDA_REGISTRAL.etiqueta()).contains("partida registral");
    }
}
