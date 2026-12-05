package pe.trustinmuebles;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import tools.jackson.databind.JsonNode;

/**
 * v2.0 (tanda 4, RF48): respaldo registral y legal del proyecto. Datos registrales (solo metadatos no personales),
 * documentos de respaldo que sube el gestor (con un PDF ficticio generado en la prueba, nunca el documento real), la vista
 * de confianza del portal y la seguridad por rol validada en el servidor. Base H2 propia: asesor-01 coordina,
 * asesor-02 es un asesor común.
 */
@TestPropertySource(properties = {
        "spring.datasource.url=jdbc:h2:mem:tanda4-${random.uuid};MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;"
                + "DEFAULT_NULL_ORDERING=HIGH;DB_CLOSE_DELAY=-1",
        "app.asesores=asesor-01,asesor-02"})
class Tanda4Test extends BaseApiTest {
    static final String VENTISCA = "altos-de-ventisca";
    static final String LUCUMO = "rinconada-del-lucumo";
    static final String SAUZAL = "terrazas-de-sauzal";
    static final String CARHUAZ = "sol-de-carhuaz-iv-etapa";

    static final String DATOS = """
            {"partidaRegistral":"11112099","zonaRegistral":"XI – Ica","habilitacionDenominacion":"Habilitación de prueba",
             "habilitacionEntidad":"Municipalidad de prueba","habilitacionResolucion":"Res. N° 000-2025-PRUEBA",
             "habilitacionFecha":"2025-06-15","usoAprobado":"Vivienda (prueba)","areaTotalHa":1.5,"areaTotalM2":15000,
             "numeroManzanas":4,"estadoLegal":"INSCRITO"}""";

    ResultActions putJson(String ruta, String auth, String cuerpo) throws Exception {
        MockHttpServletRequestBuilder r = put(ruta).contentType(MediaType.APPLICATION_JSON).content(cuerpo);
        if (auth != null) r = r.header("Authorization", auth);
        return mvc.perform(r);
    }

