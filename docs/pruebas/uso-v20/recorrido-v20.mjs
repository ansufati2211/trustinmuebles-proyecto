// Recorrido de la demostración v2.0 (cierre): comprueba, con la semilla y un navegador sin ventana, cada función de las
// tandas 1 a 4 en el orden del checklist de docs/demo/GUION-DEMO.md (sección «Funciones v2.0»):
//   login por rol · filtro por posición (RF49, lotes de EJEMPLO de Altos de Ventisca) · estado notorio en el plano (RF40,
//   RF43) · alerta del día (RF37) · panel del asesor (RF33) · agendar cita (RF35) · mover etapa y separar/liberar el lote
//   (RF36, RF41, RF42) · reporte por asesor y export (RF34) · respaldo legal con su documento (RF48).
//
// Arranca todo solo y lo apaga al final: el backend (target/backend-*.jar) con una base NUEVA en una carpeta temporal fuera
// del repositorio, la interfaz con Vite en http://localhost:5173 y Chrome sin ventana. Las capturas y el resultado también
// quedan FUERA del repositorio (en la carpeta temporal, o en RECORRIDO_SALIDA si se define). No se versionan.
// Requisitos: Java 21, Google Chrome, el jar compilado (cd trustinmuebles-backend && ./mvnw -DskipTests package) y las
// dependencias de la interfaz instaladas (puppeteer-core es una devDependency de trustinmuebles). Puertos 8080 y 5173 libres.
// Uso: node docs/pruebas/uso-v20/recorrido-v20.mjs   (APP_SEED_PASSWORD y CHROME_PATH opcionales)
import { createRequire } from "node:module";
import { execFileSync, spawn } from "node:child_process";
import { existsSync, mkdirSync, mkdtempSync, readdirSync, readFileSync, writeFileSync } from "node:fs";
import net from "node:net";
import os from "node:os";
import path from "node:path";
import crypto from "node:crypto";
import { fileURLToPath } from "node:url";

const AQUI = path.dirname(fileURLToPath(import.meta.url));
const RAIZ = path.join(AQUI, "..", "..", "..");
const require = createRequire(path.join(RAIZ, "trustinmuebles", "package.json"));
const puppeteer = require("puppeteer-core");

const CLAVE = process.env.APP_SEED_PASSWORD ?? `recorrido-${crypto.randomBytes(6).toString("hex")}`;
const DATOS = mkdtempSync(path.join(os.tmpdir(), "trustinmuebles-v20-"));
const SALIDA = process.env.RECORRIDO_SALIDA ?? path.join(DATOS, "salida");
const SHOTS = path.join(SALIDA, "capturas");
const DESCARGAS = path.join(SALIDA, `descargas-${Date.now()}`); // nueva en cada corrida: sin choques de nombre
mkdirSync(SHOTS, { recursive: true });
mkdirSync(DESCARGAS, { recursive: true });
const BASE = "http://localhost:5173/#";

// ---------------------------------------------------------------- arranque
const procesos = [];
const libre = (puerto) => new Promise((r) => {
  const s = net.createServer().once("error", () => r(false)).once("listening", () => s.close(() => r(true)));
  s.listen(puerto, "127.0.0.1");
});
function apagar() {
  for (const p of procesos.reverse()) {
    if (p.exitCode !== null) continue;
    try {
      if (process.platform === "win32") execFileSync("taskkill", ["/pid", String(p.pid), "/T", "/F"], { stdio: "ignore" });
      else process.kill(-p.pid, "SIGTERM");
    } catch { /* ya terminó */ }
  }
}
process.on("exit", apagar);
process.on("SIGINT", () => { apagar(); process.exit(130); });

for (const puerto of [8080, 5173]) {
  if (!(await libre(puerto))) { console.error(`El puerto ${puerto} está ocupado.`); process.exit(2); }
}
const TARGET = path.join(RAIZ, "trustinmuebles-backend", "target");
// El jar de la versión del pom.xml (en target/ puede quedar uno de una versión anterior).
const VERSION = /<artifactId>backend<\/artifactId>\s*<version>([^<]+)<\/version>/.exec(
  readFileSync(path.join(RAIZ, "trustinmuebles-backend", "pom.xml"), "utf8"))?.[1];
