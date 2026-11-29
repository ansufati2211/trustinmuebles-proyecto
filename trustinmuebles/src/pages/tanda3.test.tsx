import { describe, expect, it, vi } from "vitest";
import type { ReactElement } from "react";
import { renderToStaticMarkup } from "react-dom/server";
import { MemoryRouter } from "react-router";
import PanelAsesorPagina, { FiltroAsesor, TablaReporte, TableroAsesor } from "@/pages/PanelAsesor";
import { ETAPAS } from "@/lib/interes";
import type { AlcanceReporte, PanelAsesor, ReporteAsesor } from "@/lib/reportes";

/*
 * v2.0 (tanda 3): pruebas de pantalla (dibujadas en el servidor, como las demás) del panel del asesor (RF33) y del
 * reporte por asesor (RF34), con el alcance de RN28: lo que se ve es lo que manda el servidor para esa cuenta.
 */

const porRuta: Record<string, unknown> = {};
vi.mock("@/lib/useApi", () => ({
  useApi: (ruta: string | null) => ({
    data: ruta === null ? null : porRuta[ruta] ?? null, loading: false, error: null, reload: () => {}, setData: () => {},
  }),
}));
vi.mock("@/lib/auth", () => ({ useAuth: () => ({ usuario: null, logout: () => {} }) }));

const dibujar = (el: ReactElement) => renderToStaticMarkup(<MemoryRouter>{el}</MemoryRouter>);
const nada = () => {};

const propio = (cuenta: string): AlcanceReporte => ({ cuenta, veTodo: false, asesor: cuenta, asesores: [] });
const coordinacion: AlcanceReporte = { cuenta: "asesor-01", veTodo: true, asesor: null, asesores: ["asesor-01", "asesor-02", "asesor-03"] };

const embudo = (n: Partial<Record<string, number>>) =>
  ETAPAS.map((e) => ({ etapa: e.valor, etiqueta: e.etiqueta, cantidad: n[e.valor] ?? 0, porcentaje: 0 }));

const panel = (extra: Partial<PanelAsesor> = {}): PanelAsesor => ({
  alcance: propio("asesor-02"), hoy: "2026-11-29", interesadosAsignados: 7, sinAsignar: null, citasHoy: 2, citasSemana: 5,
  embudo: embudo({ CONTACTADO: 3, CITA_AGENDADA: 2, SEPARACION: 1, VENTA: 1 }), lotesSeparados: 1, lotesVendidos: 1,
  seguimientosPendientes: 4, seguimientosVencidos: 1, ...extra,
});

const reporte = (extra: Partial<ReporteAsesor> = {}): ReporteAsesor => ({
  alcance: propio("asesor-02"), desde: "2026-11-23", hasta: "2026-11-29",
  filas: [
    { asesor: "asesor-02", codigo: "IN-000031", etapa: "SEPARACION", etapaEtiqueta: "Separación", ultimaAccion: "2026-11-28",
      resultado: "SEPARADO", resultadoEtiqueta: "Separado", citasRealizadas: 1 },
    { asesor: "asesor-02", codigo: "IN-000040", etapa: "DESCARTADO", etapaEtiqueta: "Descartado", ultimaAccion: "2026-11-24",
      resultado: "DESCARTADO", resultadoEtiqueta: "Descartado", citasRealizadas: 0 },
  ],
  porAsesor: [{ asesor: "asesor-02", atendidos: 2, citasRealizadas: 1, separados: 1, vendidos: 0, liberados: 0, descartados: 1 }],
  atendidos: 2, citasRealizadas: 1, ...extra,
});

const indicador = (html: string, dato: string) => {
  const m = html.match(new RegExp(`data-indicador="${dato}"[\\s\\S]*?<span class="cifras[^"]*">(\\d+)</span>`));
  return m ? Number(m[1]) : NaN;
};

