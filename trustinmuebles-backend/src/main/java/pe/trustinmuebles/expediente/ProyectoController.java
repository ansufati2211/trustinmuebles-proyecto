package pe.trustinmuebles.expediente;

import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import pe.trustinmuebles.expediente.CargaLotesDtos.HistorialLoteDto;
import pe.trustinmuebles.expediente.CargaLotesDtos.ResultadoCarga;
import pe.trustinmuebles.expediente.CargaLotesDtos.VistaPreviaCarga;
import pe.trustinmuebles.expediente.ProyectoDtos.DatosProyectoRequest;
import pe.trustinmuebles.expediente.ProyectoDtos.EstadoLoteRequest;
import pe.trustinmuebles.expediente.ProyectoDtos.LoteDto;
import pe.trustinmuebles.expediente.ProyectoDtos.ResumenProyecto;

/**
 * v1.0 (etapa 3a): proyectos para el equipo de la inmobiliaria. Leer: revisor, gestor y asesor; publicar, retirar o
 * cambiar el estado comercial de un lote: gestor y asesor (SecurityConfig). Nada de esto cambia el indicador A.
 */
@RestController
@RequestMapping("/api/v1/proyectos")
class ProyectoController {
    private final ProyectoService servicio;
    private final CargaLotesService carga;
    private final RespaldoLegalService respaldo;

    ProyectoController(ProyectoService servicio, CargaLotesService carga, RespaldoLegalService respaldo) {
        this.servicio = servicio;
        this.carga = carga;
        this.respaldo = respaldo;
    }

    @GetMapping
    List<ResumenProyecto> listar() {
        return servicio.listar();
    }

    @PostMapping("/{codigo}/lotes/{lote}/publicacion")
    LoteDto publicar(@PathVariable String codigo, @PathVariable String lote) {
        return servicio.publicar(codigo, lote);
    }

    @DeleteMapping("/{codigo}/lotes/{lote}/publicacion")
    LoteDto retirar(@PathVariable String codigo, @PathVariable String lote) {
        return servicio.retirar(codigo, lote);
    }

    @PutMapping("/{codigo}/lotes/{lote}/estado-comercial")
    LoteDto estado(@PathVariable String codigo, @PathVariable String lote, @Valid @RequestBody EstadoLoteRequest req) {
        return servicio.cambiarEstado(codigo, lote, req.estadoComercial());
    }

    // ------------------------------------------------------------------ carga masiva de lotes (etapa 3b)

    /** Plantilla del CSV: el encabezado y una fila de ejemplo. Solo gestor y asesor. */
    @GetMapping(value = "/{codigo}/lotes/plantilla.csv", produces = "text/csv")
    ResponseEntity<byte[]> plantilla(@PathVariable String codigo) {
        return ResponseEntity.ok().contentType(MediaType.parseMediaType("text/csv; charset=UTF-8"))
                .header("Content-Disposition", "attachment; filename=\"plantilla-lotes.csv\"")
                .header("X-Content-Type-Options", "nosniff").cacheControl(CacheControl.noStore())
                .body(CargaLotesService.PLANTILLA.getBytes(java.nio.charset.StandardCharsets.UTF_8));
    }

    /**
     * v1.0 (etapa 9): los lotes del proyecto en CSV para Excel, con las columnas de la carga (sirve de plantilla de ida y
     * vuelta). Solo gestor y asesor (SecurityConfig).
     */
    @GetMapping(value = "/{codigo}/lotes/exportar.csv", produces = "text/csv")
    ResponseEntity<byte[]> exportar(@PathVariable String codigo) {
        byte[] csv = carga.exportar(codigo);
        return pe.trustinmuebles.shared.EscritorCsv.descarga(
                "lotes-" + codigo + "-" + java.time.LocalDate.now(java.time.ZoneId.of("America/Lima")) + ".csv", csv);
    }

    // ------------------------------------------------------------------ datos del proyecto (etapa 9)

