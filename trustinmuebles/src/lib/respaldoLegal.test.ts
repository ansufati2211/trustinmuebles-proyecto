import { describe, expect, it } from "vitest";
import {
  areaTotal, cuerpoRespaldo, esPdf, filasRespaldo, formDe, hayRespaldo, leerNumero, rutaDocumentoRespaldo,
  rutaRespaldoLegal, validarRespaldo,
} from "./respaldoLegal";
import type { RespaldoLegal } from "./types";

/* v2.0 (tanda 4, RF48): lógica del respaldo legal sin React. Solo metadatos no personales. */

const vacio: RespaldoLegal = {
  disponible: false, partidaRegistral: null, partidaOculta: false, zonaRegistral: null, habilitacionDenominacion: null,
  habilitacionEntidad: null, habilitacionResolucion: null, habilitacionFecha: null, usoAprobado: null, areaTotalHa: null,
  areaTotalM2: null, numeroManzanas: null, estadoLegal: null, estadoLegalEtiqueta: null, documentos: [],
  documentosRequierenSesion: false, puedeEditar: false,
};
const carhuaz: RespaldoLegal = {
  ...vacio, disponible: true, partidaRegistral: "11108196", zonaRegistral: "XI – Ica",
  habilitacionDenominacion: "Sol de Carhuaz III y IV", habilitacionEntidad: "Municipalidad Provincial de Ica",
  habilitacionResolucion: "Res. N° 012-2025-SGOPC-GDUAT-MPI", usoAprobado: "Vivienda Residencial (RDM)",
  areaTotalHa: 64.4918, areaTotalM2: 644917.55, numeroManzanas: 148, estadoLegal: "HABILITACION_APROBADA",
  estadoLegalEtiqueta: "Habilitación urbana aprobada",
};

describe("RF48: datos del respaldo legal", () => {
  it("rutas de la API", () => {
    expect(rutaRespaldoLegal("sol de carhuaz")).toBe("/proyectos/sol%20de%20carhuaz/respaldo-legal");
    expect(rutaDocumentoRespaldo("p", 7)).toBe("/proyectos/p/respaldo-legal/documentos/7");
  });

  it("sin respaldo o sin datos: no hay nada que mostrar", () => {
    expect(hayRespaldo(null)).toBe(false);
    expect(hayRespaldo(undefined)).toBe(false);
    expect(hayRespaldo(vacio)).toBe(false);
    expect(hayRespaldo(carhuaz)).toBe(true);
  });

  it("área total en Has y m², o solo la que haya", () => {
    expect(areaTotal(carhuaz)).toBe("64.4918 Has (644,917.55 m²)");
    expect(areaTotal({ areaTotalHa: null, areaTotalM2: 1200 })).toBe("1,200 m²");
    expect(areaTotal({ areaTotalHa: null, areaTotalM2: null })).toBeNull();
  });

  it("filas en orden y sin las vacías", () => {
    const f = filasRespaldo(carhuaz);
    expect(f.map((x) => x.clave)).toEqual(["habilitacion", "resolucion", "partida", "zona", "uso", "area", "manzanas"]);
    expect(f.find((x) => x.clave === "partida")?.valor).toBe("N° 11108196");
    expect(f.find((x) => x.clave === "resolucion")?.valor).toBe("Municipalidad Provincial de Ica, Res. N° 012-2025-SGOPC-GDUAT-MPI");
    expect(filasRespaldo({ ...vacio, disponible: true, numeroManzanas: 3 }).map((x) => x.clave)).toEqual(["manzanas"]);
  });
});

describe("RF48: formulario del gestor", () => {
  it("lee números con coma o punto y separador de miles", () => {
    expect(leerNumero("")).toBeNull();
    expect(leerNumero("64,4918")).toBe(64.4918);
    expect(leerNumero("644,917.55")).toBe(644917.55);
    expect(leerNumero("644917.55")).toBe(644917.55);
    expect(Number.isNaN(leerNumero("abc"))).toBe(true);
  });

  it("los datos reales de referencia son válidos y el cuerpo los manda tal cual", () => {
    const f = formDe(carhuaz);
    expect(validarRespaldo(f, "2026-12-05")).toEqual({});
    expect(cuerpoRespaldo(f)).toMatchObject({ partidaRegistral: "11108196", areaTotalHa: 64.4918, areaTotalM2: 644917.55,
      numeroManzanas: 148, estadoLegal: "HABILITACION_APROBADA", habilitacionFecha: null });
  });

  it("rechaza partida mal escrita, áreas que no coinciden, manzanas inválidas y fecha futura", () => {
    const e = validarRespaldo({ ...formDe(carhuaz), partidaRegistral: "1110819", areaTotalM2: "600000", numeroManzanas: "0",
      habilitacionFecha: "2027-01-01" }, "2026-12-05");
    expect(Object.keys(e).sort()).toEqual(["areaTotalM2", "habilitacionFecha", "numeroManzanas", "partidaRegistral"]);
  });

  it("vacío borra el dato (null) y una partida oculta no se vuelve a mandar", () => {
    const c = cuerpoRespaldo(formDe(vacio));
    expect(Object.values(c).every((v) => v === null)).toBe(true);
    expect(formDe({ ...carhuaz, partidaRegistral: "1110••••", partidaOculta: true }).partidaRegistral).toBe("");
  });

  it("solo PDF", () => {
    expect(esPdf({ name: "certificado.pdf", type: "application/pdf" })).toBe(true);
    expect(esPdf({ name: "foto.jpg", type: "image/jpeg" })).toBe(false);
  });
});
