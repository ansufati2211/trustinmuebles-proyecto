import { describe, expect, it } from "vitest";
import { claveDeRuta } from "./permisos";
import {
  anchoEmbudo, nombreArchivoReporte, rangoDe, rutaExportarReporte, rutaPanel, rutaReporte, textoAlcance, validarRango,
} from "./reportes";

/* v2.0 (tanda 3): lógica del panel del asesor (RF33) y del reporte por asesor con export a Excel (RF34). */

describe("RF34: atajos de periodo", () => {
  it("diario: solo hoy", () => {
    expect(rangoDe("diario", "2026-11-29")).toEqual({ desde: "2026-11-29", hasta: "2026-11-29" });
  });

  it("semanal: de lunes a domingo de la semana de hoy", () => {
    // 2026-11-29 es domingo; 2026-11-25, miércoles; 2026-11-23, lunes.
    expect(rangoDe("semanal", "2026-11-29")).toEqual({ desde: "2026-11-23", hasta: "2026-11-29" });
    expect(rangoDe("semanal", "2026-11-25")).toEqual({ desde: "2026-11-23", hasta: "2026-11-29" });
    expect(rangoDe("semanal", "2026-11-23")).toEqual({ desde: "2026-11-23", hasta: "2026-11-29" });
    // Una semana que cruza el mes y el año.
    expect(rangoDe("semanal", "2027-01-01")).toEqual({ desde: "2026-12-28", hasta: "2027-01-03" });
  });

  it("mensual: del día 1 al último del mes (también en febrero)", () => {
    expect(rangoDe("mensual", "2026-11-29")).toEqual({ desde: "2026-11-01", hasta: "2026-11-30" });
    expect(rangoDe("mensual", "2026-12-05")).toEqual({ desde: "2026-12-01", hasta: "2026-12-31" });
    expect(rangoDe("mensual", "2028-02-10")).toEqual({ desde: "2028-02-01", hasta: "2028-02-29" });
  });

  it("valida el rango como el servidor", () => {
    expect(validarRango({ desde: "2026-11-01", hasta: "2026-11-01" })).toBeNull();
    expect(validarRango({ desde: "2026-01-01", hasta: "2027-01-01" })).toBeNull(); // 365 días
    expect(validarRango({ desde: "2026-11-02", hasta: "2026-11-01" })).toMatch(/posterior/);
    expect(validarRango({ desde: "2025-01-01", hasta: "2026-11-01" })).toMatch(/366/);
    expect(validarRango({ desde: "", hasta: "2026-11-01" })).toMatch(/fechas/);
  });
});

describe("RF34 y RN28: rutas del reporte y del export", () => {
  const r = { desde: "2026-11-23", hasta: "2026-11-29" };

  it("el asesor común no manda asesor; el coordinador que filtra, sí", () => {
    expect(rutaPanel("")).toBe("/interesados/panel");
    expect(rutaPanel(null)).toBe("/interesados/panel");
    expect(rutaPanel("asesor-02")).toBe("/interesados/panel?asesor=asesor-02");
    expect(rutaReporte(r)).toBe("/interesados/reporte?desde=2026-11-23&hasta=2026-11-29");
    expect(rutaReporte(r, "asesor-02")).toBe("/interesados/reporte?desde=2026-11-23&hasta=2026-11-29&asesor=asesor-02");
  });

  it("el CSV lleva exactamente los mismos filtros que el reporte en pantalla", () => {
    for (const a of ["", "asesor-03"]) {
      const pantalla = rutaReporte(r, a);
      const csv = rutaExportarReporte(r, a);
      expect(csv.startsWith("/interesados/reporte/exportar.csv")).toBe(true);
      expect(csv.split("?")[1]).toBe(pantalla.split("?")[1]);
    }
    expect(nombreArchivoReporte(r, "")).toBe("reporte-asesor-todos-2026-11-23_2026-11-29.csv");
    expect(nombreArchivoReporte(r, "asesor-02")).toBe("reporte-asesor-asesor-02-2026-11-23_2026-11-29.csv");
  });

  it("«Mi panel» resalta Interesados en el menú", () => {
    expect(claveDeRuta("/panel")).toBe("interesados");
  });
});

describe("RF33: textos y embudo del tablero", () => {
  it("dice de quién son los números", () => {
    expect(textoAlcance({ cuenta: "asesor-02", veTodo: false, asesor: "asesor-02", asesores: [] })).toBe("Tus números (asesor-02).");
    expect(textoAlcance({ cuenta: "asesor-01", veTodo: true, asesor: null, asesores: ["asesor-02"] }))
      .toBe("Consolidado de todos los asesores.");
    expect(textoAlcance({ cuenta: "asesor-01", veTodo: true, asesor: "asesor-03", asesores: ["asesor-03"] }))
      .toBe("Números de asesor-03.");
    expect(textoAlcance(null)).toBe("");
  });

  it("la barra más llena va al 100 % y sin interesados todas en 0", () => {
    const e = [{ cantidad: 4 }, { cantidad: 2 }, { cantidad: 0 }];
    expect(anchoEmbudo(e, 4)).toBe(100);
    expect(anchoEmbudo(e, 2)).toBe(50);
    expect(anchoEmbudo(e, 0)).toBe(0);
    expect(anchoEmbudo([{ cantidad: 0 }], 0)).toBe(0);
  });
});
