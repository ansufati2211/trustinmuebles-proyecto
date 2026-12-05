import { useState } from "react";
import { ExternalLink, FileUp, ShieldAlert, Trash2 } from "lucide-react";
import { Cargando, ErrorCarga } from "@/components/base/Estados";
import { Campo, claseCampo } from "@/components/base/Campo";
import { Mensaje } from "@/components/base/Mensaje";
import { Button } from "@/components/ui/button";
import { RespaldoLegal } from "@/components/RespaldoLegal";
import { abrirPdf, api, put } from "@/lib/api";
import { useApi } from "@/lib/useApi";
import { fecha } from "@/lib/semaforo";
import {
  ESTADOS_LEGALES, MAX, TIPOS_DOCUMENTO, cuerpoRespaldo, esPdf, formDe, rutaDocumentoRespaldo, rutaDocumentosRespaldo,
  rutaRespaldoLegal, validarRespaldo, type FormRespaldo,
} from "@/lib/respaldoLegal";
import type { RespaldoLegal as Respaldo, TipoDocumentoRespaldo } from "@/lib/types";

/**
 * v2.0 (tanda 4, RF48): respaldo legal de un proyecto para el equipo. El servidor dice si la cuenta puede editar
 * ({@code puedeEditar}: gestor o coordinación); si no, solo lee. La regla se valida en el servidor (403), no solo aquí.
 */
export function EditorRespaldoLegal({ proyectoCodigo, alGuardar }: { proyectoCodigo: string; alGuardar: (texto: string) => void }) {
  const { data, loading, error, reload, setData } = useApi<Respaldo>(rutaRespaldoLegal(proyectoCodigo));
  if (loading && !data) return <Cargando texto="Cargando respaldo legal…" />;
  if (error || !data) return <ErrorCarga mensaje={error?.message ?? "Sin datos"} alReintentar={reload} />;
  if (!data.puedeEditar) {
    return (
      <div className="space-y-4" data-solo-lectura>
        <Mensaje tono="info">Solo el gestor o la coordinación cargan el respaldo legal. Tu cuenta puede verlo.</Mensaje>
        <RespaldoLegal respaldo={data} proyectoCodigo={proyectoCodigo} conSesion />
      </div>
    );
  }
  return <FormularioRespaldoLegal respaldo={data} proyectoCodigo={proyectoCodigo}
    alCambiar={(r, texto) => { setData(r); alGuardar(texto); }} />;
}