const JAR = VERSION && existsSync(path.join(TARGET, `backend-${VERSION}.jar`)) ? `backend-${VERSION}.jar` : null;
if (!JAR) { console.error("Falta el jar: cd trustinmuebles-backend && ./mvnw -DskipTests package"); process.exit(2); }

const h2 = path.join(DATOS, "h2", "trustinmuebles").replace(/\\/g, "/");
const backend = spawn("java", ["-jar", path.join(TARGET, JAR),
  `--spring.datasource.url=jdbc:h2:file:${h2};MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;DEFAULT_NULL_ORDERING=HIGH;AUTO_SERVER=FALSE`,
  `--app.storage.path=${path.join(DATOS, "uploads")}`], {
  cwd: DATOS, env: { ...process.env, APP_SEED_PASSWORD: CLAVE }, stdio: ["ignore", "pipe", "pipe"], detached: process.platform !== "win32",
});
procesos.push(backend);
const logBackend = [];
backend.stdout.on("data", (d) => logBackend.push(d.toString()));
backend.stderr.on("data", (d) => logBackend.push(d.toString()));
const vite = spawn(process.execPath, [path.join(RAIZ, "trustinmuebles", "node_modules", "vite", "bin", "vite.js"), "--port", "5173", "--strictPort"], {
  cwd: path.join(RAIZ, "trustinmuebles"), stdio: ["ignore", "pipe", "pipe"], detached: process.platform !== "win32",
});
procesos.push(vite);

async function esperarUrl(url, segundos) {
  for (let i = 0; i < segundos; i++) {
    try { if ((await fetch(url)).ok) return true; } catch { /* aún no */ }
    await new Promise((r) => setTimeout(r, 1000));
  }
  return false;
}
if (!(await esperarUrl("http://127.0.0.1:8080/actuator/health", 240))) {
  console.error("El backend no arrancó:\n" + logBackend.join("").slice(-3000));
  apagar(); process.exit(2);
}
if (!(await esperarUrl("http://localhost:5173/", 90))) { console.error("La interfaz no arrancó."); apagar(); process.exit(2); }
console.log(`Backend (${JAR}) e interfaz listos. Base nueva y salida en ${DATOS}`);

// ---------------------------------------------------------------- navegador
const espera = (ms) => new Promise((r) => setTimeout(r, ms));
const browser = await puppeteer.launch({ executablePath: process.env.CHROME_PATH ?? "C:/Program Files/Google/Chrome/Application/chrome.exe", headless: true, args: ["--no-sandbox"] });
const page = await browser.newPage();
await page.setViewport({ width: 1280, height: 900 });
const cdp = await page.createCDPSession();
await cdp.send("Browser.setDownloadBehavior", { behavior: "allow", downloadPath: DESCARGAS });
const errores = [];
const respuestasError = [];
page.on("pageerror", (e) => errores.push(e.message));
page.on("console", (m) => { if (m.type() === "error" && !/40[0134]|409|413|422|429|Failed to load resource/.test(m.text())) errores.push(m.text()); });
page.on("response", (r) => { if (r.status() >= 500 || r.status() === 409) respuestasError.push(`${r.status()} ${r.request().method()} ${r.url()}`); });

