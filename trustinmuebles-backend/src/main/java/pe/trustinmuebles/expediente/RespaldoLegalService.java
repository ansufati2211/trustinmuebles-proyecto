package pe.trustinmuebles.expediente;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;
import pe.trustinmuebles.almacenamiento.AlmacenamientoService;
import pe.trustinmuebles.almacenamiento.ArchivoContenido;
import pe.trustinmuebles.almacenamiento.DocumentosPdf;
import pe.trustinmuebles.almacenamiento.PdfPreparado;
import pe.trustinmuebles.expediente.ProyectoDtos.DocumentoRespaldoDto;
import pe.trustinmuebles.expediente.ProyectoDtos.RespaldoLegalDto;
import pe.trustinmuebles.expediente.ProyectoDtos.RespaldoLegalRequest;
import pe.trustinmuebles.identidad.Coordinacion;
import pe.trustinmuebles.identidad.Rol;
import pe.trustinmuebles.identidad.UsuarioActual;
import pe.trustinmuebles.shared.NoEncontradoException;
import pe.trustinmuebles.shared.ReglaNegocioException;

/**
 * v2.0 (tanda 4, RF48): respaldo registral y legal del proyecto. Guarda solo metadatos no personales (partida, zona
 * registral, habilitación urbana, uso, área, manzanas y estado legal) y los PDF de respaldo que sube el gestor, cifrados
 * en el módulo de almacenamiento. El sistema nunca genera estos documentos ni emula a SUNARP o a la municipalidad.
 *
 * <p>Crear, editar, subir o eliminar: solo una cuenta de coordinación (rol GESTOR o un asesor de
 * {@code app.asesores.coordinadores}); cualquier otra cuenta recibe 403, validado aquí, en el servidor. Nada de esto
 * interviene en el motor de reglas ni en el indicador A.
 */
@Service
@Transactional
class RespaldoLegalService {
    static final int MAX_ZONA = 80;
    static final int MAX_DENOMINACION = 150;
    static final int MAX_ENTIDAD = 150;
    static final int MAX_RESOLUCION = 120;
    static final int MAX_USO = 120;
    static final int MAX_NOMBRE_DOCUMENTO = 150;
    static final int MAX_MANZANAS = 10_000;
    static final int MAX_DOCUMENTOS = 20;
    /** Diferencia relativa que se tolera entre el área en hectáreas y en m² (por redondeo de los documentos). */
    static final BigDecimal TOLERANCIA_AREA = new BigDecimal("0.005");
    static final BigDecimal M2_POR_HA = BigDecimal.valueOf(10_000);

    private final ProyectoRepository proyectos;
    private final DocumentoRespaldoRepository documentos;
    private final AlmacenamientoService almacenamiento;
    private final DocumentosPdf documentosPdf;
    private final Coordinacion coordinacion;

    RespaldoLegalService(ProyectoRepository proyectos, DocumentoRespaldoRepository documentos,
            AlmacenamientoService almacenamiento, DocumentosPdf documentosPdf, Coordinacion coordinacion) {
        this.proyectos = proyectos;
        this.documentos = documentos;
        this.almacenamiento = almacenamiento;
        this.documentosPdf = documentosPdf;
        this.coordinacion = coordinacion;
    }

    // ------------------------------------------------------------------ lectura

    /** Vista del equipo (revisor, gestor, asesor): partida completa y si la cuenta puede editar. */
    @Transactional(readOnly = true)
    RespaldoLegalDto delEquipo(String codigo) {
        Proyecto p = buscar(codigo);
        return dto(p, false, false, puedeEditar());
    }

    /**
     * Vista del portal: sin sesión, la partida parcialmente oculta (como en el resto del portal) y los documentos listados
     * pero que se abren con sesión.
     */
    @Transactional(readOnly = true)
    RespaldoLegalDto publico(Proyecto p) {
        boolean sesion = UsuarioActual.haySesion();
        return dto(p, !sesion, !sesion, false);
    }

    private RespaldoLegalDto dto(Proyecto p, boolean ocultarPartida, boolean requiereSesion, boolean puedeEditar) {
        List<DocumentoRespaldoDto> docs = documentos.findDelProyecto(p.getCodigo()).stream()
                .map(RespaldoLegalService::documento).toList();
        boolean disponible = tieneDatos(p) || !docs.isEmpty();
        String partida = p.getPartidaRegistral();
        boolean oculta = ocultarPartida && partida != null;
        return new RespaldoLegalDto(disponible, oculta ? ExpedienteService.partidaOculta(partida) : partida, oculta,
                p.getZonaRegistral(), p.getHabilitacionDenominacion(), p.getHabilitacionEntidad(),
                p.getHabilitacionResolucion(), p.getHabilitacionFecha(), p.getUsoAprobado(), p.getAreaTotalHa(),
                p.getAreaTotalM2(), p.getNumeroManzanas(), p.getEstadoLegal(),
                p.getEstadoLegal() == null ? null : p.getEstadoLegal().etiqueta(), docs, requiereSesion, puedeEditar);
    }

