package pe.trustinmuebles;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.DefaultApplicationArguments;
import org.springframework.context.ApplicationContext;
import org.springframework.core.annotation.AnnotationAwareOrderComparator;
import org.springframework.test.context.TestPropertySource;
import tools.jackson.databind.JsonNode;

/**
 * v2.0 (cierre de la demo): con {@code app.demo.ejemplos-v2} la semilla deja cada función de las tandas 1 a 4 visible en
 * la demostración: una llamada para hoy de asesor-01 (alerta del día, RF37) y posiciones de EJEMPLO en lotes de Altos de
 * Ventisca, proyecto ficticio (filtro por posición, RF49). Corre en su propia base en memoria, para no cambiar los datos
 * de las demás pruebas (que parten con los ejemplos apagados).
 */
@TestPropertySource(properties = {"app.demo.ejemplos-v2=true",
        "spring.datasource.url=jdbc:h2:mem:demo-${random.uuid};MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;"
                + "DEFAULT_NULL_ORDERING=HIGH;DB_CLOSE_DELAY=-1"})
class DemoSemillaTest extends BaseApiTest {
    static final String VENTISCA = "altos-de-ventisca";
    static final String CARHUAZ = "sol-de-carhuaz-iv-etapa";

    @Autowired ApplicationContext contexto;

    int lotesConPosicion(String proyecto) {
        return jdbc.queryForObject("select count(*) from lote_proyecto l join proyecto p on p.id = l.proyecto_id "
                + "where p.codigo = ? and l.posicion is not null", Integer.class, proyecto);
    }

    JsonNode leerJson(String ruta, String auth) throws Exception {
        var req = get(ruta);
        if (auth != null) req.header("Authorization", auth);
        return json.readTree(mvc.perform(req).andExpect(status().isOk()).andReturn().getResponse()
                .getContentAsString(StandardCharsets.UTF_8));
    }

    @Test
    @DisplayName("RF37: asesor-01 entra y la alerta del día muestra la llamada de hoy del interesado de ejemplo")
    void llamadaDeHoy() throws Exception {
        JsonNode dia = leerJson("/api/v1/interesados/mi-dia", token("asesor-01"));
        assertThat(dia.get("alerta").asBoolean()).isTrue();
        assertThat(dia.get("hoy").asString()).isEqualTo(LocalDate.now(ZoneId.of("America/Lima")).toString());
        assertThat(dia.get("hoyCitas")).isNotEmpty();
        assertThat(dia.get("hoyCitas").toString()).contains("LLAMADA", "Pedro");
        // La llamada es del contacto de ejemplo (@example.com) y está a cargo de asesor-01.
        assertThat(jdbc.queryForObject("select count(*) from cita c join interes i on i.id = c.interes_id "
                + "where i.contacto = 'pedro.decision@example.com' and c.asesor = 'asesor-01' and c.modalidad = 'LLAMADA' "
                + "and c.fecha_acordada = ?", Integer.class, java.sql.Date.valueOf(LocalDate.parse(dia.get("hoy").asString()))))
                .isEqualTo(1);
    }

    @Test
    @DisplayName("RF49: el filtro público por posición devuelve lotes de ejemplo de Altos de Ventisca y ninguno de LedCons")
    void filtroPorPosicion() throws Exception {
        assertThat(lotesConPosicion(VENTISCA)).isEqualTo(8);
        assertThat(lotesConPosicion(CARHUAZ)).as("nunca la posición de un lote real de LedCons").isZero();
        assertThat(jdbc.queryForObject("select count(*) from lote_proyecto l join proyecto p on p.id = l.proyecto_id "
                + "where p.codigo <> ? and l.posicion is not null", Integer.class, VENTISCA)).isZero();
        for (String posicion : List.of("esquina", "parque", "avenida")) {
            JsonNode r = leerJson("/api/v1/publico/inmuebles?posicion=" + posicion, null);
            assertThat(r.get("total").asInt()).as(posicion).isPositive();
            for (JsonNode i : r.get("items")) {
                assertThat(i.toString()).as(posicion).containsIgnoringCase(posicion.toUpperCase());
            }
        }
        // Las esquinas de ejemplo coinciden con la geometría de la semilla: A-1, A-6, A-12 y D-1.
        assertThat(jdbc.queryForList("select l.manzana || '-' || l.numero from lote_proyecto l join proyecto p "
                + "on p.id = l.proyecto_id where p.codigo = ? and l.posicion like '%ESQUINA%' order by l.manzana, l.numero",
                String.class, VENTISCA)).containsExactly("A-1", "A-6", "A-12", "D-1");
    }