const texto = () => page.evaluate(() => document.body.innerText.replace(/[\u00a0\u202f]/g, " "));
const conTexto = (t, timeout = 20000) => page.waitForFunction((x) => document.body.innerText.replace(/[\u00a0\u202f]/g, " ").includes(x), { timeout }, t);
const listo = () => page.waitForFunction(() => !/Cargando/.test(document.body.innerText), { timeout: 20000 });
const ir = async (ruta) => { await page.goto(BASE + ruta, { waitUntil: "networkidle0" }); await listo(); await espera(400); };
async function ingresar(cuenta) {
  await page.goto(BASE + "/login", { waitUntil: "networkidle0" });
  await page.evaluate(() => sessionStorage.clear());
  await page.reload({ waitUntil: "networkidle0" });
  await page.waitForSelector("#codigoCuenta");
  await page.type("#codigoCuenta", cuenta);
  await page.type("#password", CLAVE);
  await page.click("button[type=submit]");
  await page.waitForFunction(() => !location.hash.startsWith("#/login"), { timeout: 15000 });
  await listo();
  await espera(600);
}
async function salir() {
  await page.goto(BASE + "/", { waitUntil: "networkidle0" });
  await page.evaluate(() => sessionStorage.clear());
  await page.reload({ waitUntil: "networkidle0" });
}
const api = (metodo, ruta, cuerpo) => page.evaluate(async (m, r, c) => {
  const t = sessionStorage.getItem("tm_token");
  const res = await fetch("/api/v1" + r, { method: m,
    headers: { ...(t ? { Authorization: "Bearer " + t } : {}), ...(c ? { "Content-Type": "application/json" } : {}) },
    body: c ? JSON.stringify(c) : undefined });
  let b = null;
  try { b = await res.json(); } catch { /* sin cuerpo */ }
  return { status: res.status, body: b };
}, metodo, ruta, cuerpo ?? null);
/** Hace clic en el primer botón (o enlace) visible cuyo texto empieza con {@code t}. */
async function clic(t, selector = "button, a, [role=tab]") {
  const ok = await page.evaluate((x, s) => {
    const el = [...(document.querySelector("[role=dialog]") ?? document).querySelectorAll(s)].find((b) => b.offsetParent !== null && b.textContent.replace(/\s+/g, " ").trim().startsWith(x));
    if (!el) return false;
    el.scrollIntoView({ block: "center" });
    el.click();
    return true;
  }, t, selector);
  if (!ok) throw new Error(`No se encontró «${t}»`);
  await espera(700);
}
/** Elige una opción de un <select> por su id o por la etiqueta de su campo. */
async function elegir(selectorOEtiqueta, valor) {
  const ok = await page.evaluate((s, v) => {
    let el = s.startsWith("#") ? document.querySelector(s) : null;
    if (!el) {
      const raiz = document.querySelector("[role=dialog]") ?? document;
      const l = [...raiz.querySelectorAll("label")].find((x) => x.offsetParent !== null && x.textContent.trim().startsWith(s));
      el = l ? document.getElementById(l.htmlFor) : null;
    }
    if (!el) return false;
    const setter = Object.getOwnPropertyDescriptor(HTMLSelectElement.prototype, "value").set;
    setter.call(el, v);
    el.dispatchEvent(new Event("change", { bubbles: true }));
    return true;
  }, selectorOEtiqueta, valor);
  if (!ok) throw new Error(`No se encontró el campo «${selectorOEtiqueta}»`);
  await espera(900);
}
async function fijarInput(etiqueta, valor) {
  const ok = await page.evaluate((s, v) => {
    const raiz = document.querySelector("[role=dialog]") ?? document;
      const l = [...raiz.querySelectorAll("label")].find((x) => x.offsetParent !== null && x.textContent.trim().startsWith(s));
    const el = l ? document.getElementById(l.htmlFor) : null;
    if (!el) return false;
    const proto = el.tagName === "TEXTAREA" ? HTMLTextAreaElement.prototype : HTMLInputElement.prototype;
    Object.getOwnPropertyDescriptor(proto, "value").set.call(el, v);
    el.dispatchEvent(new Event("input", { bubbles: true }));
    el.dispatchEvent(new Event("change", { bubbles: true }));
    return true;
  }, etiqueta, valor);
  if (!ok) throw new Error(`No se encontró el campo «${etiqueta}»`);
}
const hoyLima = () => new Intl.DateTimeFormat("en-CA", { timeZone: "America/Lima" }).format(new Date());
const masDias = (n) => { const d = new Date(hoyLima() + "T12:00:00Z"); d.setUTCDate(d.getUTCDate() + n); return d.toISOString().slice(0, 10); };

// ---------------------------------------------------------------- pasos
const pasos = [];
let n = 0;
async function paso(nombre, cuenta, fn) {
  n += 1;
  const id = String(n).padStart(2, "0");
  const t0 = Date.now();
  try {
    const detalle = await fn();
    pasos.push({ paso: id, nombre, cuenta, estado: "OK", detalle: detalle ?? "", ms: Date.now() - t0 });
    console.log(`OK    ${id} ${nombre}${detalle ? " — " + detalle : ""}`);
  } catch (e) {
    pasos.push({ paso: id, nombre, cuenta, estado: "FALLA", detalle: e.message, ms: Date.now() - t0 });
    console.log(`FALLA ${id} ${nombre} — ${e.message}`);
  }
  try { await page.screenshot({ path: path.join(SHOTS, `${id}-${nombre.toLowerCase().normalize("NFD").replace(/[^a-z0-9]+/g, "-").replace(/^-|-$/g, "")}.png`), fullPage: false }); } catch { /* sin captura */ }
}
const exigir = (cond, msg) => { if (!cond) throw new Error(msg); };

