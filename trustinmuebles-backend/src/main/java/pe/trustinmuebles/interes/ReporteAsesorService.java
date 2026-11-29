package pe.trustinmuebles.interes;

import java.time.Instant;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pe.trustinmuebles.identidad.AuthService;
import pe.trustinmuebles.identidad.Rol;
import pe.trustinmuebles.identidad.UsuarioActual;
import pe.trustinmuebles.interes.Opciones.EstadoCita;
import pe.trustinmuebles.interes.ReporteAsesorDtos.*;
import pe.trustinmuebles.shared.EscritorCsv;

/**
 * v2.0 (tanda 3): panel visual del asesor (RF33) y reporte por asesor con export a Excel (RF34). Solo lee lo que ya
 * existe (interesados, citas, historial de etapas y separaciones); no cambia nada ni necesita migración.
 * <p>
 * RN28, validado aquí: un asesor común ve y exporta solo lo suyo (los interesados de los que es responsable); si pide el
 * de otro asesor, 403. Una cuenta de coordinación (rol GESTOR o app.asesores.coordinadores) ve el consolidado de todos
 * los asignados o filtra por un asesor.
 * <p>
 * Sin datos personales: el interesado va por su código {@code IN-000123} y el asesor por su cuenta.
 */
@Service
@Transactional(readOnly = true)
class ReporteAsesorService {
    /** Rango máximo de un reporte. */
    static final int DIAS_MAXIMOS = 366;

    private final InteresRepository intereses;
    private final CitaRepository citas;
    private final NotaInteresRepository notas;
    private final HistorialEtapaRepository historial;
    private final SeparacionLoteRepository separaciones;
    private final AuthService auth;
    private final InteresService interesService;

    ReporteAsesorService(InteresRepository intereses, CitaRepository citas, NotaInteresRepository notas,
            HistorialEtapaRepository historial, SeparacionLoteRepository separaciones, AuthService auth,
            InteresService interesService) {
        this.intereses = intereses;
        this.citas = citas;
        this.notas = notas;
        this.historial = historial;
        this.separaciones = separaciones;
        this.auth = auth;
        this.interesService = interesService;
    }

    // ------------------------------------------------------------------ alcance (RN28)

    /**
     * Qué asesor se mira. Un asesor común: él mismo (pedir otro da 403). Coordinación: el pedido o, si no pide ninguno,
     * el consolidado (asesor null). Un asesor pedido que no es cuenta de asesor ni de gestor: 400.
     */
    AlcanceReporte alcance(String pedido) {
        UsuarioActual u = UsuarioActual.actual();
        if (!u.rol().incluye(Rol.GESTOR)) throw new AccessDeniedException("Solo el asesor y el gestor ven los reportes");
        String yo = u.codigoCuenta();
        String p = pedido == null || pedido.isBlank() ? null : pedido.trim();
        if (!interesService.esCoordinador(u)) {
            if (p != null && !p.equals(yo)) {
                throw new AccessDeniedException("Solo ves tus propios números: el reporte de otro asesor es de coordinación");
            }
            return new AlcanceReporte(yo, false, yo, List.of());
        }
        List<String> cuentas = auth.cuentasConRol(Rol.ASESOR, Rol.GESTOR);
        if (p != null && !cuentas.contains(p)) {
            throw new IllegalArgumentException("asesor: «" + p + "» no es una cuenta de asesor ni de gestor");
        }
        return new AlcanceReporte(yo, true, p, cuentas);
    }

    /** ¿La cuenta a cargo entra en el alcance? Consolidado: cualquier asignado; filtrado: solo esa cuenta. */
    private static boolean dentro(AlcanceReporte a, String responsable) {
        return responsable != null && (a.asesor() == null || a.asesor().equals(responsable));
    }

    // ------------------------------------------------------------------ RF33: panel

