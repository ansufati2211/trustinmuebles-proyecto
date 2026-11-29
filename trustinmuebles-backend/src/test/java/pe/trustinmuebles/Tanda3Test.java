package pe.trustinmuebles;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import java.nio.charset.StandardCharsets;
import java.sql.Timestamp;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.node.ObjectNode;

/**
 * v2.0 (tanda 3): panel visual del asesor (RF33) y reporte por asesor con su export a Excel (RF34), con el alcance de
 * RN28 validado en el servidor. Base H2 propia; cada prueba usa sus propias cuentas de asesor (sin coordinación) para que
 * las cifras no dependan del orden: asesor-01 y el gestor coordinan.
 */
@TestPropertySource(properties = {
        "spring.datasource.url=jdbc:h2:mem:tanda3-${random.uuid};MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;"
                + "DEFAULT_NULL_ORDERING=HIGH;DB_CLOSE_DELAY=-1",
        "app.asesores=asesor-01,asesor-02,asesor-03,asesor-04,asesor-05,asesor-06,asesor-07,asesor-08"})
class Tanda3Test extends BaseApiTest {
    static final String VERSION = "2026-11-v1";
    static final String VENTISCA = "altos-de-ventisca";
    static final LocalDate HOY = LocalDate.now(ZoneId.of("America/Lima"));
    static final AtomicInteger IP = new AtomicInteger(10);
    static final AtomicInteger LOTE = new AtomicInteger(0);
    static final byte[] BOM = {(byte) 0xEF, (byte) 0xBB, (byte) 0xBF};

    // ------------------------------------------------------------------ ayudas

    String coordinador() throws Exception {
        return token("asesor-01");
    }

    JsonNode leerJson(MockHttpServletRequestBuilder req) throws Exception {
        return json.readTree(mvc.perform(req).andExpect(status().isOk()).andReturn().getResponse()
                .getContentAsString(StandardCharsets.UTF_8));
    }

    ResultActions json(MockHttpServletRequestBuilder req, String auth, String cuerpo) throws Exception {
        return mvc.perform(req.header("Authorization", auth).contentType(MediaType.APPLICATION_JSON).content(cuerpo));
    }