const CUENTAS = { "comprador-01": "COMPRADOR", "revisor-01": "REVISOR", "gestor-01": "GESTOR", "asesor-01": "ASESOR",
  "especialista-01": "ESPECIALISTA", "propietario-01": "PROPIETARIO" };

await paso("Login por rol", "las 6 cuentas de ejemplo", async () => {
  const vistos = [];
  for (const [cuenta, rol] of Object.entries(CUENTAS)) {
    await ingresar(cuenta);
    const yo = await api("GET", "/auth/me");
    exigir(yo.status === 200, `${cuenta}: /auth/me respondió ${yo.status}`);
    const r = JSON.stringify(yo.body);
    exigir(r.includes(rol), `${cuenta}: se esperaba el rol ${rol} y vino ${r.slice(0, 120)}`);
    vistos.push(`${cuenta}=${rol}`);
  }
  await salir();
  return vistos.join(", ");
});

await paso("Filtro por posicion (RF49)", "visitante", async () => {
  await ir("/inmuebles?posicion=ESQUINA");
  if (!(await page.$("#f-posicion"))) { try { await clic("Más filtros"); } catch { /* ya visible */ } }
  const sel = await page.$eval("#f-posicion", (e) => e.value).catch(() => null);
  exigir(sel === "ESQUINA", `el filtro de posición no quedó en Esquina (${sel})`);
  const t = await texto();
  exigir(/Altos de Ventisca/.test(t), "no aparecen lotes de Altos de Ventisca con el filtro Esquina");
  exigir(t.includes("Los lotes sin dato de posición no aparecen con este filtro."), "falta el aviso del filtro");
  const r = await (await fetch("http://localhost:5173/api/v1/publico/inmuebles?posicion=parque")).json();
  const r2 = await (await fetch("http://localhost:5173/api/v1/publico/inmuebles?posicion=avenida")).json();
  const r3 = await (await fetch("http://localhost:5173/api/v1/publico/inmuebles?posicion=esquina")).json();
  exigir(r.total > 0 && r2.total > 0 && r3.total > 0, `totales esquina/parque/avenida: ${r3.total}/${r.total}/${r2.total}`);
  return `esquina ${r3.total}, parque ${r.total}, avenida ${r2.total} (lotes de ejemplo de Altos de Ventisca)`;
});

await paso("Plano con estado notorio (RF40, RF43)", "visitante", async () => {
  await ir("/proyectos/altos-de-ventisca");
  await conTexto("Plano de lotes");
  const t = await texto();
  const cuenta = (e) => Number(new RegExp(e + String.raw`\s*\((\d+)\)`).exec(t)?.[1] ?? 0);
  const disp = cuenta("Disponible"), sep = cuenta("Separado"), ven = cuenta("Vendido");
  exigir(sep > 0 && ven > 0, `leyenda del plano: ${disp} disponibles, ${sep} separados, ${ven} vendidos`);
  const sellos = await page.evaluate(() => [...document.querySelectorAll("*")].filter((e) => e.children.length === 0
    && /^(VENDIDO|SEPARADO)$/.test(e.textContent.trim())).length);
  exigir(sellos > 0, "los lotes no llevan la etiqueta de estado en texto");
  await page.evaluate(() => [...document.querySelectorAll("h2,h3")].find((h) => /Plano de lotes/.test(h.textContent))?.scrollIntoView({ block: "start" }));
  await espera(400);
  return `${disp} disponibles, ${sep} separados, ${ven} vendidos; ${sellos} lotes con sello de estado en texto`;
});

await paso("Alerta del dia (RF37)", "asesor-01", async () => {
  await ingresar("asesor-01");
  await page.waitForSelector("[data-alerta-dia]", { timeout: 20000 });
  const t = await page.$eval("[data-alerta-dia]", (e) => e.innerText);
  exigir(/Pedro/.test(t) && /Llamada/i.test(t), `la alerta no muestra la llamada de hoy de Pedro: ${t.slice(0, 200)}`);
  return t.replace(/\s+/g, " ").slice(0, 160);
});

