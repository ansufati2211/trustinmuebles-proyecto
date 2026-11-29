package pe.trustinmuebles.interes;

import java.time.LocalDate;
import java.util.List;
import pe.trustinmuebles.interes.InteresDtos.EtapaEmbudo;

/**
 * v2.0 (tanda 3): respuestas del panel visual del asesor (RF33) y del reporte por asesor (RF34). Sin datos personales: el
 * interesado va por su código ({@code IN-000123}), nunca por nombre, DNI, teléfono ni correo; el asesor, por su cuenta.
 */
final class ReporteAsesorDtos {
    private ReporteAsesorDtos() {}

    /** Prefijo del código del interesado. No es «INT-», que ya usan las partidas internas de cartera. */
    static final String PREFIJO_CODIGO = "IN-";

    /** El código del interesado, derivado de su id: {@code IN-000123}. */
    static String codigo(Long id) {
        return PREFIJO_CODIGO + String.format("%06d", id);
    }

    /**
     * Alcance pedido (RN28): la cuenta que pide, si coordina, el asesor filtrado (null: consolidado de todos, solo para
     * coordinación) y las cuentas que puede elegir en el filtro (vacía para un asesor común).
     */
    record AlcanceReporte(String cuenta, boolean veTodo, String asesor, List<String> asesores) {}

    /**
     * RF33: el tablero. Interesados asignados, citas de hoy y de los próximos siete días (hoy incluido), embudo por las
     * nueve etapas, lotes separados y vendidos de sus interesados y seguimientos con próxima acción para hoy o antes.
     * {@code sinAsignar} solo se informa en el consolidado de coordinación (null en los demás).
     */
    record PanelAsesor(AlcanceReporte alcance, LocalDate hoy, long interesadosAsignados, Long sinAsignar, long citasHoy,
            long citasSemana, List<EtapaEmbudo> embudo, long lotesSeparados, long lotesVendidos,
            long seguimientosPendientes, long seguimientosVencidos) {}

    /** Resultado del interesado al cierre del reporte. */
    enum Resultado {
        EN_SEGUIMIENTO("En seguimiento"), SEPARADO("Separado"), VENDIDO("Vendido"), LIBERADO("Liberado"),
        DESCARTADO("Descartado");

        final String etiqueta;

        Resultado(String etiqueta) {
            this.etiqueta = etiqueta;
        }
    }

    /** Una fila del reporte: un interesado atendido en el rango. */
    record FilaReporte(String asesor, String codigo, EtapaInteres etapa, String etapaEtiqueta, LocalDate ultimaAccion,
            Resultado resultado, String resultadoEtiqueta, long citasRealizadas) {}

    /** Totales de un asesor en el rango. */
    record TotalAsesor(String asesor, long atendidos, long citasRealizadas, long separados, long vendidos,
            long liberados, long descartados) {}

    /** RF34: el reporte del rango, con sus filas, los totales por asesor y el total general. */
    record ReporteAsesor(AlcanceReporte alcance, LocalDate desde, LocalDate hasta, List<FilaReporte> filas,
            List<TotalAsesor> porAsesor, long atendidos, long citasRealizadas) {}
}
