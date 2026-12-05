import type { EstadoLegal, RespaldoLegal, TipoDocumentoRespaldo } from "./types";

/*
 * v2.0 (tanda 4, RF48): respaldo registral y legal del proyecto. Lógica sin React: rutas, textos, formato de las cifras y
 * el formulario del gestor con los mismos criterios que el servidor. Solo metadatos no personales: nunca nombres, DNI ni
 * teléfonos de titulares o representantes. El sistema no genera documentos de SUNARP ni de la municipalidad: solo
 * guarda y muestra los PDF que sube el gestor.
 */

const enc = encodeURIComponent;

/** GET (equipo) y PUT (gestor o coordinación) de los datos registrales. */
export const rutaRespaldoLegal = (codigo: string) => `/proyectos/${enc(codigo)}/respaldo-legal`;
/** POST multipart (tipo, nombre, archivo) de un documento de respaldo. */
export const rutaDocumentosRespaldo = (codigo: string) => `${rutaRespaldoLegal(codigo)}/documentos`;
/** GET del PDF (con sesión) y DELETE (gestor o coordinación) de un documento de respaldo. */
export const rutaDocumentoRespaldo = (codigo: string, id: number) => `${rutaDocumentosRespaldo(codigo)}/${id}`;

export const NO_DISPONIBLE = "Información registral no disponible";

export const ESTADOS_LEGALES: { valor: EstadoLegal; etiqueta: string }[] = [
  { valor: "RUSTICO", etiqueta: "Predio rústico (sin habilitación urbana)" },
  { valor: "HABILITACION_APROBADA", etiqueta: "Habilitación urbana aprobada" },
  { valor: "INSCRITO", etiqueta: "Habilitación urbana inscrita en el Registro de Predios" },
];

export const TIPOS_DOCUMENTO: { valor: TipoDocumentoRespaldo; etiqueta: string }[] = [
  { valor: "PARTIDA_REGISTRAL", etiqueta: "Certificado literal de la partida registral" },
  { valor: "HABILITACION_URBANA", etiqueta: "Resolución de habilitación urbana" },
  { valor: "OTRO", etiqueta: "Otro documento de respaldo" },
];

/** ¿Hay algo que mostrar? Sin respaldo o sin datos ni documentos: el estado neutro. */
export const hayRespaldo = (r: RespaldoLegal | null | undefined): r is RespaldoLegal => !!r && r.disponible;

const numero = (n: number, decimales: number) =>
  n.toLocaleString("es-PE", { minimumFractionDigits: 0, maximumFractionDigits: decimales });

/** «64.4918 Has (644,917.55 m²)», solo una de las dos, o null si no hay área. */
export function areaTotal(r: Pick<RespaldoLegal, "areaTotalHa" | "areaTotalM2">): string | null {
  const ha = r.areaTotalHa != null ? `${numero(r.areaTotalHa, 4)} Has` : null;
  const m2 = r.areaTotalM2 != null ? `${numero(r.areaTotalM2, 2)} m²` : null;
  if (ha && m2) return `${ha} (${m2})`;
  return ha ?? m2;
}

/** «Municipalidad Provincial de Ica, Res. N° 012-…»: entidad y resolución, juntas si están las dos. */
export function resolucion(r: Pick<RespaldoLegal, "habilitacionEntidad" | "habilitacionResolucion">): string | null {
  const partes = [r.habilitacionEntidad, r.habilitacionResolucion].filter((x): x is string => !!x && !!x.trim());
  return partes.length ? partes.join(", ") : null;
}

/** Filas que se muestran (en este orden); las vacías no aparecen. */
export function filasRespaldo(r: RespaldoLegal): { clave: string; etiqueta: string; valor: string }[] {
  const filas: { clave: string; etiqueta: string; valor: string | null }[] = [
    { clave: "habilitacion", etiqueta: "Habilitación urbana", valor: r.habilitacionDenominacion },
    { clave: "resolucion", etiqueta: "Resolución", valor: resolucion(r) },
    { clave: "partida", etiqueta: "Partida registral", valor: r.partidaRegistral ? `N° ${r.partidaRegistral}` : null },
    { clave: "zona", etiqueta: "Zona registral", valor: r.zonaRegistral },
    { clave: "uso", etiqueta: "Uso aprobado", valor: r.usoAprobado },
    { clave: "area", etiqueta: "Área total", valor: areaTotal(r) },
    { clave: "manzanas", etiqueta: "Manzanas", valor: r.numeroManzanas != null ? String(r.numeroManzanas) : null },
  ];
  return filas.filter((f): f is { clave: string; etiqueta: string; valor: string } => !!f.valor);
}

// ------------------------------------------------------------------------------------------------- formulario

export const MAX = { zona: 80, denominacion: 150, entidad: 150, resolucion: 120, uso: 120, nombre: 150, manzanas: 10_000 } as const;