await paso("Panel del asesor (RF33)", "asesor-01", async () => {
  await ir("/panel");
  await page.waitForSelector("[data-embudo-panel], [data-etapa]", { timeout: 20000 });
  const etapas = await page.$$eval("[data-etapa]", (els) => els.length);
  exigir(etapas >= 5, `el tablero muestra ${etapas} etapas`);
  const t = await texto();
  return `${etapas} etapas en el tablero; ${/asesor-01/.test(t) ? "con asesor-01" : ""}`;
});

let jorgeId = null;
await paso("Agendar cita (RF35)", "asesor-01", async () => {
  const lista = await api("GET", "/interesados");
  const jorge = (lista.body?.items ?? lista.body ?? []).find((i) => i.nombre === "Jorge");
  exigir(jorge, "no está Jorge en la bandeja");
  jorgeId = jorge.id;
  await ir("/interesados");
  await clic("Jorge", "ul button");
  await page.waitForSelector("[data-formulario-cita]", { timeout: 15000 });
  await page.$eval("[data-formulario-cita]", (e) => e.scrollIntoView({ block: "center" }));
  await elegir("Tipo", "LLAMADA");
  await fijarInput("Fecha principal", masDias(1));
  await espera(300);
  await clic("Agendar cita", "[data-formulario-cita] button");
  await espera(1200);
  const det = await api("GET", `/interesados/${jorgeId}`);
  const citas = det.body?.citas ?? [];
  exigir(citas.some((c) => (c.fechaAcordada ?? c.fecha1) === masDias(1)), `la cita no quedó (${JSON.stringify(citas).slice(0, 200)})`);
  return `llamada de Jorge para ${masDias(1)}`;
});

let anaId = null;
await paso("Mover etapa y separar el lote (RF36, RF41)", "asesor-01", async () => {
  const lista = await api("GET", "/interesados");
  const ana = (lista.body?.items ?? lista.body ?? []).find((i) => i.nombre === "Ana");
  exigir(ana, "no está Ana en la bandeja");
  anaId = ana.id;
  // Cierra la ficha de Jorge (paso anterior) y vuelve a la bandeja.
  await page.keyboard.press("Escape");
  await ir("/interesados");
  await page.reload({ waitUntil: "networkidle0" });
  await listo();
  await clic("Ana", "ul button");
  await page.waitForFunction(() => [...(document.querySelector("[role=dialog]") ?? document).querySelectorAll("label")].some((l) => l.textContent.trim().startsWith("Etapa") && l.offsetParent), { timeout: 15000 });
  await elegir("Etapa", "VISITA_REALIZADA");
  await conTexto("Etapa cambiada a");
  await elegir("Etapa", "SEPARACION");
  await espera(1500);
  let det = await api("GET", `/interesados/${anaId}`);
  if (!det.body?.separacion && det.body?.puedeMarcarLote) {
    await clic("Marcar el lote separado");
    await espera(1500);
    det = await api("GET", `/interesados/${anaId}`);
  }
  exigir(det.body?.separacion, "el lote de Ana no quedó separado");
  await page.waitForSelector("[data-panel-separacion]", { timeout: 10000 });
  await page.$eval("[data-panel-separacion]", (e) => e.scrollIntoView({ block: "center" }));
  return `${det.body.interes?.referencia ?? "lote"} separado para Ana`;
});

await paso("Liberar el lote con motivo (RF42)", "asesor-01", async () => {
  await page.$eval("[data-panel-separacion]", (e) => e.scrollIntoView({ block: "center" }));
  await fijarInput("Motivo de la liberación", "Prueba de la demostración: el cliente desistió");
  await espera(300);
  await clic("Liberar la separación");
  await espera(1500);
  const det = await api("GET", `/interesados/${anaId}`);
  exigir(!det.body?.separacion, "la separación sigue vigente");
  return `etapa ahora: ${det.body?.interes?.etapaEtiqueta ?? det.body?.interes?.etapa}`;
});