    JsonNode cuerpo(ResultActions r) throws Exception {
        return json.readTree(r.andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8));
    }

    static String respaldo(String proyecto) {
        return "/api/v1/proyectos/" + proyecto + "/respaldo-legal";
    }

    static MockMultipartFile pdfFicticio(String texto) {
        return new MockMultipartFile("archivo", "respaldo-prueba.pdf", "application/pdf", PdfDePrueba.simple(texto));
    }

    ResultActions subir(String proyecto, String auth, String tipo, String nombre, MockMultipartFile archivo) throws Exception {
        var r = multipart(respaldo(proyecto) + "/documentos").file(archivo).param("tipo", tipo);
        if (nombre != null) r.param("nombre", nombre);
        if (auth != null) r.header("Authorization", auth);
        return mvc.perform(r);
    }

    // ------------------------------------------------------------------ datos registrales

    @Test
    @DisplayName("RF48: el gestor guarda los datos registrales y el equipo los lee tal cual")
    void guardarYLeer() throws Exception {
        JsonNode r = cuerpo(putJson(respaldo(LUCUMO), gestor(), DATOS).andExpect(status().isOk()));
        assertThat(r.get("disponible").asBoolean()).isTrue();
        assertThat(r.get("puedeEditar").asBoolean()).isTrue();

        JsonNode leido = cuerpo(mvc.perform(get(respaldo(LUCUMO)).header("Authorization", revisor()))
                .andExpect(status().isOk()));
        assertThat(leido.get("partidaRegistral").asString()).isEqualTo("11112099");
        assertThat(leido.get("partidaOculta").asBoolean()).isFalse();
        assertThat(leido.get("zonaRegistral").asString()).isEqualTo("XI – Ica");
        assertThat(leido.get("habilitacionDenominacion").asString()).isEqualTo("Habilitación de prueba");
        assertThat(leido.get("habilitacionResolucion").asString()).isEqualTo("Res. N° 000-2025-PRUEBA");
        assertThat(leido.get("habilitacionFecha").asString()).isEqualTo("2025-06-15");
        assertThat(leido.get("areaTotalHa").decimalValue()).isEqualByComparingTo("1.5");
        assertThat(leido.get("areaTotalM2").decimalValue()).isEqualByComparingTo("15000");
        assertThat(leido.get("numeroManzanas").asInt()).isEqualTo(4);
        assertThat(leido.get("estadoLegal").asString()).isEqualTo("INSCRITO");
        assertThat(leido.get("estadoLegalEtiqueta").asString()).contains("inscrita");
        assertThat(leido.get("puedeEditar").asBoolean()).isFalse(); // el revisor solo lee

        // Vacío borra el dato: sin datos ni documentos, el respaldo deja de estar disponible.
        JsonNode borrado = cuerpo(putJson(respaldo(LUCUMO), gestor(), "{}").andExpect(status().isOk()));
        assertThat(borrado.get("disponible").asBoolean()).isFalse();
        assertThat(borrado.get("partidaRegistral").isNull()).isTrue();
        assertThat(jdbc.queryForObject("select count(*) from proyecto where codigo = ? and partida_registral is null",
                Integer.class, LUCUMO)).isEqualTo(1);
    }

    @Test
    @DisplayName("RF48: la coordinación (asesor-01) también edita; los datos inválidos dan 400")
    void coordinacionYValidacion() throws Exception {
        String coordinador = token("asesor-01");
        putJson(respaldo(SAUZAL), coordinador, "{\"numeroManzanas\":12,\"estadoLegal\":\"RUSTICO\"}")
                .andExpect(status().isOk()).andExpect(jsonPath("$.numeroManzanas").value(12));
        putJson(respaldo(SAUZAL), coordinador, "{\"partidaRegistral\":\"1234\"}").andExpect(status().isBadRequest());
        putJson(respaldo(SAUZAL), coordinador, "{\"partidaRegistral\":\"1110819A\"}").andExpect(status().isBadRequest());
        putJson(respaldo(SAUZAL), coordinador, "{\"areaTotalHa\":64.4918,\"areaTotalM2\":600000}")
                .andExpect(status().isBadRequest());
        putJson(respaldo(SAUZAL), coordinador, "{\"numeroManzanas\":0}").andExpect(status().isBadRequest());
        putJson(respaldo(SAUZAL), coordinador, "{\"areaTotalM2\":-5}").andExpect(status().isBadRequest());
        putJson(respaldo(SAUZAL), coordinador, "{\"estadoLegal\":\"SANEADO\"}").andExpect(status().isBadRequest());
        putJson(respaldo(SAUZAL), coordinador, "{\"habilitacionFecha\":\"2999-01-01\"}").andExpect(status().isBadRequest());
        putJson("/api/v1/proyectos/no-existe/respaldo-legal", coordinador, "{}").andExpect(status().isNotFound());
        // Los datos válidos anteriores siguen ahí (las peticiones rechazadas no guardan nada).
        assertThat(jdbc.queryForObject("select numero_manzanas from proyecto where codigo = ?", Integer.class, SAUZAL))
                .isEqualTo(12);
        putJson(respaldo(SAUZAL), gestor(), "{}").andExpect(status().isOk());
    }

    @Test
    @DisplayName("RF48: la semilla trae solo los metadatos no personales de Sol de Carhuaz y ningún documento")
    void semilla() throws Exception {
        JsonNode r = cuerpo(mvc.perform(get(respaldo(CARHUAZ)).header("Authorization", gestor())).andExpect(status().isOk()));
        assertThat(r.get("partidaRegistral").asString()).isEqualTo("11108196");
        assertThat(r.get("zonaRegistral").asString()).isEqualTo("XI – Ica");
        assertThat(r.get("habilitacionDenominacion").asString()).isEqualTo("Sol de Carhuaz III y IV");
        assertThat(r.get("habilitacionEntidad").asString()).isEqualTo("Municipalidad Provincial de Ica");
        assertThat(r.get("habilitacionResolucion").asString()).contains("012-2025-SGOPC-GDUAT-MPI");
        assertThat(r.get("usoAprobado").asString()).contains("RDM");
        assertThat(r.get("areaTotalHa").decimalValue()).isEqualByComparingTo("64.4918");
        assertThat(r.get("areaTotalM2").decimalValue()).isEqualByComparingTo("644917.55");
        assertThat(r.get("numeroManzanas").asInt()).isEqualTo(148);
        assertThat(r.get("estadoLegal").asString()).isEqualTo("HABILITACION_APROBADA");
        assertThat(r.get("documentos")).isEmpty();
        // Sin datos personales: ni un DNI (8 dígitos sueltos fuera de la partida) ni un teléfono en el respaldo sembrado.
        String texto = r.toString().replace("11108196", "");
        assertThat(texto).doesNotContainPattern("\\b\\d{8}\\b").doesNotContainPattern("\\b9\\d{8}\\b")
                .doesNotContainIgnoringCase("DNI");
        assertThat(jdbc.queryForObject("select count(*) from ajuste_contenido where clave = 'v2.0-tanda-4-respaldo-legal'",
                Integer.class)).isEqualTo(1);
    }

    // ------------------------------------------------------------------ documentos de respaldo

    @Test
    @DisplayName("RF48: el gestor sube un PDF ficticio de respaldo, se lista, se abre y se elimina")
    void subirListarYEliminar() throws Exception {
        String g = gestor();
        int archivosAntes = jdbc.queryForObject("select count(*) from archivo", Integer.class);
        JsonNode r = cuerpo(subir(LUCUMO, g, "HABILITACION_URBANA", "Resolución de prueba", pdfFicticio("Documento ficticio"))
                .andExpect(status().isOk()));
        JsonNode doc = r.get("documentos").get(0);
        long id = doc.get("id").asLong();
        assertThat(doc.get("tipo").asString()).isEqualTo("HABILITACION_URBANA");
        assertThat(doc.get("nombre").asString()).isEqualTo("Resolución de prueba");
        assertThat(doc.hasNonNull("cargadoEn")).isTrue();
        assertThat(r.get("disponible").asBoolean()).isTrue();
        assertThat(jdbc.queryForObject("select count(*) from archivo", Integer.class)).isEqualTo(archivosAntes + 1);
        assertThat(jdbc.queryForObject("select subido_por from documento_respaldo_proyecto where id = ?", String.class, id))
                .isEqualTo("gestor-01");

        // Sin nombre: se usa el del tipo.
        JsonNode r2 = cuerpo(subir(LUCUMO, g, "PARTIDA_REGISTRAL", null, pdfFicticio("Otro ficticio")).andExpect(status().isOk()));
        assertThat(r2.get("documentos")).hasSize(2);
        assertThat(r2.get("documentos").get(1).get("nombre").asString()).isEqualTo("Certificado literal de la partida registral");
        long id2 = r2.get("documentos").get(1).get("id").asLong();

        // El equipo lo lista y abre el PDF tal como se subió (el sistema no genera nada).
        JsonNode lista = cuerpo(mvc.perform(get(respaldo(LUCUMO)).header("Authorization", token("asesor-02"))).andExpect(status().isOk()));
        assertThat(lista.get("documentos")).hasSize(2);
        byte[] pdf = mvc.perform(get(respaldo(LUCUMO) + "/documentos/" + id).header("Authorization", revisor()))
                .andExpect(status().isOk()).andExpect(content().contentType(MediaType.APPLICATION_PDF))
                .andExpect(header().string("X-Content-Type-Options", "nosniff"))
                .andReturn().getResponse().getContentAsByteArray();
        assertThat(new String(pdf, 0, 5, StandardCharsets.ISO_8859_1)).isEqualTo("%PDF-");

        // Un documento de otro proyecto no se abre por este.
        mvc.perform(get(respaldo(SAUZAL) + "/documentos/" + id).header("Authorization", g)).andExpect(status().isNotFound());

        // Eliminar borra el registro y el archivo.
        JsonNode tras = cuerpo(mvc.perform(delete(respaldo(LUCUMO) + "/documentos/" + id).header("Authorization", g))
                .andExpect(status().isOk()));
        assertThat(tras.get("documentos")).hasSize(1);
        mvc.perform(delete(respaldo(LUCUMO) + "/documentos/" + id2).header("Authorization", g)).andExpect(status().isOk());
        assertThat(jdbc.queryForObject("select count(*) from archivo", Integer.class)).isEqualTo(archivosAntes);
        mvc.perform(delete(respaldo(LUCUMO) + "/documentos/" + id).header("Authorization", g)).andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("RF48: solo PDF; un archivo que no es PDF o un tipo inválido dan 400 y no guardan nada")
    void soloPdf() throws Exception {
        String g = gestor();
        int antes = jdbc.queryForObject("select count(*) from documento_respaldo_proyecto", Integer.class);
        byte[] png = {(byte) 0x89, 'P', 'N', 'G', 0x0D, 0x0A, 0x1A, 0x0A, 0, 0};
        subir(SAUZAL, g, "OTRO", null, new MockMultipartFile("archivo", "foto.png", "image/png", png))
                .andExpect(status().isBadRequest());
        subir(SAUZAL, g, "OTRO", null, new MockMultipartFile("archivo", "falso.pdf", "application/pdf",
                "no es un pdf".getBytes(StandardCharsets.UTF_8))).andExpect(status().isBadRequest());
        subir(SAUZAL, g, "CERTIFICADO_SUNARP", null, pdfFicticio("x")).andExpect(status().isBadRequest());
        assertThat(jdbc.queryForObject("select count(*) from documento_respaldo_proyecto", Integer.class)).isEqualTo(antes);
    }

    // ------------------------------------------------------------------ seguridad por rol (RN)

    @Test
    @DisplayName("RN: asesor común, revisor, comprador y especialista reciben 403 al crear, editar, subir o eliminar")
    void sinPermiso403() throws Exception {
        // Un documento real de la prueba para intentar eliminarlo.
        long id = cuerpo(subir(SAUZAL, gestor(), "OTRO", "Doc de prueba", pdfFicticio("Ficticio")).andExpect(status().isOk()))
                .get("documentos").get(0).get("id").asLong();
        String antes = jdbc.queryForObject("select coalesce(partida_registral, '-') from proyecto where codigo = ?",
                String.class, SAUZAL);
        for (String cuenta : new String[] {"asesor-02", "revisor-01", "comprador-01", "especialista-01", "propietario-01"}) {
            String t = token(cuenta);
            putJson(respaldo(SAUZAL), t, DATOS).andExpect(status().isForbidden());
            subir(SAUZAL, t, "OTRO", null, pdfFicticio("Intento")).andExpect(status().isForbidden());
            mvc.perform(delete(respaldo(SAUZAL) + "/documentos/" + id).header("Authorization", t))
                    .andExpect(status().isForbidden());
        }
        // Sin sesión: 401.
        putJson(respaldo(SAUZAL), null, DATOS).andExpect(status().isUnauthorized());
        subir(SAUZAL, null, "OTRO", null, pdfFicticio("Intento")).andExpect(status().isUnauthorized());
        // Nada cambió.
        assertThat(jdbc.queryForObject("select coalesce(partida_registral, '-') from proyecto where codigo = ?",
                String.class, SAUZAL)).isEqualTo(antes);
        assertThat(jdbc.queryForObject("select count(*) from documento_respaldo_proyecto where id = ?", Integer.class, id))
                .isEqualTo(1);
        mvc.perform(delete(respaldo(SAUZAL) + "/documentos/" + id).header("Authorization", gestor())).andExpect(status().isOk());
    }

    @Test
    @DisplayName("RN: el comprador no lee la vista del equipo; el asesor común sí, pero sin poder editar")
    void lecturaDelEquipo() throws Exception {
        mvc.perform(get(respaldo(CARHUAZ)).header("Authorization", comprador())).andExpect(status().isForbidden());
        mvc.perform(get(respaldo(CARHUAZ))).andExpect(status().isUnauthorized());
        mvc.perform(get(respaldo(CARHUAZ)).header("Authorization", token("asesor-02")))
                .andExpect(status().isOk()).andExpect(jsonPath("$.puedeEditar").value(false));
        mvc.perform(get(respaldo(CARHUAZ)).header("Authorization", token("asesor-01")))
                .andExpect(status().isOk()).andExpect(jsonPath("$.puedeEditar").value(true));
    }

    // ------------------------------------------------------------------ vista de confianza del comprador

    @Test
    @DisplayName("RF48: el portal muestra el respaldo legal; sin sesión, partida oculta y documentos que piden sesión")
    void vistaPublica() throws Exception {
        String g = gestor();
        putJson(respaldo(VENTISCA), g, DATOS).andExpect(status().isOk());
        long id = cuerpo(subir(VENTISCA, g, "PARTIDA_REGISTRAL", "Certificado de prueba", pdfFicticio("Ficticio"))
                .andExpect(status().isOk())).get("documentos").get(0).get("id").asLong();

        // Sin sesión: metadatos visibles, partida parcialmente oculta y documentos listados que piden sesión.
        JsonNode anon = cuerpo(mvc.perform(get("/api/v1/publico/proyectos/" + VENTISCA)).andExpect(status().isOk()))
                .get("respaldoLegal");
        assertThat(anon.get("disponible").asBoolean()).isTrue();
        assertThat(anon.get("partidaRegistral").asString()).isEqualTo("1111••••");
        assertThat(anon.get("partidaOculta").asBoolean()).isTrue();
        assertThat(anon.get("habilitacionDenominacion").asString()).isEqualTo("Habilitación de prueba");
        assertThat(anon.get("numeroManzanas").asInt()).isEqualTo(4);
        assertThat(anon.get("documentosRequierenSesion").asBoolean()).isTrue();
        assertThat(anon.get("puedeEditar").asBoolean()).isFalse();
        assertThat(anon.get("documentos")).hasSize(1);
        assertThat(anon.toString()).doesNotContain("11112099");
        mvc.perform(get(respaldo(VENTISCA) + "/documentos/" + id)).andExpect(status().isUnauthorized());

        // Con sesión de comprador: partida completa y el documento se abre (el proyecto se ve en el portal).
        String c = comprador();
        JsonNode conSesion = cuerpo(mvc.perform(get("/api/v1/publico/proyectos/" + VENTISCA).header("Authorization", c))
                .andExpect(status().isOk())).get("respaldoLegal");
        assertThat(conSesion.get("partidaRegistral").asString()).isEqualTo("11112099");
        assertThat(conSesion.get("documentosRequierenSesion").asBoolean()).isFalse();
        mvc.perform(get(respaldo(VENTISCA) + "/documentos/" + id).header("Authorization", c))
                .andExpect(status().isOk()).andExpect(content().contentType(MediaType.APPLICATION_PDF));

        // La ficha de un lote ofrecido del proyecto trae el mismo bloque.
        String clave = jdbc.queryForObject("select l.manzana || '-' || l.numero from lote_proyecto l join proyecto p "
                + "on p.id = l.proyecto_id where p.codigo = ? and l.publicado = true and l.caso_codigo is null "
                + "and l.sufijo = '' order by l.manzana, l.numero limit 1", String.class, VENTISCA);
        JsonNode lote = cuerpo(mvc.perform(get("/api/v1/publico/proyectos/" + VENTISCA + "/lotes/" + clave))
                .andExpect(status().isOk())).get("respaldoLegal");
        assertThat(lote.get("habilitacionDenominacion").asString()).isEqualTo("Habilitación de prueba");
        assertThat(lote.get("partidaOculta").asBoolean()).isTrue();

        mvc.perform(delete(respaldo(VENTISCA) + "/documentos/" + id).header("Authorization", g)).andExpect(status().isOk());
        putJson(respaldo(VENTISCA), g, "{}").andExpect(status().isOk());
    }

    @Test
    @DisplayName("RF48: un proyecto sin datos registrales muestra el estado neutro, sin inventar nada")
    void estadoNeutro() throws Exception {
        putJson(respaldo(VENTISCA), gestor(), "{}").andExpect(status().isOk());
        JsonNode r = cuerpo(mvc.perform(get("/api/v1/publico/proyectos/" + VENTISCA)).andExpect(status().isOk()))
                .get("respaldoLegal");
        assertThat(r.get("disponible").asBoolean()).isFalse();
        assertThat(r.get("partidaRegistral").isNull()).isTrue();
        assertThat(r.get("estadoLegal").isNull()).isTrue();
        assertThat(r.get("estadoLegalEtiqueta").isNull()).isTrue();
        assertThat(r.get("documentos")).isEmpty();
    }

    @Test
    @DisplayName("RF48: el comprador no abre documentos de un proyecto que no se ve en el portal")
    void compradorProyectoNoVisible() throws Exception {
        long id = cuerpo(subir(CARHUAZ, gestor(), "OTRO", null, pdfFicticio("Ficticio")).andExpect(status().isOk()))
                .get("documentos").get(0).get("id").asLong();
        boolean visible = mvc.perform(get("/api/v1/publico/proyectos/" + CARHUAZ)).andReturn().getResponse()
                .getStatus() == 200;
        mvc.perform(get(respaldo(CARHUAZ) + "/documentos/" + id).header("Authorization", comprador()))
                .andExpect(visible ? status().isOk() : status().isNotFound());
        // El equipo sí lo abre.
        mvc.perform(get(respaldo(CARHUAZ) + "/documentos/" + id).header("Authorization", revisor())).andExpect(status().isOk());
        mvc.perform(delete(respaldo(CARHUAZ) + "/documentos/" + id).header("Authorization", gestor())).andExpect(status().isOk());
    }

    // ------------------------------------------------------------------ migración V28

    @Test
    @DisplayName("V28: las restricciones de la base rechazan partida, estado legal, área, manzanas y tipo inválidos")
    void migracionV28() {
        assertThat(jdbc.queryForObject("select count(*) from flyway_schema_history where version = '28' and success = true",
                Integer.class)).isEqualTo(1);
        String[] invalidos = {
                "update proyecto set partida_registral = '1110819A' where codigo = 'altos-de-ventisca'",
                "update proyecto set partida_registral = '1234' where codigo = 'altos-de-ventisca'",
                "update proyecto set estado_legal = 'SANEADO' where codigo = 'altos-de-ventisca'",
                "update proyecto set area_total_m2 = 0 where codigo = 'altos-de-ventisca'",
                "update proyecto set numero_manzanas = 0 where codigo = 'altos-de-ventisca'",
                "insert into documento_respaldo_proyecto (proyecto_id, tipo, nombre, archivo_id, cargado_en) "
                        + "select id, 'COPIA', 'x', 'no-existe', current_timestamp from proyecto where codigo = 'altos-de-ventisca'"};
        for (String sql : invalidos) {
            assertThatThrownBy(() -> jdbc.update(sql)).as(sql).isInstanceOf(org.springframework.dao.DataAccessException.class);
        }
    }
}