/** El formulario guarda todo como texto; vacío borra el dato. */
export interface FormRespaldo {
  partidaRegistral: string; zonaRegistral: string; habilitacionDenominacion: string; habilitacionEntidad: string;
  habilitacionResolucion: string; habilitacionFecha: string; usoAprobado: string; areaTotalHa: string;
  areaTotalM2: string; numeroManzanas: string; estadoLegal: EstadoLegal | "";
}

const txt = (x: string | number | null | undefined) => (x == null ? "" : String(x));

export const formDe = (r: RespaldoLegal | null | undefined): FormRespaldo => ({
  partidaRegistral: txt(r?.partidaOculta ? "" : r?.partidaRegistral), zonaRegistral: txt(r?.zonaRegistral),
  habilitacionDenominacion: txt(r?.habilitacionDenominacion), habilitacionEntidad: txt(r?.habilitacionEntidad),
  habilitacionResolucion: txt(r?.habilitacionResolucion), habilitacionFecha: txt(r?.habilitacionFecha),
  usoAprobado: txt(r?.usoAprobado), areaTotalHa: txt(r?.areaTotalHa), areaTotalM2: txt(r?.areaTotalM2),
  numeroManzanas: txt(r?.numeroManzanas), estadoLegal: r?.estadoLegal ?? "",
});

/** Número escrito con punto o coma decimal («64,4918» o «644917.55»); los separadores de miles se quitan. */
export function leerNumero(s: string): number | null {
  const t = s.trim().replace(/\s/g, "");
  if (!t) return null;
  const normal = /^\d{1,3}(,\d{3})+(\.\d+)?$/.test(t) ? t.replace(/,/g, "") : t.replace(",", ".");
  return /^\d+(\.\d+)?$/.test(normal) ? Number(normal) : NaN;
}

const hoyLima = () => new Date().toLocaleDateString("en-CA", { timeZone: "America/Lima" });

/** Errores por campo con los criterios del servidor. Vacío: se puede guardar. */
export function validarRespaldo(f: FormRespaldo, hoy: string = hoyLima()): Partial<Record<keyof FormRespaldo, string>> {
  const e: Partial<Record<keyof FormRespaldo, string>> = {};
  const partida = f.partidaRegistral.replace(/\s/g, "");
  if (partida && !/^\d{8}$/.test(partida)) e.partidaRegistral = "Debe tener 8 dígitos, por ejemplo 11108196.";
  const largos: [keyof FormRespaldo, number][] = [["zonaRegistral", MAX.zona], ["habilitacionDenominacion", MAX.denominacion],
    ["habilitacionEntidad", MAX.entidad], ["habilitacionResolucion", MAX.resolucion], ["usoAprobado", MAX.uso]];
  for (const [k, max] of largos) if (String(f[k]).trim().length > max) e[k] = `Hasta ${max} caracteres.`;
  if (f.habilitacionFecha && f.habilitacionFecha > hoy) e.habilitacionFecha = "No puede ser posterior a hoy.";
  const ha = leerNumero(f.areaTotalHa);
  const m2 = leerNumero(f.areaTotalM2);
  if (ha !== null && !(ha > 0)) e.areaTotalHa = "Escribe un número mayor que cero.";
  if (m2 !== null && !(m2 > 0)) e.areaTotalM2 = "Escribe un número mayor que cero.";
  if (ha && m2 && ha > 0 && m2 > 0 && Math.abs(ha * 10_000 - m2) > m2 * 0.005) {
    e.areaTotalM2 = `No coincide con las hectáreas: ${numero(ha, 4)} Has son ${numero(ha * 10_000, 2)} m².`;
  }
  const mz = f.numeroManzanas.trim();
  if (mz && (!/^\d+$/.test(mz) || Number(mz) < 1 || Number(mz) > MAX.manzanas)) {
    e.numeroManzanas = `Un número entero entre 1 y ${MAX.manzanas}.`;
  }
  return e;
}

/** Cuerpo del PUT: vacío se manda como null (borra el dato). */
export function cuerpoRespaldo(f: FormRespaldo) {
  const t = (s: string) => s.trim() || null;
  return {
    partidaRegistral: f.partidaRegistral.replace(/\s/g, "") || null,
    zonaRegistral: t(f.zonaRegistral), habilitacionDenominacion: t(f.habilitacionDenominacion),
    habilitacionEntidad: t(f.habilitacionEntidad), habilitacionResolucion: t(f.habilitacionResolucion),
    habilitacionFecha: f.habilitacionFecha || null, usoAprobado: t(f.usoAprobado),
    areaTotalHa: leerNumero(f.areaTotalHa), areaTotalM2: leerNumero(f.areaTotalM2),
    numeroManzanas: f.numeroManzanas.trim() ? Number(f.numeroManzanas.trim()) : null,
    estadoLegal: f.estadoLegal || null,
  };
}

/** Solo PDF: el servidor lo vuelve a comprobar por sus bytes. */
export const esPdf = (archivo: Pick<File, "name" | "type">) =>
  archivo.type === "application/pdf" || /\.pdf$/i.test(archivo.name);