describe("RF33: tablero del asesor", () => {
  it("el asesor ve sus cifras, el embudo de las 9 etapas y ningún filtro de asesor", () => {
    const html = dibujar(<TableroAsesor panel={panel()} asesor="" alElegir={nada} />);
    expect(html).toContain("Tus números (asesor-02).");
    expect(indicador(html, "asignados")).toBe(7);
    expect(indicador(html, "citas-hoy")).toBe(2);
    expect(indicador(html, "citas-semana")).toBe(5);
    expect(indicador(html, "separados")).toBe(1);
    expect(indicador(html, "vendidos")).toBe(1);
    expect(indicador(html, "pendientes")).toBe(4);
    expect(html).toContain("1 vencido");
    expect(html.match(/data-etapa="/g)).toHaveLength(9);
    expect(html).toContain("7 interesados");
    expect(html).not.toContain("data-filtro-asesor");
    expect(html).not.toContain("sin asignar");
  });

  it("otro asesor ve otras cifras (las que el servidor le manda a su cuenta)", () => {
    const html = dibujar(<TableroAsesor panel={panel({ alcance: propio("asesor-03"), interesadosAsignados: 1, citasHoy: 0 })} asesor="" alElegir={nada} />);
    expect(html).toContain("Tus números (asesor-03).");
    expect(indicador(html, "asignados")).toBe(1);
    expect(indicador(html, "citas-hoy")).toBe(0);
    expect(html).not.toContain("asesor-02");
  });

  it("el coordinador ve el consolidado, los sin asignar y el filtro con los asesores", () => {
    const html = dibujar(<TableroAsesor panel={panel({ alcance: coordinacion, interesadosAsignados: 20, sinAsignar: 3 })} asesor="" alElegir={nada} />);
    expect(html).toContain("Consolidado de todos los asesores.");
    expect(indicador(html, "asignados")).toBe(20);
    expect(html).toContain("3 sin asignar en la bandeja");
    expect(html).toContain("data-filtro-asesor");
    expect(html).toContain("Todos los asesores");
    for (const a of coordinacion.asesores) expect(html).toContain(`<option value="${a}">${a}</option>`);
  });

  it("el filtro solo aparece para coordinación", () => {
    expect(dibujar(<FiltroAsesor alcance={propio("asesor-02")} valor="" alElegir={nada} />)).toBe("");
    expect(dibujar(<FiltroAsesor alcance={null} valor="" alElegir={nada} />)).toBe("");
    expect(dibujar(<FiltroAsesor alcance={coordinacion} valor="asesor-02" alElegir={nada} />)).toContain("data-filtro-asesor");
  });

  it("la página pide el tablero propio (sin asesor) y lo dibuja", () => {
    porRuta["/interesados/panel"] = panel();
    const html = dibujar(<PanelAsesorPagina />);
    expect(html).toContain("Mi panel");
    expect(html).toContain("Tus números (asesor-02).");
    expect(indicador(html, "asignados")).toBe(7);
  });
});

describe("RF34: reporte por asesor", () => {
  it("muestra a quién atendió por su código, la etapa, el resultado y las citas; sin nombres ni contactos", () => {
    const html = dibujar(<TablaReporte reporte={reporte()} alExportar={nada} />);
    expect(html).toContain('data-fila-reporte="IN-000031"');
    expect(html).toContain('data-fila-reporte="IN-000040"');
    expect(html).toContain("Separado");
    expect(html).toContain("Descartado");
    expect(html).toContain("2 interesados atendidos");
    expect(html).toContain("1 cita realizada");
    // La tabla (sin el aviso, que nombra lo que no lleva): ni columnas ni datos personales.
    const tabla = html.slice(html.indexOf("<table"));
    expect(tabla).not.toMatch(/@|Nombre|DNI|Teléfono|Celular|Contacto/);
    // Un solo asesor: sin tarjetas de totales por asesor.
    expect(html).not.toContain("data-totales-asesor");
    expect(html).toContain("Exportar a Excel");
  });

  it("el coordinador ve las filas y los totales de todos los asesores", () => {
    const html = dibujar(<TablaReporte reporte={reporte({
      alcance: coordinacion,
      filas: [...reporte().filas, { asesor: "asesor-03", codigo: "IN-000052", etapa: "VENTA", etapaEtiqueta: "Venta",
        ultimaAccion: "2026-11-27", resultado: "VENDIDO", resultadoEtiqueta: "Vendido", citasRealizadas: 2 }],
      porAsesor: [...reporte().porAsesor, { asesor: "asesor-03", atendidos: 1, citasRealizadas: 2, separados: 0, vendidos: 1, liberados: 0, descartados: 0 }],
      atendidos: 3, citasRealizadas: 3,
    })} alExportar={nada} />);
    expect(html).toContain("Consolidado de todos los asesores.");
    expect(html).toContain('data-total-asesor="asesor-02"');
    expect(html).toContain('data-total-asesor="asesor-03"');
    expect(html).toContain('data-fila-reporte="IN-000052"');
    expect(html).toContain("3 interesados atendidos");
  });

  it("sin atendidos en el rango, lo dice y no deja exportar", () => {
    const html = dibujar(<TablaReporte reporte={reporte({ filas: [], porAsesor: [], atendidos: 0, citasRealizadas: 0 })} alExportar={nada} />);
    expect(html).toContain("Nadie atendido en estas fechas");
    expect(html).toMatch(/<button[^>]*disabled=""[^>]*data-exportar-reporte/);
  });
});
