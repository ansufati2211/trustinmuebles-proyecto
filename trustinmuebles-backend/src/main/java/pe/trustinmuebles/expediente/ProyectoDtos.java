package pe.trustinmuebles.expediente;

import jakarta.validation.constraints.NotNull;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import pe.trustinmuebles.clasificacion.EvaluacionDto;
import pe.trustinmuebles.expediente.CasoDtos.DocumentoLoteDto;
import pe.trustinmuebles.expediente.CasoDtos.PredioDto;

/** v1.0 (etapa 3a): respuestas y peticiones de proyectos y lotes de proyecto. */
final class ProyectoDtos {
    private ProyectoDtos() {}

    /** De dónde sale el indicador A que se muestra con un inmueble del catálogo. */
    enum FuenteIndicadorA {
        /** El caso propio del inmueble. */
        PROPIO("Indicador A del inmueble"),
        /** La partida matriz del proyecto: el lote todavía no tiene caso propio. */
        PARTIDA_MATRIZ("Indicador A de la partida matriz del proyecto"),
        /** No hay caso propio ni partida matriz evaluada. */
        SIN_EVALUACION("Sin evaluación documental");

        private final String rotulo;

        FuenteIndicadorA(String rotulo) {
            this.rotulo = rotulo;
        }

        String rotulo() {
            return rotulo;
        }
    }

    record HitoDto(int orden, String nombre, EstadoHito estado, String estadoEtiqueta, LocalDate fecha) {}

    /**
     * Un lote del plano. {@code publicado} es la publicación vigente (marcado como publicado y con autorización); un lote
     * no publicado no muestra su precio. {@code casoCodigo} solo viene si el lote tiene un caso propio publicado: su ficha
     * es la de ese caso.
     */
    record LoteDto(String codigo, String clave, String manzana, int numero, String sufijo, BigDecimal areaM2, BigDecimal precio,
            String moneda, BigDecimal precioPorM2, EstadoComercial estadoComercial, String estadoComercialEtiqueta,
            Independizacion independizacion, String independizacionEtiqueta, String zonificacion, boolean publicado,
            String casoCodigo, String posicion) {

        /** El lote como se escribe: «10A», o «7» si no tiene letra. */
        String etiqueta() {
            return numero + (sufijo == null ? "" : sufijo);
        }
    }

    /** Indicador A que acompaña a un lote sin caso propio: el de la partida matriz, rotulado así, o «sin evaluación». */
    record IndicadorADto(FuenteIndicadorA fuente, String rotulo, String casoCodigo, EvaluacionDto evaluacion) {}

    /** Un documento del proyecto (los de su partida matriz). {@code disponible}: hay un PDF que se puede abrir. */
    record DocumentoProyectoDto(pe.trustinmuebles.clasificacion.DocumentoLote tipo, String tipoEtiqueta,
            pe.trustinmuebles.clasificacion.EstadoPlano estado, String resumen, boolean disponible) {}

    record ConteoEstados(int disponibles, int separados, int vendidos) {}

    /** Página pública del proyecto: plano, recorrido, hitos y documentos. Tanda 4: y su respaldo legal (RF48). */
    record ProyectoPublico(String codigo, String nombre, String distrito, String descripcion, String recorridoUrl,
            List<HitoDto> hitos, List<LoteDto> lotes, ConteoEstados conteo, IndicadorADto indicadorA,
            List<DocumentoProyectoDto> documentos, int inmueblesPublicados, String direccion, String mapaUrl,
            String condicionesPago, RespaldoLegalDto respaldoLegal) {}

    /** Ficha pública de un lote de proyecto sin caso propio. Tanda 4: con el respaldo legal de su proyecto (RF48). */
    record LotePublico(String codigo, String denominacion, String proyectoCodigo, String proyectoNombre,
            LoteDto lote, PredioDto predio, IndicadorADto indicadorA, String proyectoDireccion, String proyectoMapaUrl,
            RespaldoLegalDto respaldoLegal) {}

    // ------------------------------------------------------------------ v2.0 (tanda 4, RF48): respaldo legal

    /** Un documento de respaldo que subió el gestor. El sistema no lo genera: es el PDF tal como se subió. */
    record DocumentoRespaldoDto(Long id, TipoDocumentoRespaldo tipo, String tipoEtiqueta, String nombre,
            java.time.Instant cargadoEn) {}

    /**
     * Respaldo registral y legal del proyecto: solo metadatos no personales. {@code disponible} es false si no hay ningún
     * dato ni documento cargado (el portal muestra «Información registral no disponible»). Sin sesión, la partida viene
     * parcialmente oculta ({@code partidaOculta}) y los documentos se listan pero se abren con sesión
     * ({@code documentosRequierenSesion}). {@code puedeEditar} solo es true para una cuenta de coordinación del equipo.
     */
    record RespaldoLegalDto(boolean disponible, String partidaRegistral, boolean partidaOculta, String zonaRegistral,
            String habilitacionDenominacion, String habilitacionEntidad, String habilitacionResolucion,
            LocalDate habilitacionFecha, String usoAprobado, BigDecimal areaTotalHa, BigDecimal areaTotalM2,
            Integer numeroManzanas, EstadoLegal estadoLegal, String estadoLegalEtiqueta,
            List<DocumentoRespaldoDto> documentos, boolean documentosRequierenSesion, boolean puedeEditar) {}

    /**
     * Lo que edita el gestor. Un campo vacío o ausente borra el dato. {@code partidaRegistral}: 8 dígitos. Áreas positivas
     * y, si vienen las dos, coherentes (1 Ha = 10 000 m²).
     */
    record RespaldoLegalRequest(String partidaRegistral, String zonaRegistral, String habilitacionDenominacion,
            String habilitacionEntidad, String habilitacionResolucion, LocalDate habilitacionFecha, String usoAprobado,
            BigDecimal areaTotalHa, BigDecimal areaTotalM2, Integer numeroManzanas, EstadoLegal estadoLegal) {}

    /** Resumen interno de un proyecto para el equipo. */
    record ResumenProyecto(String codigo, String nombre, String distrito, String casoMatrizCodigo,
            boolean autorizacionVigente, int lotes, int publicados, ConteoEstados conteo, String direccion,
            String mapaUrl, String condicionesPago) {}

    /**
     * v1.0 (etapa 9): datos del proyecto que edita el equipo. Un campo vacío o ausente borra el dato. {@code mapaUrl}
     * debe empezar con https://; {@code condicionesPago} es texto libre de hasta 500 caracteres (sin cálculos).
     */
    record DatosProyectoRequest(String direccion, String mapaUrl, String condicionesPago) {}

    record EstadoLoteRequest(@NotNull EstadoComercial estadoComercial) {}
}
