import { useState } from "react";
import { Link } from "react-router";
import { BarChart3, CalendarCheck, CalendarDays, ClipboardList, Download, Handshake, KeyRound, Users } from "lucide-react";
import type { LucideIcon } from "lucide-react";
import { Button } from "@/components/ui/button";
import { Campo, claseCampo } from "@/components/base/Campo";
import { Cargando, ErrorCarga, Vacio } from "@/components/base/Estados";
import { Mensaje } from "@/components/base/Mensaje";
import { descargarArchivo } from "@/lib/api";
import { fechaCorta, hoyLima } from "@/lib/interes";
import {
  ATAJOS, TONO_RESULTADO, anchoEmbudo, nombreArchivoReporte, plural, rangoDe, rutaExportarReporte, rutaPanel,
  rutaReporte, textoAlcance, validarRango, type AlcanceReporte, type Atajo, type PanelAsesor as DatosPanel, type Rango,
  type ReporteAsesor,
} from "@/lib/reportes";
import { useApi } from "@/lib/useApi";

const tarjeta = "rounded-[2rem] border border-border bg-card p-6 shadow-tarjeta";
type Pestana = "tablero" | "reporte";

/**
 * v2.0 (tanda 3): «Mi panel» del asesor. El tablero (RF33) con sus cifras y el reporte por rango de fechas con export a
 * Excel (RF34). Cada asesor ve solo lo suyo; quien coordina ve el consolidado y puede elegir un asesor (RN28, validado en
 * el servidor). Sin nombres, DNI ni teléfonos: los interesados van por su código.
 */
export default function PanelAsesorPagina() {
  const [pestana, setPestana] = useState<Pestana>("tablero");
  const [asesor, setAsesor] = useState("");
  return (
    <div className="flex w-full flex-1 flex-col bg-superficie pb-24">
      <section className="relative isolate overflow-hidden bg-foreground">
        <div className="animate-glow pointer-events-none absolute -left-20 -top-24 -z-10 h-[340px] w-[480px] rounded-full bg-primary/30 blur-[100px]" aria-hidden="true" />
        <div className="mx-auto max-w-6xl px-4 pb-10 pt-32 sm:px-6 lg:px-8">
          <h1 className="text-3xl font-black tracking-tight text-white sm:text-4xl">Mi panel</h1>
          <p className="mt-3 max-w-2xl text-gray-300">
            Tus interesados, citas y resultados de un vistazo, y el reporte por fechas para descargar en Excel.
          </p>
          <div role="tablist" aria-label="Secciones" className="mt-8 flex flex-wrap gap-2">
            {([["tablero", "Tablero"], ["reporte", "Reporte"]] as const).map(([clave, etiqueta]) => (
              <button key={clave} role="tab" type="button" aria-selected={pestana === clave} onClick={() => setPestana(clave)}
                className={`rounded-full px-4 py-2 text-sm font-bold transition-colors ${pestana === clave ? "bg-white text-foreground" : "bg-white/10 text-white hover:bg-white/20"}`}>
                {etiqueta}
              </button>
            ))}
            <Link to="/interesados" className="rounded-full bg-white/10 px-4 py-2 text-sm font-bold text-white hover:bg-white/20">
              Ir a Interesados
            </Link>
          </div>
        </div>
      </section>
      <div className="mx-auto w-full max-w-6xl space-y-8 px-4 pt-8 sm:px-6 lg:px-8">
        {pestana === "tablero" ? <CargarTablero asesor={asesor} alElegir={setAsesor} />
          : <CargarReporte asesor={asesor} alElegir={setAsesor} />}
      </div>
    </div>
  );
}

// ------------------------------------------------------------------------------------------------- filtro