await paso("Reporte por asesor y export (RF34)", "asesor-01", async () => {
  await ir("/panel");
  await clic("Reporte", "[role=tab]");
  await page.waitForSelector("[data-atajo]", { timeout: 15000 });
  const atajos = await page.$$eval("[data-atajo]", (els) => els.map((e) => e.getAttribute("data-atajo")));
  // Los últimos 30 días, para incluir lo precargado (notas y etapas de hasta 30 días atrás).
  const amplio = `${masDias(-30)} a ${hoyLima()}`;
  await fijarInput("Desde", masDias(-30));
  await fijarInput("Hasta", hoyLima());
  await espera(1500);
  await page.waitForSelector("[data-fila-reporte]", { timeout: 15000 });
  const filas = await page.$$eval("[data-fila-reporte]", (els) => els.length);
  exigir(filas > 0, "el reporte no tiene filas");
  const antes = new Set(readdirSync(DESCARGAS));
  await page.click("[data-exportar-reporte]");
  let archivo = null;
  for (let i = 0; i < 30 && !archivo; i++) {
    await espera(500);
    archivo = readdirSync(DESCARGAS).find((f) => !antes.has(f) && !f.endsWith(".crdownload"));
  }
  exigir(archivo, "no se descargó el archivo del reporte");
  const contenido = readFileSync(path.join(DESCARGAS, archivo), "utf8");
  const lineas = contenido.trim().split(/\r?\n/);
  exigir(lineas.length > 1, "el archivo exportado no tiene filas");
  exigir(!/@example\.com|DNI/.test(contenido), "el reporte exportado trae datos de contacto");
  return `${atajos.length} atajos; periodo ${amplio}: ${filas} filas en pantalla; ${archivo} con ${lineas.length - 1} filas`;
});

await paso("Cargar los lotes reales de Sol de Carhuaz (CSV del kit)", "asesor-01", async () => {
  // Como en el paso 5 del guion v1.0: la lista real de LedCons (214 lotes). Sin lotes, el proyecto no tiene página pública.
  await ingresar("asesor-01");
  const contenido = readFileSync(path.join(RAIZ, "docs", "demo", "kit", "sol-de-carhuaz-iv-etapa-lotes.csv"), "utf8");
  const r = await page.evaluate(async (texto) => {
    const t = sessionStorage.getItem("tm_token");
    const fd = new FormData();
    fd.append("archivo", new Blob([texto], { type: "text/csv" }), "sol-de-carhuaz-iv-etapa-lotes.csv");
    const res = await fetch("/api/v1/proyectos/sol-de-carhuaz-iv-etapa/lotes/carga", { method: "POST", headers: { Authorization: "Bearer " + t }, body: fd });
    return { status: res.status, body: await res.json().catch(() => null) };
  }, contenido);
  exigir(r.status === 200, `la carga respondió ${r.status}`);
  return `${r.body?.creados} lotes creados`;
});

await paso("Respaldo legal publico (RF48)", "visitante", async () => {
  await salir();
  await ir("/proyectos/sol-de-carhuaz-iv-etapa");
  await page.waitForSelector("[data-respaldo-legal]", { timeout: 20000 });
  const estado = await page.$eval("[data-respaldo-legal]", (e) => e.getAttribute("data-respaldo-legal"));
  exigir(estado === "disponible", `respaldo: ${estado}`);
  await page.$eval("[data-respaldo-legal]", (e) => e.scrollIntoView({ block: "start" }));
  const t = await texto();
  exigir(t.includes("1110••••") || t.includes("El número de partida se muestra completo al iniciar sesión."), "la partida no sale oculta sin sesión");
  exigir(t.includes("Habilitación urbana aprobada") || /Habilitaci/.test(t), "falta el estado legal");
  return "datos registrales no personales visibles; partida oculta sin sesión";
});

await paso("Respaldo legal: subir el documento (RF48)", "gestor-01", async () => {
  await ingresar("gestor-01");
  await ir("/proyectos");
  await page.click('[data-respaldo-legal-proyecto="sol-de-carhuaz-iv-etapa"]');
  await page.waitForSelector("[data-archivo-respaldo]", { timeout: 15000 });
  // PDF mínimo, generado aquí y marcado como EJEMPLO: solo prueba el flujo de carga, no es un documento de LedCons.
  const pdf = path.join(DATOS, "EJEMPLO-documento-de-prueba.pdf");
  writeFileSync(pdf, minimoPdf("EJEMPLO - documento de prueba del recorrido (no es un documento de SUNARP ni de LedCons)"));
  const input = await page.$("[data-archivo-respaldo]");
  await input.uploadFile(pdf);
  await fijarInput("Nombre (opcional)", "EJEMPLO de prueba del recorrido");
  await espera(300);
  await page.click("[data-subir-respaldo]");
  await espera(2000);
  const r = await api("GET", "/proyectos/sol-de-carhuaz-iv-etapa/respaldo-legal");
  exigir((r.body?.documentos ?? []).length > 0, `no quedó el documento (${r.status})`);
  return `${r.body.documentos.length} documento(s) en Sol de Carhuaz`;
});