    /** Crea un interesado desde el portal (sobre un lote, o búsqueda general si {@code lote} es null) y da su id. */
    long crear(String nombre, String lote) throws Exception {
        ObjectNode c = json.createObjectNode();
        c.put("nombre", nombre);
        c.put("medio", "CORREO");
        c.put("contacto", nombre.toLowerCase() + ".tanda3@example.com");
        c.put("consentimiento", true);
        c.put("consentimientoVersion", VERSION);
        if (lote != null) {
            c.put("proyectoCodigo", VENTISCA);
            c.put("lote", lote);
        }
        mvc.perform(post("/api/v1/publico/interes").contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(c)).with(r -> {
                    r.setRemoteAddr("10.3.0." + IP.incrementAndGet());
                    return r;
                })).andExpect(status().isCreated());
        return jdbc.queryForObject("select max(id) from interes", Long.class);
    }

    /** Crea un interesado y el coordinador se lo asigna a {@code cuenta}. */
    long crearDe(String nombre, String lote, String cuenta) throws Exception {
        long id = crear(nombre, lote);
        json(put("/api/v1/interesados/" + id + "/seguimiento"), coordinador(), "{\"responsable\":\"" + cuenta + "\"}")
                .andExpect(status().isOk());
        return id;
    }

    ResultActions etapa(long id, String auth, String etapa) throws Exception {
        return json(put("/api/v1/interesados/" + id + "/etapa"), auth, "{\"etapa\":\"" + etapa + "\"}");
    }

    void agendar(long id, String auth, LocalDate fecha) throws Exception {
        json(post("/api/v1/interesados/" + id + "/citas"), auth,
                "{\"tipo\":\"LLAMADA\",\"fecha\":\"" + fecha + "\",\"franja\":\"TARDE\"}").andExpect(status().isCreated());
    }

    /** Un lote disponible, publicado y sin caso propio, distinto en cada llamada. */
    String loteLibre() throws Exception {
        JsonNode p = leerJson(get("/api/v1/publico/proyectos/" + VENTISCA));
        List<String> claves = new ArrayList<>();
        for (JsonNode l : p.get("lotes")) {
            if (l.get("publicado").asBoolean() && l.get("casoCodigo").isNull()
                    && l.get("estadoComercial").asString().equals("DISPONIBLE")) claves.add(l.get("clave").asString());
        }
        return claves.get(claves.size() - 1 - LOTE.getAndIncrement() % claves.size());
    }

    String codigo(long id) {
        return "IN-" + String.format("%06d", id);
    }

    JsonNode panel(String auth, String asesor) throws Exception {
        MockHttpServletRequestBuilder r = get("/api/v1/interesados/panel").header("Authorization", auth);
        if (asesor != null) r = r.param("asesor", asesor);
        return leerJson(r);
    }

    MockHttpServletRequestBuilder reporte(String ruta, String auth, LocalDate desde, LocalDate hasta, String asesor) {
        MockHttpServletRequestBuilder r = get("/api/v1/interesados/" + ruta).header("Authorization", auth)
                .param("desde", desde.toString()).param("hasta", hasta.toString());
        return asesor == null ? r : r.param("asesor", asesor);
    }

    /** Filas del reporte: código de interesado → fila. */
    Map<String, JsonNode> filas(JsonNode reporte) {
        Map<String, JsonNode> m = new HashMap<>();
        reporte.get("filas").forEach(f -> m.put(f.get("codigo").asString(), f));
        return m;
    }

    long etapaEnEmbudo(JsonNode panel, String etapa) {
        for (JsonNode e : panel.get("embudo")) if (e.get("etapa").asString().equals(etapa)) return e.get("cantidad").asLong();
        throw new AssertionError("sin etapa " + etapa);
    }

    // ------------------------------------------------------------------ RF33

    @Test
    @DisplayName("RF33 y RN28: cada asesor ve su propio tablero; el coordinador ve el total y filtra por asesor")
    void panelPropio() throws Exception {
        long a = crearDe("Benita", null, "asesor-02");
        long b = crearDe("Celso", null, "asesor-02");
        long c = crearDe("Dalia", null, "asesor-03");
        String a2 = token("asesor-02"), a3 = token("asesor-03");
        etapa(a, a2, "CONTACTADO").andExpect(status().isOk());
        agendar(b, a2, HOY);
        agendar(c, a3, HOY.plusDays(3));
        json(put("/api/v1/interesados/" + a + "/seguimiento"), a2,
                "{\"responsable\":\"asesor-02\",\"proximaAccion\":\"Llamar\",\"proximaAccionFecha\":\"" + HOY + "\"}")
                .andExpect(status().isOk());

        JsonNode p2 = panel(a2, null);
        assertThat(p2.get("alcance").get("asesor").asString()).isEqualTo("asesor-02");
        assertThat(p2.get("alcance").get("veTodo").asBoolean()).isFalse();
        assertThat(p2.get("alcance").get("asesores")).isEmpty();
        assertThat(p2.get("interesadosAsignados").asLong()).isEqualTo(2);
        assertThat(p2.get("sinAsignar").isNull()).isTrue();
        assertThat(p2.get("citasHoy").asLong()).isEqualTo(1);
        assertThat(p2.get("citasSemana").asLong()).isEqualTo(1);
        assertThat(p2.get("seguimientosPendientes").asLong()).isEqualTo(1);
        assertThat(p2.get("embudo")).hasSize(9);
        assertThat(etapaEnEmbudo(p2, "CONTACTADO")).isEqualTo(1);
        assertThat(etapaEnEmbudo(p2, "CITA_AGENDADA")).isEqualTo(1);

        JsonNode p3 = panel(a3, null);
        assertThat(p3.get("interesadosAsignados").asLong()).isEqualTo(1);
        assertThat(p3.get("citasHoy").asLong()).isZero();
        assertThat(p3.get("citasSemana").asLong()).isEqualTo(1);
        assertThat(p3.get("seguimientosPendientes").asLong()).isZero();

        // Pedir el tablero de otro asesor: 403. El propio por nombre, sí.
        mvc.perform(get("/api/v1/interesados/panel").param("asesor", "asesor-02").header("Authorization", a3))
                .andExpect(status().isForbidden());
        mvc.perform(get("/api/v1/interesados/panel").param("asesor", "asesor-03").header("Authorization", a3))
                .andExpect(status().isOk());

        // El coordinador: el consolidado suma a los dos (y a los precargados) y puede elegir un asesor.
        for (String coord : new String[] {coordinador(), gestor()}) {
            JsonNode total = panel(coord, null);
            assertThat(total.get("alcance").get("veTodo").asBoolean()).isTrue();
            assertThat(total.get("alcance").get("asesor").isNull()).isTrue();
            List<String> asesores = new ArrayList<>();
            total.get("alcance").get("asesores").forEach(x -> asesores.add(x.asString()));
            assertThat(asesores).contains("asesor-02", "asesor-03");
            assertThat(total.get("interesadosAsignados").asLong()).isGreaterThanOrEqualTo(3);
            assertThat(total.get("sinAsignar").isNull()).isFalse();
            JsonNode solo2 = panel(coord, "asesor-02");
            assertThat(solo2.get("interesadosAsignados").asLong()).isEqualTo(2);
            assertThat(solo2.get("citasHoy").asLong()).isEqualTo(1);
            assertThat(solo2.get("sinAsignar").isNull()).isTrue();
        }
        // Una cuenta que no es de asesor ni de gestor: 400. Un comprador no entra: 403.
        mvc.perform(get("/api/v1/interesados/panel").param("asesor", "comprador-01").header("Authorization", coordinador()))
                .andExpect(status().isBadRequest());
        mvc.perform(get("/api/v1/interesados/panel").header("Authorization", comprador())).andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("RF33: los lotes separados y vendidos del tablero son los de los interesados del asesor")
    void panelLotes() throws Exception {
        String a8 = token("asesor-08");
        long sep = crearDe("Elmer", loteLibre(), "asesor-08");
        long ven = crearDe("Fabiola", loteLibre(), "asesor-08");
        etapa(sep, a8, "SEPARACION").andExpect(status().isOk());
        etapa(ven, a8, "VENTA").andExpect(status().isOk());
        JsonNode p = panel(a8, null);
        assertThat(p.get("lotesSeparados").asLong()).isEqualTo(1);
        assertThat(p.get("lotesVendidos").asLong()).isEqualTo(1);
        assertThat(panel(token("asesor-03"), null).get("lotesSeparados").asLong()).isZero();
    }

    // ------------------------------------------------------------------ RF34

    @Test
    @DisplayName("RF34 y RN28: el asesor solo ve a los suyos; el coordinador ve a todos o filtra; pedir otro asesor da 403")
    void reportePorAsesor() throws Exception {
        long x = crearDe("Gonzalo", loteLibre(), "asesor-04");
        long y = crearDe("Herminia", null, "asesor-04");
        long z = crearDe("Ignacio", null, "asesor-05");
        long sinActividad = crearDe("Julia", null, "asesor-05");
        String a4 = token("asesor-04"), a5 = token("asesor-05");
        etapa(x, a4, "SEPARACION").andExpect(status().isOk());
        etapa(y, a4, "DESCARTADO").andExpect(status().isOk());
        agendar(z, a5, HOY);
        LocalDate lunes = HOY.minusDays(6);

        // El asesor 4: solo sus interesados, por código, con etapa, resultado y citas.
        JsonNode r4 = leerJson(reporte("reporte", a4, lunes, HOY, null));
        Map<String, JsonNode> f4 = filas(r4);
        assertThat(f4.keySet()).containsExactlyInAnyOrder(codigo(x), codigo(y));
        assertThat(f4.get(codigo(x)).get("resultado").asString()).isEqualTo("SEPARADO");
        assertThat(f4.get(codigo(x)).get("etapa").asString()).isEqualTo("SEPARACION");
        assertThat(f4.get(codigo(y)).get("resultado").asString()).isEqualTo("DESCARTADO");
        assertThat(f4.get(codigo(y)).get("resultadoEtiqueta").asString()).isEqualTo("Descartado");
        assertThat(f4.get(codigo(x)).get("ultimaAccion").asString()).isEqualTo(HOY.toString());
        assertThat(r4.get("atendidos").asLong()).isEqualTo(2);
        r4.get("filas").forEach(f -> assertThat(f.get("asesor").asString()).isEqualTo("asesor-04"));
        // Sin datos personales en la respuesta.
        String crudo = r4.toString();
        assertThat(crudo).doesNotContain("Gonzalo", "Herminia", "example.com", "nombre", "contacto");

        // El asesor 5: una cita realizada hoy; el interesado sin actividad no sale.
        JsonNode r5 = leerJson(reporte("reporte", a5, lunes, HOY, null));
        assertThat(filas(r5).keySet()).containsExactly(codigo(z));
        assertThat(filas(r5).get(codigo(z)).get("citasRealizadas").asLong()).isEqualTo(1);
        assertThat(filas(r5).get(codigo(z)).get("resultado").asString()).isEqualTo("EN_SEGUIMIENTO");
        assertThat(r5.get("citasRealizadas").asLong()).isEqualTo(1);
        assertThat(filas(r5)).doesNotContainKey(codigo(sinActividad));

        // Pedir por API el reporte (o su CSV) de otro asesor: 403.
        mvc.perform(reporte("reporte", a4, lunes, HOY, "asesor-05")).andExpect(status().isForbidden());
        mvc.perform(reporte("reporte/exportar.csv", a4, lunes, HOY, "asesor-05")).andExpect(status().isForbidden());
        mvc.perform(reporte("reporte", a4, lunes, HOY, "asesor-04")).andExpect(status().isOk());

        // El coordinador: semanal consolidado con las filas de los dos, y filtrado por uno.
        JsonNode todos = leerJson(reporte("reporte", coordinador(), lunes, HOY, null));
        assertThat(filas(todos).keySet()).contains(codigo(x), codigo(y), codigo(z));
        List<String> asesores = new ArrayList<>();
        todos.get("porAsesor").forEach(t -> asesores.add(t.get("asesor").asString()));
        assertThat(asesores).contains("asesor-04", "asesor-05");
        JsonNode solo5 = leerJson(reporte("reporte", gestor(), lunes, HOY, "asesor-05"));
        assertThat(filas(solo5).keySet()).containsExactly(codigo(z));
        JsonNode t4 = null;
        for (JsonNode t : todos.get("porAsesor")) if (t.get("asesor").asString().equals("asesor-04")) t4 = t;
        assertThat(t4.get("atendidos").asLong()).isEqualTo(2);
        assertThat(t4.get("separados").asLong()).isEqualTo(1);
        assertThat(t4.get("descartados").asLong()).isEqualTo(1);
    }

    @Test
    @DisplayName("RF34: el reporte respeta el rango de fechas (diario, semanal, mensual) y las citas futuras no cuentan")
    void reportePorRango() throws Exception {
        String a6 = token("asesor-06");
        long hoy = crearDe("Kevin", null, "asesor-06");
        long hace10 = crearDe("Lidia", null, "asesor-06");
        long futura = crearDe("Mateo", null, "asesor-06");
        etapa(hoy, a6, "CONTACTADO").andExpect(status().isOk());
        agendar(futura, a6, HOY.plusDays(2));
        // Actividad de hace diez días: una nota con esa fecha (y nada más reciente).
        Instant antes = HOY.minusDays(10).atTime(10, 0).atZone(ZoneId.of("America/Lima")).toInstant();
        jdbc.update("insert into nota_interes (interes_id, texto, cuenta_codigo, creada_en) values (?, ?, ?, ?)", hace10,
                "Llamada de seguimiento", "asesor-06", Timestamp.from(antes.truncatedTo(ChronoUnit.MILLIS)));

        // Diario (hoy): el de hoy; también el de la cita futura, porque agendarla es una acción de hoy, pero sin cita
        // realizada todavía. El de hace diez días no.
        Map<String, JsonNode> diario = filas(leerJson(reporte("reporte", a6, HOY, HOY, null)));
        assertThat(diario.keySet()).containsExactlyInAnyOrder(codigo(hoy), codigo(futura));
        assertThat(diario.get(codigo(futura)).get("citasRealizadas").asLong()).isZero();
        // Semanal: igual (hace diez días queda fuera).
        assertThat(filas(leerJson(reporte("reporte", a6, HOY.minusDays(6), HOY, null))).keySet())
                .doesNotContain(codigo(hace10));
        // Mensual: entra también el de hace diez días, con esa fecha de última acción.
        Map<String, JsonNode> mensual = filas(leerJson(reporte("reporte", a6, HOY.minusDays(29), HOY, null)));
        assertThat(mensual.keySet()).contains(codigo(hoy), codigo(hace10), codigo(futura));
        assertThat(mensual.get(codigo(hace10)).get("ultimaAccion").asString()).isEqualTo(HOY.minusDays(10).toString());
        // Solo el día de hace diez: solo ese.
        assertThat(filas(leerJson(reporte("reporte", a6, HOY.minusDays(10), HOY.minusDays(10), null))).keySet())
                .containsExactly(codigo(hace10));
        // Un rango que incluye la fecha de la cita futura tampoco la cuenta como realizada.
        assertThat(filas(leerJson(reporte("reporte", a6, HOY, HOY.plusDays(5), null))).get(codigo(futura))
                .get("citasRealizadas").asLong()).isZero();

        // Rangos inválidos: 400.
        mvc.perform(reporte("reporte", a6, HOY, HOY.minusDays(1), null)).andExpect(status().isBadRequest());
        mvc.perform(reporte("reporte", a6, HOY.minusDays(400), HOY, null)).andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("RF34: el CSV del reporte abre en Excel (BOM, punto y coma), no lleva datos personales y coincide con la pantalla")
    void exportarReporte() throws Exception {
        String a7 = token("asesor-07");
        long uno = crearDe("Nicanor", loteLibre(), "asesor-07");
        long dos = crearDe("Olinda", null, "asesor-07");
        etapa(uno, a7, "SEPARACION").andExpect(status().isOk());
        json(post("/api/v1/interesados/" + uno + "/liberacion"), a7, "{\"motivo\":\"Cambió de opinión\",\"etapa\":\"ACUERDO\"}")
                .andExpect(status().isOk());
        agendar(dos, a7, HOY);
        LocalDate desde = HOY.minusDays(29);

        var resp = mvc.perform(reporte("reporte/exportar.csv", a7, desde, HOY, null)).andExpect(status().isOk())
                .andExpect(header().string("Content-Type", org.hamcrest.Matchers.containsString("text/csv")))
                .andExpect(header().string("Content-Disposition", org.hamcrest.Matchers.containsString(
                        "reporte-asesor-asesor-07-" + desde + "_" + HOY + ".csv")))
                .andReturn().getResponse();
        byte[] bytes = resp.getContentAsByteArray();
        assertThat(java.util.Arrays.copyOf(bytes, 3)).isEqualTo(BOM);
        String csv = new String(bytes, 3, bytes.length - 3, StandardCharsets.UTF_8);
        String[] lineas = csv.split("\r\n");
        assertThat(lineas[0]).isEqualTo(
                "Asesor;Código de interesado;Etapa actual;Fecha de última acción;Resultado;Citas realizadas");
        assertThat(csv).doesNotContain("Nicanor", "Olinda", "example.com");

        // Mismo contenido que el reporte en pantalla, fila por fila y en el mismo orden.
        JsonNode r = leerJson(reporte("reporte", a7, desde, HOY, null));
        assertThat(lineas).hasSize(r.get("filas").size() + 1);
        int n = 1;
        for (JsonNode f : r.get("filas")) {
            assertThat(lineas[n++]).isEqualTo(String.join(";", f.get("asesor").asString(), f.get("codigo").asString(),
                    f.get("etapaEtiqueta").asString(), f.get("ultimaAccion").asString(),
                    f.get("resultadoEtiqueta").asString(), f.get("citasRealizadas").asString()));
        }
        assertThat(csv).contains("asesor-07;" + codigo(uno) + ";Acuerdo;" + HOY + ";Liberado;0");
        assertThat(csv).contains("asesor-07;" + codigo(dos) + ";Cita agendada;" + HOY + ";En seguimiento;1");

        // El coordinador consolidado: archivo «todos», con las filas del asesor 7 entre las demás.
        String todos = mvc.perform(reporte("reporte/exportar.csv", coordinador(), desde, HOY, null))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Disposition", org.hamcrest.Matchers.containsString("reporte-asesor-todos-")))
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        assertThat(todos).contains(codigo(uno), codigo(dos));
    }
}