    @Test
    @DisplayName("RF49: con posiciones, el export de lotes de Ventisca agrega la columna posicion; el de Sol de Carhuaz no cambia")
    void exportConPosicion() throws Exception {
        String ventisca = new String(mvc.perform(get("/api/v1/proyectos/" + VENTISCA + "/lotes/exportar.csv")
                .header("Authorization", token("asesor-01"))).andExpect(status().isOk()).andReturn().getResponse()
                .getContentAsByteArray(), StandardCharsets.UTF_8);
        assertThat(ventisca).contains("codigo_caso;posicion\r\n").contains("ESQUINA+PARQUE");
        String carhuaz = new String(mvc.perform(get("/api/v1/proyectos/" + CARHUAZ + "/lotes/exportar.csv")
                .header("Authorization", token("asesor-01"))).andExpect(status().isOk()).andReturn().getResponse()
                .getContentAsByteArray(), StandardCharsets.UTF_8);
        assertThat(carhuaz).doesNotContain("posicion");
    }

    @Test
    @DisplayName("La semilla de la demo es idempotente: un segundo arranque no duplica la llamada ni pisa posiciones editadas")
    void idempotente() throws Exception {
        // El equipo edita la posición de un lote de ejemplo y borra la de otro.
        String editar = "update lote_proyecto set posicion = ? where proyecto_id = (select id from proyecto where codigo = ?) "
                + "and manzana = ? and numero = ?";
        jdbc.update(editar, "AVENIDA", VENTISCA, "A", 1);
        jdbc.update(editar, null, VENTISCA, "B", 2);
        int citas = jdbc.queryForObject("select count(*) from cita", Integer.class);

        List<ApplicationRunner> runners = new java.util.ArrayList<>(contexto.getBeansOfType(ApplicationRunner.class).values());
        AnnotationAwareOrderComparator.sort(runners);
        for (ApplicationRunner r : runners) r.run(new DefaultApplicationArguments());

        assertThat(jdbc.queryForObject("select count(*) from cita", Integer.class)).isEqualTo(citas);
        assertThat(jdbc.queryForObject("select posicion from lote_proyecto where proyecto_id = (select id from proyecto "
                + "where codigo = ?) and manzana = 'A' and numero = 1", String.class, VENTISCA)).isEqualTo("AVENIDA");
        assertThat(jdbc.queryForObject("select posicion from lote_proyecto where proyecto_id = (select id from proyecto "
                + "where codigo = ?) and manzana = 'B' and numero = 2", String.class, VENTISCA)).isNull();
        // Restaura los datos de ejemplo para las demás pruebas de esta clase.
        jdbc.update(editar, "ESQUINA+PARQUE", VENTISCA, "A", 1);
        jdbc.update(editar, "PARQUE", VENTISCA, "B", 2);
    }

    @Test
    @DisplayName("Sin datos personales: todos los interesados de la semilla usan correos @example.com")
    void soloExampleCom() {
        assertThat(jdbc.queryForObject("select count(*) from interes", Integer.class)).isPositive();
        assertThat(jdbc.queryForObject("select count(*) from interes where contacto not like '%@example.com'",
                Integer.class)).isZero();
    }
}