await paso("Respaldo legal con su documento (RF48)", "comprador-01", async () => {
  await ingresar("comprador-01");
  await ir("/proyectos/sol-de-carhuaz-iv-etapa");
  await page.waitForSelector("[data-documento-respaldo]", { timeout: 15000 });
  await page.$eval("[data-respaldo-legal]", (e) => e.scrollIntoView({ block: "start" }));
  const ver = await page.$("[data-ver-respaldo]");
  exigir(ver, "con sesión no aparece «Ver documento (PDF)»");
  const id = await ver.evaluate((e) => e.getAttribute("data-ver-respaldo"));
  const pdf = await page.evaluate(async (i) => {
    const t = sessionStorage.getItem("tm_token");
    const r = await fetch(`/api/v1/proyectos/sol-de-carhuaz-iv-etapa/respaldo-legal/documentos/${i}`, { headers: { Authorization: "Bearer " + t } });
    return { status: r.status, tipo: r.headers.get("content-type") };
  }, id);
  exigir(pdf.status === 200 && /pdf/.test(pdf.tipo ?? ""), `el PDF respondió ${pdf.status} ${pdf.tipo}`);
  const sinSesion = await fetch(`http://localhost:5173/api/v1/proyectos/sol-de-carhuaz-iv-etapa/respaldo-legal/documentos/${id}`);
  exigir(sinSesion.status === 401, `sin sesión el PDF respondió ${sinSesion.status}`);
  return "el comprador abre el PDF; sin sesión pide iniciar sesión (401)";
});

await browser.close();
apagar();

function minimoPdf(linea) {
  const t = linea.replace(/[()\\]/g, "");
  const objs = ["<< /Type /Catalog /Pages 2 0 R >>", "<< /Type /Pages /Kids [3 0 R] /Count 1 >>",
    "<< /Type /Page /Parent 2 0 R /MediaBox [0 0 595 842] /Contents 4 0 R /Resources << /Font << /F1 5 0 R >> >> >>",
    null, "<< /Type /Font /Subtype /Type1 /BaseFont /Helvetica >>"];
  const flujo = `BT /F1 12 Tf 40 800 Td (${t}) Tj ET`;
  objs[3] = `<< /Length ${flujo.length} >>\nstream\n${flujo}\nendstream`;
  let s = "%PDF-1.4\n";
  const offs = [];
  objs.forEach((o, i) => { offs.push(s.length); s += `${i + 1} 0 obj\n${o}\nendobj\n`; });
  const xref = s.length;
  s += `xref\n0 ${objs.length + 1}\n0000000000 65535 f \n` + offs.map((o) => `${String(o).padStart(10, "0")} 00000 n \n`).join("");
  s += `trailer\n<< /Size ${objs.length + 1} /Root 1 0 R >>\nstartxref\n${xref}\n%%EOF\n`;
  return Buffer.from(s, "latin1");
}

const ok = pasos.filter((p) => p.estado === "OK").length;
const resultado = { fecha: new Date().toISOString(), hoyLima: hoyLima(), jar: JAR, pasos, ok, total: pasos.length,
  erroresConsola: errores, respuestas5xxO409: respuestasError, salida: SALIDA };
writeFileSync(path.join(SALIDA, "RESULTADO-recorrido-v20.json"), JSON.stringify(resultado, null, 2));
console.log(`\n${ok} de ${pasos.length} pasos correctos. Errores de consola: ${errores.length}. Respuestas 5xx/409: ${respuestasError.length}.`);
if (errores.length) console.log(errores.slice(0, 10).join("\n"));
if (respuestasError.length) console.log(respuestasError.slice(0, 10).join("\n"));
console.log(`Capturas y resultado (fuera del repositorio): ${SALIDA}`);
process.exit(ok === pasos.length && respuestasError.length === 0 ? 0 : 1);