    static boolean tieneDatos(Proyecto p) {
        return p.getPartidaRegistral() != null || p.getZonaRegistral() != null || p.getHabilitacionDenominacion() != null
                || p.getHabilitacionEntidad() != null || p.getHabilitacionResolucion() != null
                || p.getHabilitacionFecha() != null || p.getUsoAprobado() != null || p.getAreaTotalHa() != null
                || p.getAreaTotalM2() != null || p.getNumeroManzanas() != null || p.getEstadoLegal() != null;
    }

    private static DocumentoRespaldoDto documento(DocumentoRespaldo d) {
        return new DocumentoRespaldoDto(d.getId(), d.getTipo(), d.getTipo().etiqueta(), d.getNombre(), d.getCargadoEn());
    }

    /** El PDF de un documento de respaldo, tal como se subió. Quién puede abrirlo lo decide ProyectoService. */
    @Transactional(readOnly = true)
    ExpedienteService.DocumentoPlano contenido(String codigo, Long id) {
        DocumentoRespaldo d = documentos.findDelProyecto(codigo, id)
                .orElseThrow(() -> new NoEncontradoException("Documento de respaldo", String.valueOf(id)));
        ArchivoContenido a = almacenamiento.leer(d.getArchivoId());
        return new ExpedienteService.DocumentoPlano(a.datos(), nombreArchivo(codigo, d));
    }

    static String nombreArchivo(String codigo, DocumentoRespaldo d) {
        return codigo + "-respaldo-" + d.getTipo().name().toLowerCase(java.util.Locale.ROOT).replace('_', '-') + "-"
                + d.getId() + ".pdf";
    }

    // ------------------------------------------------------------------ escritura (solo coordinación)

    /** Guarda los datos registrales. Un campo vacío o ausente borra el dato. */
    RespaldoLegalDto actualizar(String codigo, RespaldoLegalRequest req) {
        exigirCoordinacion();
        Proyecto p = buscar(codigo);
        if (req == null) throw new IllegalArgumentException("El cuerpo debe ser un objeto JSON");
        p.setPartidaRegistral(partida(req.partidaRegistral()));
        p.setZonaRegistral(ProyectoService.texto("zonaRegistral", req.zonaRegistral(), MAX_ZONA));
        p.setHabilitacionDenominacion(
                ProyectoService.texto("habilitacionDenominacion", req.habilitacionDenominacion(), MAX_DENOMINACION));
        p.setHabilitacionEntidad(ProyectoService.texto("habilitacionEntidad", req.habilitacionEntidad(), MAX_ENTIDAD));
        p.setHabilitacionResolucion(
                ProyectoService.texto("habilitacionResolucion", req.habilitacionResolucion(), MAX_RESOLUCION));
        p.setHabilitacionFecha(fecha(req.habilitacionFecha()));
        p.setUsoAprobado(ProyectoService.texto("usoAprobado", req.usoAprobado(), MAX_USO));
        BigDecimal ha = area("areaTotalHa", req.areaTotalHa(), 4);
        BigDecimal m2 = area("areaTotalM2", req.areaTotalM2(), 2);
        validarAreas(ha, m2);
        p.setAreaTotalHa(ha);
        p.setAreaTotalM2(m2);
        p.setNumeroManzanas(manzanas(req.numeroManzanas()));
        p.setEstadoLegal(req.estadoLegal());
        proyectos.saveAndFlush(p);
        return dto(p, false, false, true);
    }

    /** Sube un PDF de respaldo (solo PDF; el módulo de almacenamiento lo valida, optimiza si pesa y lo cifra). */
    RespaldoLegalDto subir(String codigo, TipoDocumentoRespaldo tipo, String nombre, MultipartFile archivo) {
        exigirCoordinacion();
        Proyecto p = buscar(codigo);
        if (tipo == null) throw new IllegalArgumentException("tipo: es obligatorio");
        if (archivo == null || archivo.isEmpty()) throw new IllegalArgumentException("archivo: es obligatorio");
        if (documentos.contarDelProyecto(codigo) >= MAX_DOCUMENTOS) {
            throw new ReglaNegocioException("El proyecto ya tiene " + MAX_DOCUMENTOS
                    + " documentos de respaldo: elimina alguno antes de subir otro");
        }
        String n = ProyectoService.texto("nombre", nombre, MAX_NOMBRE_DOCUMENTO);
        PdfPreparado pdf = documentosPdf.preparar(archivo);
        String cuenta = UsuarioActual.actual().codigoCuenta();
        var guardado = almacenamiento.guardarDocumento(
                codigo + "-respaldo-" + tipo.name().toLowerCase(java.util.Locale.ROOT) + ".pdf", pdf, cuenta);
        DocumentoRespaldo d = new DocumentoRespaldo();
        d.setProyecto(p);
        d.setTipo(tipo);
        d.setNombre(n == null ? tipo.etiqueta() : n);
        d.setArchivoId(guardado.id());
        d.setSubidoPor(cuenta);
        documentos.saveAndFlush(d);
        return dto(p, false, false, true);
    }