/** Solo para quien coordina: «Todos» (consolidado) o un asesor. Un asesor común no lo ve. */
export function FiltroAsesor({ alcance, valor, alElegir }: {
  alcance: AlcanceReporte | null | undefined; valor: string; alElegir: (v: string) => void;
}) {
  if (!alcance?.veTodo) return null;
  return (
    <Campo etiqueta="Asesor" className="sm:max-w-xs">
      {(p) => (
        <select {...p} className={claseCampo} value={valor} onChange={(e) => alElegir(e.target.value)} data-filtro-asesor>
          <option value="">Todos los asesores</option>
          {alcance.asesores.map((a) => <option key={a} value={a}>{a}</option>)}
        </select>
      )}
    </Campo>
  );
}

// ------------------------------------------------------------------------------------------------- tablero (RF33)

function CargarTablero({ asesor, alElegir }: { asesor: string; alElegir: (v: string) => void }) {
  const { data, loading, error, reload } = useApi<DatosPanel>(rutaPanel(asesor));
  if (loading && !data) return <Cargando texto="Cargando tu tablero…" tarjetas={4} />;
  if (error || !data) return <ErrorCarga mensaje={error?.message ?? "Sin datos"} alReintentar={reload} />;
  return <TableroAsesor panel={data} asesor={asesor} alElegir={alElegir} />;
}

function Indicador({ icono: Icono, titulo, valor, detalle, tono = "verde", dato }: {
  icono: LucideIcon; titulo: string; valor: number; detalle?: string; tono?: "verde" | "dorado"; dato: string;
}) {
  return (
    <div className={`${tarjeta} flex flex-col gap-3 !p-5`} data-indicador={dato}>
      <span className={`flex size-11 items-center justify-center rounded-2xl ${tono === "dorado" ? "bg-marca-dorado-claro text-lote-separado-tinta" : "bg-sem-verde-suave text-marca-verde-oscuro"}`}>
        <Icono className="size-5" aria-hidden="true" />
      </span>
      <span className="text-sm font-semibold text-tinta-2">{titulo}</span>
      <span className="cifras text-4xl font-black text-foreground">{valor}</span>
      {detalle && <span className="text-xs text-tinta-2">{detalle}</span>}
    </div>
  );
}

/** El tablero ya cargado (se puede dibujar solo, por ejemplo en las pruebas). */
export function TableroAsesor({ panel, asesor, alElegir }: {
  panel: DatosPanel; asesor: string; alElegir: (v: string) => void;
}) {
  const totalEmbudo = panel.embudo.reduce((s, e) => s + e.cantidad, 0);
  return (
    <section aria-labelledby="titulo-tablero" className="space-y-6">
      <div className="flex flex-wrap items-end justify-between gap-4">
        <div>
          <h2 id="titulo-tablero" className="text-xl font-bold text-foreground">Tablero del {fechaCorta(panel.hoy)}</h2>
          <p className="mt-1 text-sm text-tinta-2" data-alcance-panel>{textoAlcance(panel.alcance)}</p>
        </div>
        <FiltroAsesor alcance={panel.alcance} valor={asesor} alElegir={alElegir} />
      </div>

      {/* Dos columnas en el móvil, tres en la tableta y seis en el escritorio. */}
      <div className="grid grid-cols-2 gap-4 md:grid-cols-3 xl:grid-cols-6">
        <Indicador dato="asignados" icono={Users} titulo="Interesados asignados" valor={panel.interesadosAsignados}
          detalle={panel.sinAsignar !== null ? `${plural(panel.sinAsignar, "sin asignar", "sin asignar")} en la bandeja` : undefined} />
        <Indicador dato="citas-hoy" icono={CalendarCheck} titulo="Citas de hoy" valor={panel.citasHoy} tono="dorado" />
        <Indicador dato="citas-semana" icono={CalendarDays} titulo="Citas en 7 días" valor={panel.citasSemana} detalle="Hoy y los seis días siguientes" />
        <Indicador dato="separados" icono={KeyRound} titulo="Lotes separados" valor={panel.lotesSeparados} tono="dorado" />
        <Indicador dato="vendidos" icono={Handshake} titulo="Lotes vendidos" valor={panel.lotesVendidos} />
        <Indicador dato="pendientes" icono={ClipboardList} titulo="Seguimientos pendientes" valor={panel.seguimientosPendientes}
          tono="dorado" detalle={panel.seguimientosVencidos > 0 ? plural(panel.seguimientosVencidos, "vencido", "vencidos") : "Ninguno vencido"} />
      </div>

      <div className={`${tarjeta} space-y-3 !p-5`}>
        <h3 className="flex items-center gap-2 font-bold text-foreground">
          <BarChart3 className="size-5 text-primary" aria-hidden="true" /> Embudo por etapa
          <span className="font-normal text-tinta-2">· {plural(totalEmbudo, "interesado", "interesados")}</span>
        </h3>
        <ol className="space-y-2" data-embudo-panel>
          {panel.embudo.map((e) => (
            <li key={e.etapa} className="grid grid-cols-[7.5rem_1fr_2.5rem] items-center gap-3 text-sm sm:grid-cols-[10rem_1fr_3rem]" data-etapa={e.etapa}>
              <span className="font-semibold text-foreground">{e.etiqueta}</span>
              <span className="h-3 overflow-hidden rounded-full bg-secondary" aria-hidden="true">
                <span className={`block h-full rounded-full ${e.etapa === "SEPARACION" ? "bg-marca-dorado" : "bg-marca-verde"}`}
                  style={{ width: `${anchoEmbudo(panel.embudo, e.cantidad)}%` }} />
              </span>
              <span className="cifras text-right font-bold text-foreground">{e.cantidad}</span>
            </li>
          ))}
        </ol>
      </div>
    </section>
  );
}

