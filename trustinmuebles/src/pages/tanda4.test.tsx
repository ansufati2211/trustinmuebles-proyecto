import { describe, expect, it, vi } from "vitest";
import type { ReactElement } from "react";
import { renderToStaticMarkup } from "react-dom/server";
import { MemoryRouter } from "react-router";
import { RespaldoLegal } from "@/components/RespaldoLegal";
import { EditorRespaldoLegal, FormularioRespaldoLegal } from "@/components/EditorRespaldoLegal";
import type { RespaldoLegal as Respaldo } from "@/lib/types";

/*
 * v2.0 (tanda 4, RF48): pruebas de pantalla (dibujadas en el servidor, como las demás) del bloque «Respaldo legal» y del
 * editor del gestor. El bloque dibuja lo que recibe y, sin datos, el estado neutro; nada se inventa. Datos de prueba
 * ficticios o los metadatos no personales de referencia; ningún nombre, DNI ni teléfono.
 */

const porRuta: Record<string, unknown> = {};
vi.mock("@/lib/useApi", () => ({
  useApi: (ruta: string | null) => ({
    data: ruta === null ? null : porRuta[ruta] ?? null, loading: false, error: null, reload: () => {}, setData: () => {},
  }),
}));

const dibujar = (el: ReactElement) => renderToStaticMarkup(<MemoryRouter>{el}</MemoryRouter>);

const vacio: Respaldo = {
  disponible: false, partidaRegistral: null, partidaOculta: false, zonaRegistral: null, habilitacionDenominacion: null,
  habilitacionEntidad: null, habilitacionResolucion: null, habilitacionFecha: null, usoAprobado: null, areaTotalHa: null,
  areaTotalM2: null, numeroManzanas: null, estadoLegal: null, estadoLegalEtiqueta: null, documentos: [],
  documentosRequierenSesion: false, puedeEditar: false,
};
const datos: Respaldo = {
  ...vacio, disponible: true, partidaRegistral: "11108196", zonaRegistral: "XI – Ica",
  habilitacionDenominacion: "Sol de Carhuaz III y IV", habilitacionEntidad: "Municipalidad Provincial de Ica",
  habilitacionResolucion: "Res. N° 012-2025-SGOPC-GDUAT-MPI", usoAprobado: "Vivienda Residencial (RDM)",
  areaTotalHa: 64.4918, areaTotalM2: 644917.55, numeroManzanas: 148, estadoLegal: "HABILITACION_APROBADA",
  estadoLegalEtiqueta: "Habilitación urbana aprobada",
  documentos: [{ id: 5, tipo: "HABILITACION_URBANA", tipoEtiqueta: "Resolución de habilitación urbana",
    nombre: "Resolución de prueba", cargadoEn: "2026-12-01T15:00:00Z" }],
};

describe("RF48: bloque «Respaldo legal» para el comprador", () => {
  it("dibuja los metadatos que recibe: habilitación, partida, área, manzanas y uso", () => {
    const html = dibujar(<RespaldoLegal respaldo={datos} proyectoCodigo="sol-de-carhuaz-iv-etapa" conSesion />);
    expect(html).toContain('data-respaldo-legal="disponible"');
    expect(html).toContain('data-estado-legal="HABILITACION_APROBADA"');
    expect(html).toContain("Habilitación urbana aprobada");
    expect(html).toContain("Sol de Carhuaz III y IV");
    expect(html).toContain("N° 11108196");
    expect(html).toContain("XI – Ica");
    expect(html).toContain("64.4918 Has (644,917.55 m²)");
    expect(html).toContain(">148<");
    expect(html).toContain("Vivienda Residencial (RDM)");
    expect(html).toContain("Municipalidad Provincial de Ica, Res. N° 012-2025-SGOPC-GDUAT-MPI");
    expect(html).toContain("no emite ni genera documentos de SUNARP");
    expect(html).not.toContain("no disponible");
  });

  it("sin datos: estado neutro, sin inventar nada", () => {
    for (const r of [null, undefined, vacio]) {
      const html = dibujar(<RespaldoLegal respaldo={r} proyectoCodigo="p" conSesion={false} />);
      expect(html).toContain('data-respaldo-legal="no-disponible"');
      expect(html).toContain("Información registral no disponible");
      expect(html).not.toContain("data-dato=");
      expect(html).not.toContain("data-estado-legal");
      expect(html).not.toContain("data-documento-respaldo");
    }
  });

  it("solo muestra las filas que tienen dato", () => {
    const html = dibujar(<RespaldoLegal respaldo={{ ...vacio, disponible: true, numeroManzanas: 12 }} proyectoCodigo="p" conSesion={false} />);
    expect(html.match(/data-dato="/g)).toHaveLength(1);
    expect(html).toContain('data-dato="manzanas"');
    expect(html).not.toContain("data-estado-legal");
  });

  it("con sesión, el documento se abre; sin sesión, la partida va oculta y el documento pide iniciar sesión", () => {
    const con = dibujar(<RespaldoLegal respaldo={datos} proyectoCodigo="p" conSesion />);
    expect(con).toContain('data-ver-respaldo="5"');
    expect(con).not.toContain("data-requiere-sesion");

    const sin = dibujar(<RespaldoLegal respaldo={{ ...datos, partidaRegistral: "1110••••", partidaOculta: true, documentosRequierenSesion: true }}
      proyectoCodigo="p" conSesion={false} />);
    expect(sin).toContain("N° 1110••••");
    expect(sin).not.toContain("11108196");
    expect(sin).toContain("se muestra completo al iniciar sesión");
    expect(sin).toContain("data-requiere-sesion");
    expect(sin).toContain('href="/login"');
    expect(sin).not.toContain("data-ver-respaldo");
  });
});

describe("RF48: editor del equipo", () => {
  it("el gestor (puedeEditar) ve el formulario, la subida de PDF y eliminar", () => {
    porRuta["/proyectos/p/respaldo-legal"] = { ...datos, puedeEditar: true };
    const html = dibujar(<EditorRespaldoLegal proyectoCodigo="p" alGuardar={() => {}} />);
    expect(html).toContain("data-editor-respaldo");
    expect(html).toContain("data-guardar-respaldo");
    expect(html).toContain("data-subir-respaldo");
    expect(html).toContain('data-eliminar-respaldo="5"');
    expect(html).toContain('accept="application/pdf,.pdf"');
    expect(html).toContain("No escribas nombres, DNI ni teléfonos");
  });

  it("el asesor común y el revisor solo leen: sin formulario ni botones de cambio", () => {
    porRuta["/proyectos/p/respaldo-legal"] = { ...datos, puedeEditar: false };
    const html = dibujar(<EditorRespaldoLegal proyectoCodigo="p" alGuardar={() => {}} />);
    expect(html).toContain("data-solo-lectura");
    expect(html).toContain("Solo el gestor o la coordinación cargan el respaldo legal");
    expect(html).not.toContain("data-editor-respaldo");
    expect(html).not.toContain("data-subir-respaldo");
    expect(html).not.toContain("data-eliminar-respaldo");
  });

  it("el formulario arranca con los datos guardados", () => {
    const html = dibujar(<FormularioRespaldoLegal respaldo={{ ...datos, puedeEditar: true }} proyectoCodigo="p" alCambiar={() => {}} />);
    expect(html).toContain('value="11108196"');
    expect(html).toContain('value="148"');
    expect(html).toContain('value="HABILITACION_APROBADA" selected');
  });
});