    /** Elimina un documento de respaldo y su archivo. */
    RespaldoLegalDto eliminar(String codigo, Long id) {
        exigirCoordinacion();
        Proyecto p = buscar(codigo);
        DocumentoRespaldo d = documentos.findDelProyecto(codigo, id)
                .orElseThrow(() -> new NoEncontradoException("Documento de respaldo", String.valueOf(id)));
        String archivo = d.getArchivoId();
        documentos.delete(d);
        documentos.flush();
        almacenamiento.eliminar(archivo);
        return dto(p, false, false, true);
    }

    // ------------------------------------------------------------------ reglas

    boolean puedeEditar() {
        return UsuarioActual.haySesion() && coordinacion.esCoordinador(UsuarioActual.actual());
    }

    /** RN: solo el gestor (y la coordinación) carga el respaldo legal; el asesor común, el revisor y el comprador leen. */
    private void exigirCoordinacion() {
        UsuarioActual u = UsuarioActual.actual();
        if (!coordinacion.esCoordinador(u)) {
            throw new AccessDeniedException("Solo el gestor o la coordinación cargan el respaldo legal del proyecto");
        }
    }

    /** Cuenta del equipo de la inmobiliaria (puede abrir los documentos de cualquier proyecto). */
    static boolean esEquipo(UsuarioActual u) {
        return u.rol() == Rol.GESTOR || u.rol() == Rol.ASESOR || u.rol() == Rol.REVISOR;
    }

    private Proyecto buscar(String codigo) {
        return proyectos.findByCodigo(codigo).orElseThrow(() -> new NoEncontradoException("Proyecto", codigo));
    }

    /** Partida registral: vacía → null; si no, exactamente 8 dígitos (se ignoran espacios). */
    static String partida(String valor) {
        if (valor == null) return null;
        String t = valor.replaceAll("\\s+", "");
        if (t.isEmpty()) return null;
        if (!t.matches("\\d{8}")) {
            throw new IllegalArgumentException("partidaRegistral: debe tener 8 dígitos, por ejemplo 11108196");
        }
        return t;
    }

    static LocalDate fecha(LocalDate f) {
        if (f != null && f.isAfter(LocalDate.now(ZoneId.of("America/Lima")))) {
            throw new IllegalArgumentException("habilitacionFecha: no puede ser posterior a hoy");
        }
        return f;
    }

    static BigDecimal area(String campo, BigDecimal valor, int decimales) {
        if (valor == null) return null;
        if (valor.signum() <= 0) throw new IllegalArgumentException(campo + ": debe ser mayor que cero");
        BigDecimal r = valor.setScale(decimales, RoundingMode.HALF_UP);
        if (r.precision() - r.scale() > (decimales == 4 ? 8 : 12)) {
            throw new IllegalArgumentException(campo + ": es demasiado grande");
        }
        return r;
    }

    /** Si vienen las dos áreas, deben coincidir (1 Ha = 10 000 m²) con una tolerancia de 0.5 % por redondeo. */
    static void validarAreas(BigDecimal ha, BigDecimal m2) {
        if (ha == null || m2 == null) return;
        BigDecimal desdeHa = ha.multiply(M2_POR_HA);
        BigDecimal diferencia = desdeHa.subtract(m2).abs();
        if (diferencia.compareTo(m2.multiply(TOLERANCIA_AREA)) > 0) {
            throw new IllegalArgumentException("areaTotalHa y areaTotalM2 no coinciden: " + ha.toPlainString()
                    + " Has son " + desdeHa.setScale(2, RoundingMode.HALF_UP).toPlainString() + " m²");
        }
    }

    static Integer manzanas(Integer n) {
        if (n == null) return null;
        if (n <= 0 || n > MAX_MANZANAS) {
            throw new IllegalArgumentException("numeroManzanas: debe estar entre 1 y " + MAX_MANZANAS);
        }
        return n;
    }
}
