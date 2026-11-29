import type { EtapaEmbudo, EtapaInteres } from "./interes";

/*
 * v2.0 (tanda 3): panel visual del asesor (RF33) y reporte por asesor con export a Excel (RF34). Solo presentación: el
 * servidor decide el alcance (RN28) y responde 403 si un asesor común pide los números de otro.
 */

// ------------------------------------------------------------------ tipos (iguales a ReporteAsesorDtos)

export interface AlcanceReporte { cuenta: string; veTodo: boolean; asesor: string | null; asesores: string[] }

export interface PanelAsesor {
  alcance: AlcanceReporte; hoy: string; interesadosAsignados: number; sinAsignar: number | null; citasHoy: number;
  citasSemana: number; embudo: EtapaEmbudo[]; lotesSeparados: number; lotesVendidos: number;
  seguimientosPendientes: number; seguimientosVencidos: number;
}

export type Resultado = "EN_SEGUIMIENTO" | "SEPARADO" | "VENDIDO" | "LIBERADO" | "DESCARTADO";

export interface FilaReporte {
  asesor: string; codigo: string; etapa: EtapaInteres; etapaEtiqueta: string; ultimaAccion: string | null;
  resultado: Resultado; resultadoEtiqueta: string; citasRealizadas: number;
}

export interface TotalAsesor {
  asesor: string; atendidos: number; citasRealizadas: number; separados: number; vendidos: number; liberados: number;
  descartados: number;
}

export interface ReporteAsesor {
  alcance: AlcanceReporte; desde: string; hasta: string; filas: FilaReporte[]; porAsesor: TotalAsesor[];
  atendidos: number; citasRealizadas: number;
}

// ------------------------------------------------------------------ rangos

export type Atajo = "diario" | "semanal" | "mensual";

export const ATAJOS: { valor: Atajo; etiqueta: string }[] = [
  { valor: "diario", etiqueta: "Hoy" },
  { valor: "semanal", etiqueta: "Esta semana" },
  { valor: "mensual", etiqueta: "Este mes" },
];

export interface Rango { desde: string; hasta: string }

const partes = (iso: string) => iso.split("-").map(Number) as [number, number, number];
const aIso = (f: Date) => f.toISOString().slice(0, 10);

/**
 * El rango de un atajo, contado desde {@code hoy} (AAAA-MM-DD, hora de Lima): diario es hoy; semanal, de lunes a
 * domingo de esta semana; mensual, del día 1 al último día del mes.
 */
export function rangoDe(atajo: Atajo, hoy: string): Rango {
  const [a, m, d] = partes(hoy);
  if (atajo === "diario") return { desde: hoy, hasta: hoy };
  if (atajo === "semanal") {
    const dia = new Date(Date.UTC(a, m - 1, d)).getUTCDay(); // 0 = domingo
    const desdeLunes = (dia + 6) % 7;
    return { desde: aIso(new Date(Date.UTC(a, m - 1, d - desdeLunes))), hasta: aIso(new Date(Date.UTC(a, m - 1, d - desdeLunes + 6))) };
  }
  return { desde: aIso(new Date(Date.UTC(a, m - 1, 1))), hasta: aIso(new Date(Date.UTC(a, m, 0))) };
}

/** Rango máximo que acepta el servidor. */
export const DIAS_MAXIMOS = 366;

/** Mismo criterio que el servidor: «hasta» igual o posterior a «desde» y no más de 366 días. null: el rango sirve. */
export function validarRango(r: Rango): string | null {
  if (!/^\d{4}-\d{2}-\d{2}$/.test(r.desde) || !/^\d{4}-\d{2}-\d{2}$/.test(r.hasta)) return "Elige las dos fechas.";
  const [a1, m1, d1] = partes(r.desde);
  const [a2, m2, d2] = partes(r.hasta);
  const dias = (Date.UTC(a2, m2 - 1, d2) - Date.UTC(a1, m1 - 1, d1)) / 86_400_000;
  if (dias < 0) return "La fecha final debe ser igual o posterior a la inicial.";
  if (dias >= DIAS_MAXIMOS) return `El rango no puede pasar de ${DIAS_MAXIMOS} días.`;
  return null;
}

// ------------------------------------------------------------------ rutas

const consulta = (p: Record<string, string | null | undefined>) => {
  const q = new URLSearchParams();
  for (const [k, v] of Object.entries(p)) if (v) q.set(k, v);
  const s = q.toString();
  return s ? `?${s}` : "";
};

/** El tablero; {@code asesor} solo lo manda un coordinador que filtra (vacío: consolidado o el propio). */
export const rutaPanel = (asesor?: string | null) => `/interesados/panel${consulta({ asesor })}`;

export const rutaReporte = (r: Rango, asesor?: string | null) =>
  `/interesados/reporte${consulta({ desde: r.desde, hasta: r.hasta, asesor })}`;

/** El CSV con exactamente el mismo alcance y los mismos filtros que el reporte en pantalla. */
export const rutaExportarReporte = (r: Rango, asesor?: string | null) =>
  rutaReporte(r, asesor).replace(/^\/interesados\/reporte/, "/interesados/reporte/exportar.csv");

export const nombreArchivoReporte = (r: Rango, asesor?: string | null) =>
  `reporte-asesor-${asesor || "todos"}-${r.desde}_${r.hasta}.csv`;

// ------------------------------------------------------------------ textos

/** Qué números se ven: los propios, los de un asesor elegido o el consolidado. */
export function textoAlcance(a: AlcanceReporte | null | undefined): string {
  if (!a) return "";
  if (!a.veTodo) return `Tus números (${a.cuenta}).`;
  return a.asesor ? `Números de ${a.asesor}.` : "Consolidado de todos los asesores.";
}

export const plural = (n: number, uno: string, varios: string) => `${n} ${n === 1 ? uno : varios}`;

/** Porcentaje de la barra del embudo, respecto de la etapa con más interesados (la más llena va al 100 %). */
export function anchoEmbudo(etapas: Pick<EtapaEmbudo, "cantidad">[], cantidad: number): number {
  const max = Math.max(0, ...etapas.map((e) => e.cantidad));
  return max === 0 ? 0 : Math.round((cantidad / max) * 100);
}

/** Color del resultado (tokens de la paleta: verde, dorado y los de estado del lote). */
export const TONO_RESULTADO: Record<Resultado, string> = {
  EN_SEGUIMIENTO: "bg-secondary text-foreground",
  SEPARADO: "bg-lote-separado-suave text-lote-separado-tinta",
  VENDIDO: "bg-lote-vendido-suave text-lote-vendido-tinta",
  LIBERADO: "bg-lote-disponible-suave text-lote-disponible-tinta",
  DESCARTADO: "bg-sem-gris-suave text-sem-gris-tinta",
};