// ------------------------------------------------------------------------------------------------- reporte (RF34)

function CargarReporte({ asesor, alElegir }: { asesor: string; alElegir: (v: string) => void }) {
  const hoy = hoyLima();
  const [atajo, setAtajo] = useState<Atajo | null>("semanal");
  const [rango, setRango] = useState<Rango>(rangoDe("semanal", hoy));
  const problema = validarRango(rango);
  const { data, loading, error, reload } = useApi<ReporteAsesor>(problema ? null : rutaReporte(rango, asesor));
  const [problemaExportar, setProblemaExportar] = useState<string | null>(null);
  const exportar = () => {
    setProblemaExportar(null);
    descargarArchivo(rutaExportarReporte(rango, asesor), nombreArchivoReporte(rango, asesor))
      .catch((e: Error) => setProblemaExportar(e.message));
  };
  return (
    <section aria-labelledby="titulo-reporte" className="space-y-5">
      <h2 id="titulo-reporte" className="text-xl font-bold text-foreground">Reporte por asesor</h2>
      <div className={`${tarjeta} space-y-4 !p-5`}>
        <div className="flex flex-wrap gap-2" role="group" aria-label="Periodo">
          {ATAJOS.map((a) => (
            <Button key={a.valor} type="button" size="sm" variant={atajo === a.valor ? "default" : "outline"} aria-pressed={atajo === a.valor}
              onClick={() => { setAtajo(a.valor); setRango(rangoDe(a.valor, hoy)); }} data-atajo={a.valor}>
              {a.etiqueta}
            </Button>
          ))}
        </div>
        <div className="grid gap-4 sm:grid-cols-3">
          <Campo etiqueta="Desde">
            {(p) => <input {...p} type="date" className={claseCampo} value={rango.desde}
              onChange={(e) => { setAtajo(null); setRango({ ...rango, desde: e.target.value }); }} />}
          </Campo>
          <Campo etiqueta="Hasta">
            {(p) => <input {...p} type="date" className={claseCampo} value={rango.hasta}
              onChange={(e) => { setAtajo(null); setRango({ ...rango, hasta: e.target.value }); }} />}
          </Campo>
          <FiltroAsesor alcance={data?.alcance} valor={asesor} alElegir={alElegir} />
        </div>
      </div>
      {problema ? <Mensaje tono="error">{problema}</Mensaje>
        : loading && !data ? <Cargando texto="Armando el reporte…" />
        : error || !data ? <ErrorCarga mensaje={error?.message ?? "Sin datos"} alReintentar={reload} />
        : <TablaReporte reporte={data} alExportar={exportar} />}
      {problemaExportar && <Mensaje tono="error">{problemaExportar}</Mensaje>}
    </section>
  );
}