    PanelAsesor panel(String pedido) {
        AlcanceReporte a = alcance(pedido);
        LocalDate hoy = InteresService.hoy();
        List<Interes> todos = intereses.findAll();
        List<Interes> suyos = todos.stream().filter(i -> dentro(a, i.getResponsable())).toList();
        Long sinAsignar = a.veTodo() && a.asesor() == null
                ? todos.stream().filter(i -> i.getResponsable() == null).count() : null;

        // Citas de hoy y de la semana (hoy y los seis días siguientes), a cargo de la cuenta: su asesor o, si la cita no
        // tiene, el responsable del interesado. Cada cita cuenta una vez.
        Map<Long, Interes> porId = todos.stream().collect(Collectors.toMap(Interes::getId, Function.identity()));
        long citasHoy = 0, citasSemana = 0;
        for (Cita c : citas.enRango(hoy, hoy.plusDays(6))) {
            Interes i = porId.get(c.getInteresId());
            String acargo = c.getAsesor() != null ? c.getAsesor() : i == null ? null : i.getResponsable();
            if (!dentro(a, acargo)) continue;
            citasSemana++;
            if (fechasDe(c).contains(hoy)) citasHoy++;
        }

        Set<Long> ids = suyos.stream().map(Interes::getId).collect(Collectors.toSet());
        long separados = 0, vendidos = 0;
        for (SeparacionLote s : separaciones.findAll()) {
            if (!ids.contains(s.getInteresId())) continue;
            if (s.getEstado() == SeparacionLote.Estado.ACTIVA) separados++;
            else if (s.getEstado() == SeparacionLote.Estado.VENDIDA) vendidos++;
        }

        long pendientes = 0, vencidos = 0;
        for (Interes i : suyos) {
            if (i.getEtapa().cerrada() || i.getProximaAccionFecha() == null) continue;
            if (!i.getProximaAccionFecha().isAfter(hoy)) pendientes++;
            if (i.getProximaAccionFecha().isBefore(hoy)) vencidos++;
        }
        return new PanelAsesor(a, hoy, suyos.size(), sinAsignar, citasHoy, citasSemana,
                InteresService.filaEmbudo("PANEL", "Embudo", suyos).etapas(), separados, vendidos, pendientes, vencidos);
    }

    /** Las fechas en que cae la cita: la acordada si está agendada; las propuestas si está por confirmar. */
    private static List<LocalDate> fechasDe(Cita c) {
        if (c.getEstado().agendada()) return c.getFechaAcordada() == null ? List.of() : List.of(c.getFechaAcordada());
        if (c.getEstado() == EstadoCita.SOLICITADA) {
            List<LocalDate> l = new ArrayList<>();
            l.add(c.getFecha1());
            if (c.getFecha2() != null) l.add(c.getFecha2());
            return l;
        }
        return List.of();
    }

    // ------------------------------------------------------------------ RF34: reporte

    /**
     * Interesados atendidos entre {@code desde} y {@code hasta} (ambos incluidos, hora de Lima). Atendido: a cargo del
     * asesor y con alguna actividad en el rango (una nota, un cambio de etapa o una cita realizada). Cita realizada: una
     * cita agendada (confirmada o reprogramada) con fecha acordada en el rango y no posterior a hoy.
     */
    ReporteAsesor reporte(LocalDate desde, LocalDate hasta, String pedido) {
        AlcanceReporte a = alcance(pedido);
        LocalDate hoy = InteresService.hoy();
        LocalDate d = desde == null ? hoy : desde;
        LocalDate h = hasta == null ? d : hasta;
        validarRango(d, h);
        Instant ini = d.atStartOfDay(InteresService.ZONA).toInstant();
        Instant fin = h.plusDays(1).atStartOfDay(InteresService.ZONA).toInstant();

        Map<Long, LocalDate> ultima = new HashMap<>();
        for (NotaInteres n : notas.findByCreadaEnGreaterThanEqualAndCreadaEnLessThan(ini, fin)) {
            ultima.merge(n.getInteresId(), fechaLima(n.getCreadaEn()), ReporteAsesorService::mayor);
        }
        for (HistorialEtapa x : historial.findByRegistradoEnGreaterThanEqualAndRegistradoEnLessThan(ini, fin)) {
            ultima.merge(x.getInteresId(), fechaLima(x.getRegistradoEn()), ReporteAsesorService::mayor);
        }
        Map<Long, Long> realizadas = new HashMap<>();
        LocalDate topeCitas = h.isAfter(hoy) ? hoy : h;
        if (!d.isAfter(topeCitas)) {
            for (Cita c : citas.findByFechaAcordadaBetween(d, topeCitas)) {
                if (!c.getEstado().agendada()) continue;
                realizadas.merge(c.getInteresId(), 1L, Long::sum);
                ultima.merge(c.getInteresId(), c.getFechaAcordada(), ReporteAsesorService::mayor);
            }
        }

        List<Interes> atendidos = intereses.findAllById(ultima.keySet()).stream()
                .filter(i -> dentro(a, i.getResponsable())).toList();
        Map<Long, List<SeparacionLote>> sepPorInteres = new HashMap<>();
        for (SeparacionLote s : separaciones.findAll()) {
            sepPorInteres.computeIfAbsent(s.getInteresId(), k -> new ArrayList<>()).add(s);
        }
        List<FilaReporte> filas = new ArrayList<>();
        for (Interes i : atendidos) {
            Resultado r = resultado(i.getEtapa(), sepPorInteres.getOrDefault(i.getId(), List.of()));
            filas.add(new FilaReporte(i.getResponsable(), ReporteAsesorDtos.codigo(i.getId()), i.getEtapa(),
                    i.getEtapa().etiqueta(), ultima.get(i.getId()), r, r.etiqueta,
                    realizadas.getOrDefault(i.getId(), 0L)));
        }
        filas.sort(Comparator.comparing(FilaReporte::asesor).thenComparing(FilaReporte::ultimaAccion,
                Comparator.reverseOrder()).thenComparing(FilaReporte::codigo));
        return new ReporteAsesor(a, d, h, filas, totales(filas), filas.size(),
                filas.stream().mapToLong(FilaReporte::citasRealizadas).sum());
    }