/** Formulario del gestor: datos registrales no personales y documentos de respaldo. Se exporta para probarlo. */
export function FormularioRespaldoLegal({ respaldo, proyectoCodigo, alCambiar }: {
  respaldo: Respaldo; proyectoCodigo: string; alCambiar: (r: Respaldo, texto: string) => void;
}) {
  const [f, setF] = useState<FormRespaldo>(formDe(respaldo));
  const [intento, setIntento] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [ocupado, setOcupado] = useState(false);
  const [tipo, setTipo] = useState<TipoDocumentoRespaldo>("PARTIDA_REGISTRAL");
  const [nombre, setNombre] = useState("");
  const [archivo, setArchivo] = useState<File | null>(null);
  const errores = validarRespaldo(f);
  const ver = (k: keyof FormRespaldo) => (intento ? errores[k] : undefined);
  const campo = (k: keyof FormRespaldo) => ({
    value: f[k], onChange: (e: { target: { value: string } }) => setF({ ...f, [k]: e.target.value }),
  });

  const ejecutar = async (accion: () => Promise<Respaldo>, texto: string) => {
    setError(null);
    setOcupado(true);
    try {
      alCambiar(await accion(), texto);
    } catch (e) {
      setError(e instanceof Error ? e.message : "No se pudo completar la operación");
    } finally {
      setOcupado(false);
    }
  };

  const guardar = () => {
    setIntento(true);
    if (Object.keys(errores).length > 0) return;
    void ejecutar(() => put<Respaldo>(rutaRespaldoLegal(proyectoCodigo), cuerpoRespaldo(f)), "Respaldo legal guardado.");
  };

  const subir = () => {
    if (!archivo) { setError("Elige el PDF que vas a subir."); return; }
    if (!esPdf(archivo)) { setError("Solo se aceptan archivos PDF."); return; }
    const datos = new FormData();
    datos.append("tipo", tipo);
    if (nombre.trim()) datos.append("nombre", nombre.trim());
    datos.append("archivo", archivo);
    void ejecutar(async () => {
      const r = await api<Respaldo>(rutaDocumentosRespaldo(proyectoCodigo), { method: "POST", body: datos });
      setArchivo(null);
      setNombre("");
      return r;
    }, "Documento de respaldo subido.");
  };

  const eliminar = (id: number) => {
    if (!window.confirm("¿Eliminar este documento de respaldo? El PDF se borra del sistema.")) return;
    void ejecutar(() => api<Respaldo>(rutaDocumentoRespaldo(proyectoCodigo, id), { method: "DELETE" }), "Documento eliminado.");
  };

  return (
    <div className="space-y-8" data-editor-respaldo>
      <Mensaje tono="info" titulo="Solo datos no personales">
        Registra la partida, la habilitación urbana y sus cifras. No escribas nombres, DNI ni teléfonos de titulares o
        representantes.
      </Mensaje>

      <form className="grid gap-5 sm:grid-cols-2" noValidate onSubmit={(e) => { e.preventDefault(); guardar(); }}>
        <Campo etiqueta="Estado legal" className="sm:col-span-2">
          {(p) => <select {...p} className={claseCampo} {...campo("estadoLegal")} data-campo="estadoLegal">
            <option value="">Sin registrar</option>
            {ESTADOS_LEGALES.map((e) => <option key={e.valor} value={e.valor}>{e.etiqueta}</option>)}
          </select>}
        </Campo>
        <Campo etiqueta="Partida registral N°" error={ver("partidaRegistral")} ayuda="8 dígitos.">
          {(p) => <input {...p} className={claseCampo} inputMode="numeric" maxLength={10} placeholder="11108196" {...campo("partidaRegistral")} />}
        </Campo>
        <Campo etiqueta="Zona registral" error={ver("zonaRegistral")}>
          {(p) => <input {...p} className={claseCampo} maxLength={MAX.zona} placeholder="XI – Ica" {...campo("zonaRegistral")} />}
        </Campo>
        <Campo etiqueta="Habilitación urbana (denominación)" error={ver("habilitacionDenominacion")} className="sm:col-span-2">
          {(p) => <input {...p} className={claseCampo} maxLength={MAX.denominacion} {...campo("habilitacionDenominacion")} />}
        </Campo>
        <Campo etiqueta="Entidad que la aprobó" error={ver("habilitacionEntidad")}>
          {(p) => <input {...p} className={claseCampo} maxLength={MAX.entidad} placeholder="Municipalidad Provincial de Ica" {...campo("habilitacionEntidad")} />}
        </Campo>
        <Campo etiqueta="N° de resolución" error={ver("habilitacionResolucion")}>
          {(p) => <input {...p} className={claseCampo} maxLength={MAX.resolucion} placeholder="Res. N° …" {...campo("habilitacionResolucion")} />}
        </Campo>
        <Campo etiqueta="Fecha de la resolución (opcional)" error={ver("habilitacionFecha")}>
          {(p) => <input {...p} className={claseCampo} type="date" {...campo("habilitacionFecha")} />}
        </Campo>
        <Campo etiqueta="Uso aprobado" error={ver("usoAprobado")}>
          {(p) => <input {...p} className={claseCampo} maxLength={MAX.uso} placeholder="Vivienda Residencial (RDM)" {...campo("usoAprobado")} />}
        </Campo>
        <Campo etiqueta="Área total (Has)" error={ver("areaTotalHa")}>
          {(p) => <input {...p} className={claseCampo} inputMode="decimal" {...campo("areaTotalHa")} />}
        </Campo>
        <Campo etiqueta="Área total (m²)" error={ver("areaTotalM2")}>
          {(p) => <input {...p} className={claseCampo} inputMode="decimal" {...campo("areaTotalM2")} />}
        </Campo>
        <Campo etiqueta="Número de manzanas" error={ver("numeroManzanas")}>
          {(p) => <input {...p} className={claseCampo} inputMode="numeric" {...campo("numeroManzanas")} />}
        </Campo>
        <div className="flex items-end justify-end sm:col-span-2">
          <Button type="submit" disabled={ocupado} data-guardar-respaldo>{ocupado ? "Guardando…" : "Guardar datos registrales"}</Button>
        </div>
      </form>

      <section className="space-y-4" aria-labelledby="titulo-docs-respaldo">
        <h3 id="titulo-docs-respaldo" className="text-lg font-bold text-foreground">Documentos de respaldo</h3>
        {respaldo.documentos.length === 0 ? (
          <p className="text-sm text-tinta-2">Todavía no hay documentos adjuntos.</p>
        ) : (
          <ul className="space-y-2">
            {respaldo.documentos.map((d) => (
              <li key={d.id} className="flex flex-wrap items-center justify-between gap-3 rounded-2xl border border-border bg-superficie px-4 py-3 text-sm" data-documento-respaldo={d.tipo}>
                <div>
                  <p className="font-semibold text-foreground">{d.nombre}</p>
                  <p className="text-xs text-tinta-2">{d.tipoEtiqueta} · cargado el {fecha(d.cargadoEn)}</p>
                </div>
                <div className="flex gap-3">
                  <button type="button" className="inline-flex items-center gap-1 font-bold text-primary hover:underline"
                    onClick={() => { abrirPdf(rutaDocumentoRespaldo(proyectoCodigo, d.id)).catch(() => {}); }}>
                    Ver <ExternalLink className="size-3.5" aria-hidden="true" />
                  </button>
                  <button type="button" disabled={ocupado} onClick={() => eliminar(d.id)} data-eliminar-respaldo={d.id}
                    className="inline-flex items-center gap-1 font-bold text-sem-rojo-tinta hover:underline disabled:opacity-50">
                    <Trash2 className="size-3.5" aria-hidden="true" /> Eliminar
                  </button>
                </div>
              </li>
            ))}
          </ul>
        )}
        <div className="grid gap-4 rounded-2xl border border-dashed border-border p-4 sm:grid-cols-2">
          <Campo etiqueta="Tipo de documento">
            {(p) => <select {...p} className={claseCampo} value={tipo} onChange={(e) => setTipo(e.target.value as TipoDocumentoRespaldo)}>
              {TIPOS_DOCUMENTO.map((t) => <option key={t.valor} value={t.valor}>{t.etiqueta}</option>)}
            </select>}
          </Campo>
          <Campo etiqueta="Nombre (opcional)" ayuda="Sin datos personales. Vacío: el nombre del tipo.">
            {(p) => <input {...p} className={claseCampo} maxLength={MAX.nombre} value={nombre} onChange={(e) => setNombre(e.target.value)} />}
          </Campo>
          <Campo etiqueta="Archivo PDF" className="sm:col-span-2"
            ayuda="Sube el PDF tal como lo emitió la entidad. El sistema no genera ni modifica estos documentos. Si trae datos de los titulares, solo lo podrán abrir personas con sesión iniciada.">
            {(p) => <input {...p} type="file" accept="application/pdf,.pdf" className="block w-full text-sm text-foreground"
              onChange={(e) => setArchivo(e.target.files?.[0] ?? null)} data-archivo-respaldo />}
          </Campo>
          <div className="flex items-center gap-2 text-xs text-tinta-2 sm:col-span-2">
            <ShieldAlert className="size-4 shrink-0 text-marca-dorado" aria-hidden="true" />
            Antes de subir, tapa los nombres, DNI y teléfonos de los titulares si no es necesario mostrarlos.
          </div>
          <div className="flex justify-end sm:col-span-2">
            <Button type="button" variant="outline" disabled={ocupado || !archivo} onClick={subir} data-subir-respaldo>
              <FileUp className="size-4" aria-hidden="true" /> Subir documento
            </Button>
          </div>
        </div>
      </section>

      {error && <Mensaje tono="error">{error}</Mensaje>}
    </div>
  );
}