/** El reporte ya cargado: resumen, totales por asesor y una fila por interesado atendido (por su código). */
export function TablaReporte({ reporte, alExportar }: { reporte: ReporteAsesor; alExportar: () => void }) {
  return (
    <div className="space-y-5" data-reporte>
      <div className="flex flex-wrap items-center justify-between gap-3">
        <p className="text-sm text-tinta-2" data-resumen-reporte>
          {textoAlcance(reporte.alcance)} Del {fechaCorta(reporte.desde)} al {fechaCorta(reporte.hasta)}:{" "}
          <strong className="text-foreground">{plural(reporte.atendidos, "interesado atendido", "interesados atendidos")}</strong>
          {" "}y <strong className="text-foreground">{plural(reporte.citasRealizadas, "cita realizada", "citas realizadas")}</strong>.
        </p>
        <Button type="button" variant="outline" onClick={alExportar} disabled={reporte.filas.length === 0} data-exportar-reporte>
          <Download aria-hidden="true" /> Exportar a Excel
        </Button>
      </div>
      <p className="text-xs text-tinta-2">
        El archivo abre en Excel y no lleva nombres, DNI ni teléfonos: cada interesado aparece con su código.
      </p>

      {reporte.porAsesor.length > 1 && (
        <div className="grid grid-cols-1 gap-3 sm:grid-cols-2 lg:grid-cols-3" data-totales-asesor>
          {reporte.porAsesor.map((t) => (
            <div key={t.asesor} className={`${tarjeta} !p-4 text-sm`} data-total-asesor={t.asesor}>
              <p className="font-bold text-foreground">{t.asesor}</p>
              <p className="mt-1 text-tinta-2">
                {plural(t.atendidos, "atendido", "atendidos")} · {plural(t.citasRealizadas, "cita", "citas")} ·{" "}
                {t.separados} sep. · {t.vendidos} vend.
              </p>
            </div>
          ))}
        </div>
      )}

      {reporte.filas.length === 0 ? (
        <Vacio icono={Users} titulo="Nadie atendido en estas fechas" />
      ) : (
        <div className={`${tarjeta} overflow-x-auto !p-0`}>
          <table className="w-full min-w-[640px] text-sm" data-tabla-reporte>
            <caption className="sr-only">Interesados atendidos en el periodo, por asesor</caption>
            <thead>
              <tr className="border-b border-border text-left text-xs uppercase tracking-wider text-tinta-2">
                <th scope="col" className="px-4 py-3">Asesor</th>
                <th scope="col" className="px-3 py-3">Interesado</th>
                <th scope="col" className="px-3 py-3">Etapa actual</th>
                <th scope="col" className="px-3 py-3">Última acción</th>
                <th scope="col" className="px-3 py-3">Resultado</th>
                <th scope="col" className="px-3 py-3 text-right">Citas</th>
              </tr>
            </thead>
            <tbody>
              {reporte.filas.map((f) => (
                <tr key={f.codigo} className="border-b border-border last:border-b-0" data-fila-reporte={f.codigo}>
                  <td className="px-4 py-3 text-foreground">{f.asesor}</td>
                  <th scope="row" className="cifras px-3 py-3 text-left font-semibold text-foreground">{f.codigo}</th>
                  <td className="px-3 py-3 text-foreground">{f.etapaEtiqueta}</td>
                  <td className="cifras px-3 py-3 text-foreground">{f.ultimaAccion ? fechaCorta(f.ultimaAccion) : "—"}</td>
                  <td className="px-3 py-3">
                    <span className={`rounded-full px-3 py-1 text-xs font-bold ${TONO_RESULTADO[f.resultado]}`}>{f.resultadoEtiqueta}</span>
                  </td>
                  <td className="cifras px-3 py-3 text-right font-bold text-foreground">{f.citasRealizadas}</td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      )}
    </div>
  );
}