    /** Dirección, enlace de mapa y condiciones de pago. Vacío borra el dato. Gestor y asesor (SecurityConfig). */
    @PutMapping("/{codigo}/datos")
    ResumenProyecto datos(@PathVariable String codigo, @RequestBody DatosProyectoRequest req) {
        return servicio.actualizarDatos(codigo, req);
    }

    // ------------------------------------------------------------------ respaldo legal (v2.0, tanda 4, RF48)

    /** Datos registrales y documentos de respaldo, con la partida completa. Revisor, gestor y asesor (solo lectura). */
    @GetMapping("/{codigo}/respaldo-legal")
    ProyectoDtos.RespaldoLegalDto respaldoLegal(@PathVariable String codigo) {
        return respaldo.delEquipo(codigo);
    }

    /** Guarda los datos registrales (solo metadatos no personales). Solo gestor o coordinación; el resto, 403. */
    @PutMapping("/{codigo}/respaldo-legal")
    ProyectoDtos.RespaldoLegalDto guardarRespaldoLegal(@PathVariable String codigo,
            @RequestBody ProyectoDtos.RespaldoLegalRequest req) {
        return respaldo.actualizar(codigo, req);
    }

    /** Sube un PDF de respaldo (certificado literal, resolución de habilitación u otro). Solo gestor o coordinación. */
    @PostMapping(value = "/{codigo}/respaldo-legal/documentos", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    ProyectoDtos.RespaldoLegalDto subirRespaldo(@PathVariable String codigo, @RequestParam("tipo") TipoDocumentoRespaldo tipo,
            @RequestParam(value = "nombre", required = false) String nombre,
            @RequestParam("archivo") MultipartFile archivo) {
        return respaldo.subir(codigo, tipo, nombre, archivo);
    }

    /** Elimina un documento de respaldo y su archivo. Solo gestor o coordinación. */
    @DeleteMapping("/{codigo}/respaldo-legal/documentos/{id}")
    ProyectoDtos.RespaldoLegalDto eliminarRespaldo(@PathVariable String codigo, @PathVariable Long id) {
        return respaldo.eliminar(codigo, id);
    }

    /**
     * El PDF de respaldo tal como se subió. Cualquier cuenta con sesión (SecurityConfig); el comprador, solo de un
     * proyecto que se ve en el portal. Sin sesión, 401: el documento puede traer datos de los titulares.
     */
    @GetMapping("/{codigo}/respaldo-legal/documentos/{id}")
    ResponseEntity<byte[]> documentoRespaldo(@PathVariable String codigo, @PathVariable Long id) {
        ExpedienteService.DocumentoPlano d = servicio.documentoRespaldo(codigo, id);
        return ResponseEntity.ok().contentType(MediaType.APPLICATION_PDF)
                .header("X-Content-Type-Options", "nosniff")
                .header("Content-Security-Policy", "default-src 'none'; sandbox")
                .header("X-Robots-Tag", "noindex")
                .header("Content-Disposition", "inline; filename=\"" + d.nombre() + "\"")
                .cacheControl(CacheControl.noStore()).body(d.datos());
    }

    /** Revisa el archivo sin guardar nada: qué se crearía o cambiaría y los errores de cada fila. */
    @PostMapping(value = "/{codigo}/lotes/carga/vista-previa", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    VistaPreviaCarga vistaPrevia(@PathVariable String codigo, @RequestParam("archivo") MultipartFile archivo)
            throws java.io.IOException {
        return carga.vistaPrevia(codigo, archivo.getBytes());
    }

    /** Confirma la carga: todo o nada. Si el archivo tiene algún error, 422 y no se guarda nada. */
    @PostMapping(value = "/{codigo}/lotes/carga", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    ResultadoCarga confirmar(@PathVariable String codigo, @RequestParam("archivo") MultipartFile archivo)
            throws java.io.IOException {
        return carga.confirmar(codigo, archivo.getBytes());
    }

    /** Historial de los cambios hechos a un lote por carga masiva. */
    @GetMapping("/{codigo}/lotes/{lote}/historial")
    List<HistorialLoteDto> historial(@PathVariable String codigo, @PathVariable String lote) {
        return carga.historial(codigo, lote);
    }
}
