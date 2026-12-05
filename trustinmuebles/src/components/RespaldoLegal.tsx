import { Link } from "react-router";
import { ExternalLink, FileText, Lock, Scale, ShieldCheck } from "lucide-react";
import { Badge } from "@/components/base/Badge";
import { abrirPdf } from "@/lib/api";
import { fecha } from "@/lib/semaforo";
import { NO_DISPONIBLE, filasRespaldo, hayRespaldo, rutaDocumentoRespaldo } from "@/lib/respaldoLegal";
import type { RespaldoLegal as Respaldo } from "@/lib/types";

/**
 * v2.0 (tanda 4, RF48): bloque «Respaldo legal» del proyecto, en su página pública y en la ficha de sus lotes. Muestra lo
 * que manda el servidor (solo metadatos no personales) y nada más: sin datos, el estado neutro «Información registral
 * no disponible». Sin sesión, la partida viene parcialmente oculta y los documentos piden iniciar sesión (pueden traer
 * datos de los titulares). Es información de confianza, no de venta: no promete compra segura ni saneamiento.
 */
export function RespaldoLegal({ respaldo, proyectoCodigo, conSesion, className = "" }: {
  respaldo: Respaldo | null | undefined; proyectoCodigo: string; conSesion: boolean; className?: string;
}) {
  const titulo = (
    <h2 id="titulo-respaldo-legal" className="flex items-center gap-2 text-xl font-bold text-foreground">
      <Scale className="size-5 text-marca-dorado" aria-hidden="true" /> Respaldo legal del proyecto
    </h2>
  );

  if (!hayRespaldo(respaldo)) {
    return (
      <section aria-labelledby="titulo-respaldo-legal" className={`space-y-3 ${className}`} data-respaldo-legal="no-disponible">
        {titulo}
        <p className="text-sm text-tinta-2">{NO_DISPONIBLE}.</p>
        <p className="text-xs text-tinta-2">
          La inmobiliaria todavía no registró la partida ni la habilitación urbana de este proyecto. Puedes pedírselas a un asesor.
        </p>
      </section>
    );
  }

  const r = respaldo;
  const filas = filasRespaldo(r);
  const conDocumentos = r.documentos.length > 0;
  const abrir = (id: number) => { abrirPdf(rutaDocumentoRespaldo(proyectoCodigo, id)).catch(() => {}); };

  return (
    <section aria-labelledby="titulo-respaldo-legal" className={`space-y-5 ${className}`} data-respaldo-legal="disponible">
      <div className="flex flex-wrap items-center justify-between gap-3">
        {titulo}
        {r.estadoLegalEtiqueta && (
          <span data-estado-legal={r.estadoLegal}>
            <Badge tono="marca" icono={ShieldCheck}>{r.estadoLegalEtiqueta}</Badge>
          </span>
        )}
      </div>

      {filas.length > 0 && (
        <dl className="grid gap-x-6 gap-y-3 sm:grid-cols-2">
          {filas.map((f) => (
            <div key={f.clave} data-dato={f.clave}>
              <dt className="text-xs font-bold uppercase tracking-wider text-tinta-2">{f.etiqueta}</dt>
              <dd className="cifras font-semibold text-foreground">{f.valor}</dd>
            </div>
          ))}
        </dl>
      )}
      {r.partidaOculta && (
        <p className="text-xs text-tinta-2">El número de partida se muestra completo al iniciar sesión.</p>
      )}

      {conDocumentos && (
        <div className="space-y-3">
          <h3 className="flex items-center gap-2 text-sm font-bold text-foreground">
            <FileText className="size-4 text-primary" aria-hidden="true" /> Documentos de respaldo
          </h3>
          <ul className="grid gap-3 sm:grid-cols-2">
            {r.documentos.map((d) => (
              <li key={d.id} className="space-y-1 rounded-2xl border border-border bg-superficie px-4 py-3 text-sm" data-documento-respaldo={d.tipo}>
                <p className="font-semibold text-foreground">{d.nombre}</p>
                <p className="text-xs text-tinta-2">{d.tipoEtiqueta} · cargado el {fecha(d.cargadoEn)}</p>
                {conSesion && !r.documentosRequierenSesion ? (
                  <button type="button" onClick={() => abrir(d.id)} data-ver-respaldo={d.id}
                    className="inline-flex items-center gap-1 font-bold text-primary hover:underline">
                    Ver documento (PDF) <ExternalLink className="size-3.5" aria-hidden="true" />
                  </button>
                ) : (
                  <Link to="/login" className="inline-flex items-center gap-1 font-bold text-primary hover:underline" data-requiere-sesion>
                    <Lock className="size-3.5" aria-hidden="true" /> Inicia sesión para ver el documento
                  </Link>
                )}
              </li>
            ))}
          </ul>
        </div>
      )}

      <p className="text-xs leading-relaxed text-tinta-2">
        Datos registrales que registró la inmobiliaria{conDocumentos ? " y documentos que adjuntó tal como los recibió" : ""}.
        Trustinmuebles no emite ni genera documentos de SUNARP ni de la municipalidad. Es información referencial: verifícala
        con un abogado o notario antes de comprar.
      </p>
    </section>
  );
}