    static void validarRango(LocalDate desde, LocalDate hasta) {
        if (hasta.isBefore(desde)) throw new IllegalArgumentException("hasta: debe ser igual o posterior a desde");
        if (ChronoUnit.DAYS.between(desde, hasta) >= DIAS_MAXIMOS) {
            throw new IllegalArgumentException("hasta: el rango no puede pasar de " + DIAS_MAXIMOS + " días");
        }
    }

    /**
     * Resultado del interesado: separado o vendido según su separación vigente; liberado si la última se liberó;
     * descartado si está descartado sin separación; en seguimiento en los demás casos.
     */
    static Resultado resultado(EtapaInteres etapa, List<SeparacionLote> suyas) {
        Optional<SeparacionLote> ultima = suyas.stream().max(Comparator.comparing(SeparacionLote::getId,
                Comparator.nullsFirst(Comparator.naturalOrder())));
        Optional<SeparacionLote> vigente = suyas.stream().filter(s -> s.getEstado() != SeparacionLote.Estado.LIBERADA)
                .max(Comparator.comparing(SeparacionLote::getId, Comparator.nullsFirst(Comparator.naturalOrder())));
        if (vigente.isPresent()) {
            return vigente.get().getEstado() == SeparacionLote.Estado.VENDIDA ? Resultado.VENDIDO : Resultado.SEPARADO;
        }
        if (ultima.isPresent()) return Resultado.LIBERADO;
        if (etapa == EtapaInteres.DESCARTADO) return Resultado.DESCARTADO;
        return Resultado.EN_SEGUIMIENTO;
    }

    private static List<TotalAsesor> totales(List<FilaReporte> filas) {
        Map<String, List<FilaReporte>> por = new TreeMap<>();
        for (FilaReporte f : filas) por.computeIfAbsent(f.asesor(), k -> new ArrayList<>()).add(f);
        List<TotalAsesor> salida = new ArrayList<>();
        por.forEach((asesor, l) -> salida.add(new TotalAsesor(asesor, l.size(),
                l.stream().mapToLong(FilaReporte::citasRealizadas).sum(), contar(l, Resultado.SEPARADO),
                contar(l, Resultado.VENDIDO), contar(l, Resultado.LIBERADO), contar(l, Resultado.DESCARTADO))));
        return salida;
    }

    private static long contar(List<FilaReporte> l, Resultado r) {
        return l.stream().filter(f -> f.resultado() == r).count();
    }

    private static LocalDate fechaLima(Instant t) {
        return t.atZone(InteresService.ZONA).toLocalDate();
    }

    private static LocalDate mayor(LocalDate x, LocalDate y) {
        return x.isAfter(y) ? x : y;
    }

    // ------------------------------------------------------------------ RF34: export a Excel

    /** Encabezado del CSV del reporte por asesor. Sin nombres, DNI, teléfonos ni correos. */
    static final List<String> COLUMNAS_REPORTE = List.of("Asesor", "Código de interesado", "Etapa actual",
            "Fecha de última acción", "Resultado", "Citas realizadas");

    /** Las filas del reporte en CSV (punto y coma, UTF-8 con BOM y escape anti-fórmula de {@link EscritorCsv}). */
    static byte[] csv(List<FilaReporte> filas) {
        List<List<String>> salida = new ArrayList<>();
        for (FilaReporte f : filas) {
            salida.add(java.util.Arrays.asList(f.asesor(), f.codigo(), f.etapaEtiqueta(),
                    f.ultimaAccion() == null ? null : f.ultimaAccion().toString(), f.resultadoEtiqueta(),
                    String.valueOf(f.citasRealizadas())));
        }
        return EscritorCsv.excel(COLUMNAS_REPORTE, salida);
    }

    /** Nombre del archivo: reporte-asesor-<cuenta o todos>-<desde>_<hasta>.csv. */
    static String nombreArchivo(ReporteAsesor r) {
        String quien = r.alcance().asesor() == null ? "todos" : r.alcance().asesor();
        return "reporte-asesor-" + quien + "-" + r.desde() + "_" + r.hasta() + ".csv";
    }

    /** El archivo del export: su nombre y su contenido. */
    record Exportado(String nombre, byte[] cuerpo) {}

    /** El reporte en CSV para Excel, con el mismo alcance y las mismas filas que en pantalla. */
    Exportado exportar(LocalDate desde, LocalDate hasta, String pedido) {
        ReporteAsesor r = reporte(desde, hasta, pedido);
        return new Exportado(nombreArchivo(r), csv(r.filas()));
    }
}
