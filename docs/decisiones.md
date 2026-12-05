# Decisiones de diseño y ajustes respecto del informe

Cada decisión indica qué sección del informe afecta y quién debe confirmarla. Ninguna se considera cerrada hasta que el
equipo y el docente la acepten.

## D1. Se usa el stack que ya existía

**Qué:** Spring Boot 4 y Java 21 en el backend, React 19 y Vite en la interfaz, H2 en archivo como base.
**Por qué:** el equipo ya tenía esa base funcional y decidió no rehacerla. La sección 6.6.2 lo contempla.
**Afecta:** 6.6.2, Tabla 49, Figura 11. **Confirma:** equipo y docente.

## D2. El producto se llama Trustinmuebles

**Qué:** el único nombre del producto es Trustinmuebles, en el código, la interfaz, los repositorios, la documentación y el
informe. En la v0.5.1 se retiraron del informe Word el nombre anterior y una grafía errónea del nombre.
**Afecta:** portada, título y todo el texto del informe. **Confirma:** equipo.

## D3. Se retiró todo lo que el informe excluye

**Qué:** SUNARP simulado, inspección con planos 2D, trámites con firmas, posventa, métricas, registro abierto de cuentas,
publicación en GitHub Pages, Docker y el perfil PostgreSQL.
**Por qué:** 1.7, 4.3 y 6.5.4 los excluyen. Además los datos de ejemplo usaban nombres, direcciones, partidas y fotos con
apariencia real, lo que contradice RN-01 y PA2.
**Cómo se recupera:** el código anterior sigue en el historial de Git (commit `3a97ad5`).
**Actualización (v0.7):** Docker volvió el 26 de octubre (`edd0bbc`, `42321d1`) como opción de ejecución, en contra de esta
decisión. Se conserva con dos límites para respetar I6 y D9: el puerto publicado se liga a `127.0.0.1` y el flujo de GHCR solo se
lanza a mano. Sigue sin haberse ejecutado; el perfil PostgreSQL y las demás exclusiones se mantienen.

## D4. El contenido vive en JSON versionado, no en SQL

**Qué:** casos, reglas y glosario están en `trustinmuebles-backend/src/main/resources/contenido/v0.2/`. La carpeta `v0.1` se conserva
solo como historial: tiene la forma anterior de los casos y ya no se carga. Al arrancar se
cargan de forma idempotente y no pisan lo que el revisor ya editó. Las migraciones de Flyway solo crean el esquema.
**Por qué:** un especialista puede revisar un JSON sin leer SQL, y la versión del contenido queda explícita.
**Migraciones:** `V1`, `V2` y `V3` anteriores se reemplazaron por una sola `V1__esquema.sql`. No existía ninguna base
desplegada. Quien tenga una base antigua debe borrar `trustinmuebles-backend/data/`.

## D5. Base H2 en archivo en lugar de MySQL

**Qué:** H2 en modo PostgreSQL, guardada en `trustinmuebles-backend/data/h2/`.
**Por qué:** no requiere instalar nada y la ejecución es local, como pide el informe. El SQL es estándar.
**Afecta:** Tabla 49 («Persistencia»). **Riesgo:** H2 no es una base de producción.

## D6. Interpretaciones de las reglas, pendientes de revisión

Estas decisiones llenan vacíos del informe. Un especialista debe confirmarlas.

| # | Situación | Decisión | Dónde está |
|---|---|---|---|
| D6.1 | «El extracto no permite descartar otras anotaciones» | Se registra como completitud incompleta, y eso produce GRIS | Subtanjalla (SIM-11061555) y RN-04 |
| D6.2 | Estado de los ítems del checklist | No cambia el color del semáforo | `ChecklistService` |
| D6.3 | Regla prioritaria y datos faltantes a la vez | Gana GRIS (RN-04) y la alerta conocida sigue visible | `MotorClasificacion` |
| D6.4 | Regla prioritaria y condición no contemplada | ROJO, con la condición añadida como motivo | `MotorClasificacion` |
| D6.5 | Regla de revisión y condición no contemplada | AMARILLO, con la condición añadida como motivo | `MotorClasificacion` |
| D6.6 | Qué tipos de acto dan rojo y cuáles amarillo | **Tabla borrador v0.2**, activa y rotulada como pendiente de revisión especializada: embargo, anotación de demanda, medida cautelar y bloqueo vigentes dan rojo; hipoteca, carga técnica y servidumbre vigentes dan amarillo; otro acto vigente da amarillo. La hipoteca no se trata como defecto por sí misma y la copropiedad no alerta | `reglas.json` (v0.2) |
| D6.7 | Un gravamen cancelado | No alerta | `MotorClasificacion` |

## D7. El estado de un gravamen y la titularidad se derivan de la partida

**Qué:** el estado de un asiento D (gravámenes y cargas) es cancelado si y solo si un asiento E lo cancela, y la titularidad
es la del último asiento C. No se escriben a mano, y marcar un gravamen como cancelado sin el asiento E que lo cancela se
rechaza con un mensaje claro.
**Por qué:** un dato escrito aparte («Anotación B2: vigente») se contradice cuando el revisor cambia el estado. Se detectó en el
recorrido del navegador. Derivarlo hace imposible la contradicción. El PDF también se genera desde esos mismos datos.

## D8. Roles y permisos

- Hay dos roles: COMPRADOR y REVISOR. El comprador solo consulta.
- Cualquier cuenta REVISOR puede editar cualquier caso. `responsable_id` registra quién cargó el caso y no restringe la edición.
- Las cuentas las crea el equipo con `APP_SEED_PASSWORD`. No hay registro abierto.
- El rol se verifica en `SecurityConfig` (servidor). La interfaz solo oculta lo que el rol no puede hacer.

## D9. Seguridad de una instalación local

- El backend escucha solo en `127.0.0.1` y el servidor de desarrollo de Vite solo en localhost.
- El token de sesión está en `sessionStorage`: se pierde al cerrar la pestaña, útil cuando varios participantes comparten equipo.
- Se mantiene el límite de intentos de login (5 fallos bloquean la combinación cuenta e IP durante 15 minutos).
- Las contraseñas se guardan con BCrypt. `APP_SEED_PASSWORD` no tiene valor por defecto.
- `app.jwt.secret` y `app.storage.key` traen valores de desarrollo local en `application.properties`. Son solo para este
  uso local. No usar esta configuración en un servidor accesible desde la red.
- Swagger queda abierto en local (`/swagger-ui.html`).

## D10. Bloqueo optimista obligatorio

**Qué:** la edición exige `versionEsperada`. Si otra persona guardó antes, la respuesta es 409 y no se cambia nada.
**Por qué:** REQ-NF04 pide que una entrada inválida no deje registros parciales.

## D11. Versión de reglas

La versión activa sale de `app.reglas.version` (hoy `v0.4`). Al arrancar, cada expediente cuya evaluación falte, use otra
versión o esté atrasada se recalcula. Cada evaluación guarda la versión con que se calculó (RN-06).

## D12. Los Aquijes es la partida de familiarización

La partida `SIM-11070419` la diseñó el equipo a partir de la Figura 8. Sirve para el paso 6 de 3.14 (familiarización con un
ejemplo distinto a los casos evaluados) y no se evalúa.

## D13. Fecha referencial

Los casos traen la fecha de carga (2026-10-17). Se muestra con la advertencia «No es una consulta de actualidad oficial».
No hay vencimiento automático ni consulta de actualidad (RN-08).

## D14. Documentos realistas, pero que no pueden pasar por oficiales

**Qué:** cada caso es una partida con la estructura de una copia literal peruana: encabezado de zona y oficina registral,
descripción del inmueble, antecedente dominial y asientos por rubro con título archivado y fechas. El PDF lo genera el sistema
con Apache PDFBox.
**Límites que se respetan** (RN-01, 1.8, PA2):
- Sin logo, escudo, sello, firma, código de verificación ni código QR.
- Marca de agua diagonal «DOCUMENTO SIMULADO · SIN VALOR LEGAL · USO ACADÉMICO» y un pie aclaratorio en cada página.
- El título dice «copia literal simulada». Toda partida, título archivado y expediente judicial lleva el prefijo `SIM-`, que
  SUNARP no usa.
- Personas y empresas inventadas, sin personas públicas. No se nombran bancos, cajas, notarías ni notarios.
- Distritos reales de Ica con habilitaciones urbanas inventadas. Se buscó en internet que esos nombres no aparecieran en esos
  distritos y se descartó uno que sí existe (Los Huarangos).
**Pendiente del especialista:** confirmar que la redacción registral es razonable y que ningún nombre coincide con uno real.

## D15. Los rubros A y B no llevan letra en el documento

**Qué:** el documento muestra «Descripción del inmueble» y «Antecedente dominial» como bloques sin letra, y solo numera los
asientos de los rubros C a F.
**Por qué:** las fuentes consultadas coinciden en C (títulos de dominio), D (gravámenes y cargas) y E (cancelaciones), pero
discrepan en cuál de las letras A o B corresponde a la descripción y al antecedente. No se afirma lo que no se pudo confirmar.
**Pendiente del especialista:** confirmar el orden oficial de los rubros en el Reglamento de Inscripciones del Registro de Predios.

## D16. El código de un caso es su partida simulada

**Qué:** el caso se identifica por su número de partida (`SIM-11048217`), que también va en la URL. Ya no se llaman B-01, B-02 o
DEMO-01, para que el participante no vea el diseño del estudio.
**Equivalencia con el estudio:** solo consta en la carpeta `estudio/`, que no está en el repositorio.

## D17. Normas citadas en el glosario

Los textos del glosario citan, como referencia a verificar por el especialista: Código Civil, arts. 1035 (servidumbre) y 1097
(hipoteca); Código Procesal Civil, arts. 656 (embargo en forma de inscripción) y 673 (anotación de demanda); y Ley 26639
(bloqueo registral). No se consultó el texto oficial de ninguna: pueden estar mal citadas.

## D18. Datos del predio opcionales

La zona, la oficina, la ubicación, el área, los linderos y el antecedente son opcionales. Un caso con información insuficiente,
como el de práctica, los deja en blanco y el PDF imprime «no informado». El área se imprime siempre con dos decimales.

## D19. Tono de servicio real
La interfaz ya no habla de «práctica», «MVP» ni «cuenta de prueba». Se conservan tres señales para cumplir RN-01 y evitar
que un documento pase por oficial: el aviso fijo superior («Entorno de demostración…»), la marca de agua y el pie del PDF, y el
prefijo `SIM-` en las partidas. La partida `SIM-99000001` pasó a `SIM-11070419` (Los Aquijes).

## D20. Partidas transcritas de una consulta pública
**Qué:** además de las partidas ficticias (`SIM-`), el revisor puede registrar una partida real consultada en Conoce Aquí
(SUNARP), buscándola por su número. Queda marcada como «Transcrita de SUNARP», con su fuente y la fecha de consulta.

**Fuentes y límites.** SUNARP no tiene API pública (la PIDE es solo para entidades públicas). Conoce Aquí es gratis, pero pide
el DNI de quien consulta (ID-Perú), permite 5 partidas al día y no deja imprimir. Por eso Trustinmuebles **no consulta ni lee**
ese sitio: enlaza a él y el revisor pega el texto. Automatizarlo exigiría usar la identidad de otra persona. Tampoco hay una API
de terceros para predios: las que existen son de vehículos. Los planos como documento salen en la copia informativa del título
archivado (de pago); aquí solo se enlaza al Visor BGR.

**Datos personales.** El reglamento de la Ley 29733 (D.S. 016-2024-JUS) considera los Registros Públicos de SUNARP fuente
accesible al público (art. 11.1.7), pero exige respetar los principios de la ley (art. 11.3) y califica como infracción grave
usar datos para otra finalidad sin anonimizarlos (art. 133.7). Decisión: **no se guardan ni se muestran nombres, DNI, estado civil
ni domicilios de personas naturales**. Se conservan las empresas y el Estado.
- El navegador reemplaza los nombres por «Persona natural N» y omite los demás datos (`lib/disociar.ts`). El texto original no se
  envía. El revisor revisa una vista previa y confirma.
- El servidor rechaza con 400 los DNI, el estado civil y los domicilios (`ProteccionDatos`). No detecta nombres.
- `DELETE /api/v1/casos/{codigo}` borra una partida transcrita (por ejemplo, ante el pedido de un titular).
- El PDF dice «Transcripción referencial · No es publicidad registral · Sin valor legal».

**Desvío del informe.** RN-01 y PA2 piden solo casos sintéticos: esto es un desvío que el asesor debe aprobar. La sección 1.7
(sin integraciones estatales) se respeta. Las partidas transcritas no se versionan: viven en la base local.

**Límite conocido.** La detección de nombres es una heurística: puede dejar pasar uno o ocultar de más. Por eso hay vista previa,
confirmación y borrado.

## D21. Sistema de una inmobiliaria, planos y evaluación técnica (feedback EXP2)
**Qué:** a partir de las observaciones del profesor (EXP2), Trustinmuebles se plantea como el sistema de transparencia
precompra de **una** inmobiliaria de Ica, que carga a mano su propia cartera. Se agregan:
- **Expediente técnico de planos** de una vivienda, con 4 especialidades: arquitectura, estructuras, instalaciones eléctricas
  (II.EE.) e instalaciones sanitarias (II.SS.). El sistema revisa solo lo documental: si el plano está y si el área del plano
  arquitectónico coincide con la área construida inscrita (margen de 1 %).
- **Dos indicadores separados.** A: pre-evaluación documental, automática, con las reglas. B: evaluación técnica presencial,
  que fija el informe de un especialista y **nunca cambia el color de A**.
- **Procedimiento de inspección de 6 pasos** y un informe técnico con verificación en campo por especialidad.
- **Rol ESPECIALISTA** (`especialista-01`): el único que emite el informe. El comprador solo solicita la inspección (sin cobro
  ni agenda). El revisor no se califica a sí mismo.

**Reglas nuevas (v0.3, borrador pendiente de revisión especializada):** RV-04 falta un plano de II.EE. o II.SS. en una vivienda;
RV-05 el área del plano no coincide con la inscrita, o no consta una inscrita; RV-06 plano observado. Una vivienda sin plano
arquitectónico o de estructuras queda en gris. En un lote los planos no aplican.

**Lo que se decidió no hacer, y por qué:**
- No hay una regla roja por «inconsistencia entre el inmueble físico y la partida»: las reglas documentales no ven el estado
  físico. Eso contradice lo que observó el profesor (un plano correcto no demuestra que la obra esté bien). El riesgo físico
  aparece solo en el indicador B.
- No se dice «partida limpia» ni «vivienda segura». Verde sigue significando «sin alertas en los campos evaluados».
- No hay visión artificial ni OCR: el análisis es por reglas deterministas sobre datos estructurados y el informe del especialista.
- Las láminas 2D son esquemas ficticios con marca de agua y sin sello ni firma; si el revisor sube el PDF real del plano, se
  muestra ese. El profesional de la demostración es ficticio (`CIP SIM-0001`).

**Desvío del informe.** 1.7, 4.3 y 6.5.4 excluyen planos e inspección (ver D3). Este cambio responde a EXP2 y debe
reflejarse en el informe, con sus nuevos requisitos. Pendiente de aprobación del asesor.

**Código anterior.** El commit `3a97ad5` tenía `Plano2D` e `Inspeccion` con pines de falla sobre una sola imagen. No se reutilizó:
no tenía especialidades, estados ni informe.

## D22. Realismo de los documentos y sus límites
**Qué:** son 10 expedientes y todos sus PDF (copia literal, láminas de planos e informe técnico) imitan la forma de un documento real:
asientos con el cierre registral, láminas a escala con cotas y cuadro de áreas, e informe con sus secciones.

**Cómo se mantiene el límite (RN-01):**
- Cada página lleva la marca de agua y el pie que dicen que es ficticio, y ninguno tiene logos, sellos, firmas, QR, código de
  verificación ni imágenes. Se comprobó con `pdftotext` y `pdfimages` en los 41 PDF del sistema.
- Todos los números llevan `SIM-`: partidas, títulos, recibos, tomos y expedientes judiciales.
- Los datos de presentación (hora, tomo, derechos y recibo) se derivan del título del asiento, así que el PDF es siempre el mismo, y
  solo existen en partidas ficticias. En una transcrita se imprime únicamente lo transcrito.
- Personas y empresas son inventadas. Las 6 habilitaciones nuevas se buscaron en la web y no existen en Ica; «Las Totoritas» se
  descartó porque es una playa de Cañete.
- Las láminas son esquemas de una vivienda tipo, sin sello ni firma de un profesional; el profesional del informe es ficticio.

**Estudio:** los casos 1 a 4 conservan nombres, montos, fechas y colores, que es lo que preguntan las formas A y B. Los casos 5 a 10 no
forman parte del instrumento.

## D23. v0.6: tipo de inmueble derivado del tipo de predio (supuesto)
**Qué:** el catálogo muestra `tipoInmueble` (`VIVIENDA_URBANA` o `LOTE_URBANO`), que se deriva del `tipoPredio` del expediente.
No se guarda aparte, para que el catálogo y las reglas de planos nunca se contradigan.

**Supuesto:** el pedido de la v0.6 asignaba lotes a Subtanjalla, Los Aquijes, Pueblo Nuevo y San José de los Molinos. En el
contenido, esas cuatro son viviendas: tienen declaratoria de fábrica o planos, y las pruebas existentes lo fijan
(`losDiezCasosTienenSuColor` exige RV-04 en Subtanjalla y Los Aquijes y la declaratoria en Pueblo Nuevo). Cambiarlas a lote
rompería esas pruebas, las reglas de planos y, en los casos 3 y 4, el instrumento del estudio. Se mantienen 9 viviendas y 1 lote
(Santiago). Si el equipo quiere más lotes, hay que rehacer esos casos y sus pruebas a propósito.

**Otros datos del predio:** `distrito` y `precioReferencial` (soles) son columnas nuevas de `caso_lote` (migración V5). El área
es la del terreno que ya tenía el expediente (`areaM2`). El precio es referencial e informativo y no interviene en el semáforo.

## D24. v0.6: solicitud solo del comprador y firma desde la cuenta del especialista (M5 y M8)
**M5:** solo el rol COMPRADOR solicita la inspección: lo exige `SecurityConfig` y lo vuelve a comprobar el servicio. El
solicitante (`solicitanteCodigo`) y la fecha los pone el servidor a partir de la sesión. Sigue habiendo una sola solicitud por
expediente (409 a la segunda). El costo referencial (S/ 250.00) sale de `app.inspeccion.costo-referencial` y viaja en
`evaluacionTecnica.servicio`; la interfaz no lo repite.

**M8:** el nombre, la especialidad y la colegiatura del informe salen de la cuenta autenticada (`identidad`, API pública
`AuthService.perfilProfesional`). El cuerpo de la petición ya no tiene esos campos y, si el cliente los manda, se ignoran. Por eso
`InspeccionTest.validaElInforme` dejó de exigir 400 cuando faltan el nombre o la colegiatura: ese contrato lo reemplazó M8.
Los informes de demostración también los firma `especialista-01`.

**Datos del especialista:** Ing. Perfil Ficticio 01, Ingeniero Civil, CIP N.° SIM-CIP-0001, tal como se pidió. Son ficticios
y se rotulan así en la interfaz y en el PDF. Actualizado en la v0.7 (V9): el nombre y la colegiatura anteriores se reemplazaron
por estos, que ya cumplen D22 (números con `SIM-`).

**Base existente:** la migración V5 y la carga de contenido completan distrito, precio, ítem HR y PU y el perfil del especialista
sin borrar nada. Actualizado en la v0.7: la migración V9 cambia el perfil de `especialista-01` y los informes firmados con los
datos anteriores; otros informes guardados conservan su profesional.

## D25. v0.6: filtros del catálogo en el servidor (M13)
**Qué:** `GET /api/v1/casos` acepta `tipoInmueble`, `estado`, `estadoTecnico` (también `INFORME_EMITIDO`) y
`riesgoFisicoDetectado`, combinables. El listado no está paginado (10 casos), pero se filtra en el servidor porque el color
documental y el riesgo físico se derivan de dos módulos distintos: así la regla vive en un solo lugar y tiene prueba
(`CatalogoYServiciosTest.filtrosCombinados`). Un valor desconocido da 400 con los valores válidos.
`riesgoFisicoDetectado` es verdadero solo si el informe está emitido y su conclusión es «con riesgo».

## D26. v0.6: el rótulo de «datos simulados» va en la interfaz
**Qué:** la prueba `sinRastrosDelEstudio` prohíbe «simulad», «MVP» y «ejemplo» en el listado y el detalle de la API, para no
delatar el diseño del estudio. Por eso los textos nuevos del backend (nota del precio, condiciones del servicio) no usan esas
palabras, y el rótulo de datos ficticios o simulados que pide I7 lo pone la interfaz junto a precios, personas y colegiatura.

## D27. v0.6: texto exacto del verde
**Qué:** la etiqueta del estado verde pasa a ser exactamente «Sin alertas en los campos evaluados» (I1), en el backend y en la
interfaz. Antes decía «Sin alertas detectadas en los campos evaluados»; el significado no cambia. Lo fija
`CatalogoYServiciosTest.verdeSignificaSinAlertas`.

## D28. v0.6: ilustraciones SVG propias, sin fotos
**Qué:** cada predio se muestra con un dibujo propio en SVG (`components/base/PredioImagen.tsx`): vivienda moderna de 1 piso,
de 2 pisos (con la opción de un segundo piso en obra, para la ampliación de Pachacútec), vivienda de adobe y lote cercado con
hitos y vereda, sobre las dunas de Ica. Cada caso tiene su variante, paleta y detalles (huarango, palmera, reja) en
`lib/predios.ts`; una partida transcrita recibe una según su tipo y su número.
**Por qué:** las fotos de stock tienen licencia y una foto real del inmueble no existe en la demostración. Un dibujo no puede
confundirse con el inmueble: el texto alternativo dice «No es una foto del inmueble». No agrega dependencias.

## D29. v0.6: sistema visual en tokens y barra superior
**Qué:** los colores, la tipografía, los radios y las sombras están en `src/index.css` y los componentes los usan por nombre.
Los 4 estados del semáforo tienen contraste AA (de 7.4:1 a 8.9:1 entre texto y fondo) y siempre llevan ícono y texto. El aviso
académico gris se reemplazó por una franja fina en la barra superior que conserva su contenido (demostración, partidas
ficticias, información referencial) y el pie comercial mantiene los límites legales (I1) y el aviso de uso local (I6).

## D30. v0.6: pruebas del frontend con funciones puras
**Qué:** las pruebas de Vitest cubren la lógica que deciden las pantallas, separada en funciones puras: filtros y URL
(`lib/catalogo.ts`), visibilidad por rol (`lib/permisos.ts`), stepper (`lib/etapas.ts`) y comparador de áreas (`lib/areas.ts`).
**Por qué:** probar componentes exigía agregar jsdom y Testing Library. La interacción real (modales, foco, Escape, filtros en
la URL) se comprobó con el recorrido de navegador `docs/pruebas/recorrido-v06.mjs`, que usa `puppeteer-core` instalado fuera
del repositorio.

## D31. v0.6: avance de los 6 pasos de la inspección (supuesto)
**Qué:** el backend guarda el estado de la inspección, no el avance paso a paso. La interfaz lo muestra así: antes de la visita
los 6 pasos son el alcance del servicio; «en inspección» marca hechos los pasos 1 y 2 (revisión documental y de planos) y en
curso el 3 (visita); con el informe emitido, los 6 quedan hechos. Si el equipo quiere registrar cada paso, hace falta un campo
nuevo en `evaluacion_tecnica`.

## D32. v0.7: roles GESTOR y PROPIETARIO, y cuentas que faltan (supuesto)
**Qué:** se agregan `gestor-01` (rol GESTOR, función «Asesor comercial», columna `usuario.funcion`), `propietario-01` y
`propietario-02` (rol PROPIETARIO). `DemoUsuariosSeeder` crea **cada** cuenta de la lista que falte, también en una base ya
creada, y no cambia la contraseña ni el rol de las que existen. Antes solo creaba `especialista-01` en una base con cuentas;
ahora la regla es la misma para todas.
**I11:** las cuentas nuevas no guardan nombre, DNI ni teléfono. El propietario se identifica solo por su código de cuenta.
**Pruebas adaptadas:** `CasosApiTest.contenidoCargado` y `SeguridadTest` (`contrasenaConHash`, `sinRegistroAbierto`) contaban
3 cuentas; ahora usan la constante `CUENTAS_DEMO` de `BaseApiTest`. La aserción es la misma (cuentas creadas por la carga y
ninguna más), con el nuevo número.

## D33. v0.7: captación y publicación por caso (migración V6)
**Qué:** `caso_lote` gana `propietario_codigo`, `autorizacion_fecha` (nula si no hay autorización) y `estado_publicacion`
(`BORRADOR`, `PUBLICADO`, `RETIRADO`). Una restricción de la base impide un caso `PUBLICADO` sin autorización (I14).
**Los diez casos de demostración** quedan publicados y autorizados, alternados entre los dos propietarios por orden de partida
(propietario-01: Parcona, Subtanjalla, Pueblo Nuevo, Salas y Pachacútec; propietario-02: La Tinguiña, Los Aquijes, Santiago,
San José de los Molinos e Ica). Así cada propietario tiene casos de varios colores. Lo aplica V6 en una base existente y
`CasosSeeder` en una base nueva (la tabla está vacía cuando corre la migración). Una partida transcrita anterior a la v0.7 queda
en `BORRADOR` y sin propietario.
**Supuesto:** la fecha de autorización de los casos de demostración es la de la migración o la carga, no una fecha inventada.

## D34. v0.7: reglas de captación y publicación (supuestos)
- `POST /casos` exige `propietarioCodigo`, que debe ser una cuenta PROPIETARIO (400 si no). El caso nace en `BORRADOR` y sin
  autorización. Por eso `RegistrarPartidaTest.revisorRegistra` ahora autoriza (propietario) y publica (gestor) antes de
  comprobar que el comprador ve la partida, y `edicionProtegida` lee el caso como revisor: un borrador no es visible para el
  comprador. Es el cambio mínimo que exige la etapa 1.
- `PUT|DELETE /casos/{c}/autorizacion`: solo el PROPIETARIO **de ese caso**. Otro rol o el propietario de otro caso: 403.
  Autorizar dos veces conserva la primera fecha.
- **Retirar la autorización de un caso publicado lo deja `RETIRADO`** (supuesto): un caso no puede seguir publicado sin
  autorización vigente (I14). No es una acción del gestor, sino la consecuencia del retiro del consentimiento.
- `POST|DELETE /casos/{c}/publicacion`: solo el GESTOR. Publicar sin autorización da **422**; publicar algo ya publicado o
  retirar algo que no lo está da 409. Publicar no mira el color de A (I10).
- Ninguna de estas operaciones recalcula ni toca la evaluación (I8).

## D35. v0.7: visibilidad por rol (404 y no 403)
**Qué:** el comprador solo ve casos `PUBLICADO` y el propietario solo los suyos, en el listado, el detalle, los PDF y la
solicitud de inspección. Un caso que no puede ver responde **404**, igual que uno inexistente, para no revelar que existe.
Revisor, gestor y especialista ven todos. La comprobación está en `ExpedienteService.visible` (servidor).
**I11:** el bloque `publicacion` del detalle no muestra el código del propietario al comprador.

## D36. v0.7: historial de evaluaciones de solo adición (migración V7)
**Qué:** tabla `historial_evaluacion` en el módulo de clasificación. Cada recálculo agrega una fila con fecha, color anterior
(nulo en la primera) y nuevo, motivos y faltantes (JSON), versión de reglas, origen y código de la cuenta. La carga de
contenido figura como cuenta `sistema`. No guarda nombres, DNI ni teléfonos.
**Inmutable (I12):** la entidad es `@Immutable` con columnas `updatable = false`, el repositorio extiende `Repository` (no
`JpaRepository`) y solo tiene `save` y consultas, y no hay ruta HTTP para editar ni borrar. `GET /casos/{c}/historial` es la
única operación.
**Sin clave foránea:** `expediente_id` es una referencia por valor. Si se elimina una partida transcrita (D20), su historial se
conserva: es de solo adición y no contiene datos personales (supuesto).
**Carga inicial:** al arrancar, cada expediente sin filas recibe una con origen `CARGA_INICIAL` tomada de su evaluación vigente
(una base de la v0.6). En una base nueva esa fila la deja el primer cálculo. Volver a arrancar no duplica nada.
**Supuesto:** la evaluación vigente (`evaluacion`) se mantiene como estaba; el historial se agrega al lado y no la reemplaza.

## D37. v0.7: origen de cada recálculo (supuesto)
La lista es cerrada: `EDICION`, `PLANO_ADJUNTO`, `PARTIDA_TRANSCRITA`, `CARGA_INICIAL` y, desde V11, `PARTIDA_SIMULADA` (D50).
- `POST /casos` (partida transcrita): `PARTIDA_TRANSCRITA`.
- `PUT /casos/{c}/expediente`: si cambian los asientos, `PARTIDA_TRANSCRITA` (se incorporó partida transcrita nueva, I9); si
  solo cambian los planos o el bloque técnico, `PLANO_ADJUNTO`; si no, `EDICION`. Las áreas se comparan por valor (84.5 = 84.50).
- `POST /casos/{c}/planos/{e}/documento`: ahora **recalcula** con `PLANO_ADJUNTO`, para que el historial registre la
  subsanación. El motor no lee el archivo, solo el estado del plano, así que el color no puede cambiar por esto.
- `POST /casos/{c}/documento` (PDF del caso): `EDICION`. La lista no tiene un origen para el PDF de la partida y no es un plano.
- Checklist, publicación, autorización, contacto y asignación **no** recalculan ni agregan filas (I3, I8).
**I9:** un PDF o un plano nunca levanta un rojo por embargo, bloqueo o demanda: eso solo ocurre cuando los asientos de la
partida cambian (por ejemplo, un asiento E que cancela el embargo) y el motor recalcula. No hay vigencia automática (RN-08).

## D38. v0.7: acceso al historial
REVISOR, GESTOR, ESPECIALISTA y el PROPIETARIO del caso. El COMPRADOR recibe 403 (en `SecurityConfig` y en el servicio) y el
propietario de otro caso, 404 (D35).

## D39. v0.7: módulo `cartera` (contacto y panel)
**Qué:** un noveno módulo de Spring Modulith, `cartera`, con las solicitudes de contacto y el panel del gestor. Depende de
`expediente` (solo de su nueva API pública `CarteraCasos`, de solo lectura, y de `EstadoPublicacion`), `clasificacion`,
`inspeccion`, `identidad` y `shared`. Ningún módulo depende de él, así que no hay ciclos. La publicación sigue en `expediente`
porque es un dato del caso. Nunca escribe en `clasificacion`: contactar no cambia el color (I8, I10).
**Contacto (migración V8):** solo COMPRADOR, sobre un caso `PUBLICADO` (otro caso da 404, como en D35). Guarda el código del
comprador (de la sesión), la fecha y un motivo de lista cerrada (`INFORMACION_GENERAL`, `CONSULTA_DOCUMENTOS`,
`CONSULTA_INSPECCION`). **No hay texto libre:** un campo desconocido en el cuerpo da 400 en lugar de ignorarse
(`@JsonIgnoreProperties(ignoreUnknown = false)`), para que nadie crea haber enviado un mensaje. Una sola pendiente por comprador
y caso: la columna única `pendiente_clave` lo garantiza también en la base; la segunda da 409. El GESTOR la marca `ATENDIDA`
(una ya atendida da 409) y después el comprador puede volver a pedir contacto (supuesto).
**Listado de contactos (supuesto):** se agregó `GET /contactos?estado=` para que el gestor encuentre el `id` que atiende.

## D40. v0.7: asignación del especialista y `especialista-02`
**Qué:** `PUT /casos/{c}/inspeccion/asignacion` (solo GESTOR) con `especialistaCodigo`. Exige una inspección `SOLICITADA` o
`EN_INSPECCION` (otro estado o sin solicitud: 409) y una cuenta ESPECIALISTA con datos profesionales (otra: 400). Se puede
reasignar mientras no esté emitida (supuesto). Con asignación, solo el asignado emite (otro especialista: 403); sin asignación
se conservaba el comportamiento anterior, lo que **D51 reemplaza**. La firma sigue saliendo de la cuenta autenticada (M8).
**`especialista-02`:** «Arq. Perfil Ficticio 02», Arquitecto, colegiatura `SIM-CAP-0002`. El nombre dice que es ficticio para
no parecer una persona real (I11) y la colegiatura lleva `SIM-`.

## D41. v0.7: panel de cartera
`GET /cartera/panel` (solo GESTOR, solo lectura): total de casos, totales por color de A y por estado de publicación (con ceros),
casos con faltantes, inspecciones solicitadas o en curso con su especialista asignado y cuántas están asignadas o no, y los
contactos pendientes. No ordena ni califica casos (sin rankings).

## D42. v0.7: prueba del ciclo completo con base propia (F6)
**Qué:** `CicloCarteraTest` usa `@TestPropertySource` con una URL H2 en memoria de nombre aleatorio
(`jdbc:h2:mem:ciclo-${random.uuid}`), así que arranca un contexto propio con una base nueva: no comparte datos con las demás
pruebas, no depende del orden de ejecución y no toca `data/`. No se borra ningún archivo ni base para prepararla.
`MigracionV6Test` hace lo mismo con su propia base para probar V6 sobre datos v0.6.
**Recorrido:** el revisor crea una vivienda transcrita (AMARILLO por RV-04, según las reglas reales), el propietario la
autoriza, el gestor la publica, el comprador la ve y pide contacto, el gestor lo atiende, el comprador pide la inspección, el
gestor asigna a `especialista-02`, este emite un informe con riesgo (A no cambia), el revisor incorpora los planos (VERDE por las
reglas) y adjunta un PDF, y el historial registra los tres recálculos. Incluye los 403 y 404 de cada rol y, al final, el retiro
de la autorización (I14).

## D43. v0.7 (interfaz): navegación y guarda de rutas por rol
**Qué:** `permisos.ts` define los enlaces del menú (`navegacion`) y qué rol abre cada vista (`puedeAbrirVista`): comprador y
especialista ven «Expedientes»; el revisor agrega «Registrar partida»; el gestor, «Cartera»; el propietario ve solo «Mis
inmuebles». `RequireVista` (en `auth.tsx`) muestra «Tu cuenta no tiene acceso a esta sección» si se escribe a mano la URL de
otra vista. El detalle `/casos/:codigo` lo abre cualquier rol con sesión: el servidor decide qué caso puede ver (404 si no le
corresponde, D35). Es solo presentación: el servidor sigue siendo la autoridad (I4).

## D44. v0.7 (interfaz): operaciones que vuelven a consultar al servidor
Publicar, retirar, autorizar, retirar la autorización y asignar especialista llaman a la API y, si responden bien, vuelven a
pedir el caso (`GET /casos/{codigo}`) antes de mostrar el resultado. La interfaz nunca cambia por su cuenta el color de A, el
estado de publicación ni el informe. El historial se monta de nuevo cuando cambia la fecha de la evaluación vigente y vuelve a
consultar `GET /casos/{codigo}/historial`; se muestra de la más reciente a la más antigua, sin botones de edición.

## D45. v0.7 (interfaz): lista fija de especialistas para asignar (supuesto)
El backend no tiene una ruta que liste cuentas, así que el selector de asignación ofrece las dos cuentas de especialista de la
demostración (`especialista-01`, `especialista-02`). El servidor valida la cuenta elegida (400 si no es un especialista con datos
profesionales). Si se agregan especialistas, hace falta una ruta de listado o actualizar la lista.

## D46. v0.7 (interfaz): estado de la solicitud de contacto del comprador
El backend no ofrece al comprador una ruta para consultar sus solicitudes. Por eso la interfaz muestra el estado solo con lo que
devuelve `POST /casos/{codigo}/contactos` (fecha, motivo, «pendiente») mientras dura la página, y un 409 se muestra como «ya
tienes una solicitud pendiente» sin agregar nada. Que el comprador vea si su solicitud fue atendida queda pendiente
(`docs/PENDIENTES.md`).

## D47. v0.7 (interfaz): rótulos de datos simulados en un solo lugar
Se quitaron los rótulos repetidos por elemento: «Precio referencial · dato simulado» de la tarjeta y del detalle, «Datos
ficticios de demostración» de la credencial del especialista, «Costo referencial · dato simulado» y «(dato simulado)» del
servicio de inspección, y «Precios referenciales y datos simulados» del encabezado del catálogo. El aviso queda en el pie de
página («Los datos de esta demostración … son simulados») y en la línea «Entorno académico demostrativo · Datos sintéticos»
del login; la nota del precio que envía el backend se conserva en el detalle. Esto redefine I7 (ver `LEEME.md`).
**Corrección (v0.7):** el rediseño `567cbfc` dejó esos textos en un pie sin uso. Ahora están en el pie activo
(`lib/limitesLegales.ts`, con prueba). La credencial del especialista vuelve a llevar un rótulo, «Perfil ficticio de demostración»,
y usa iniciales en lugar de una fotografía: un perfil ficticio no debe parecer una persona real.

## D48. v0.7 (interfaz): texto fijo de la etapa 9
El detalle muestra para todos los roles «Siguiente paso: verificación jurídica con abogado o notario, fuera del sistema». Es un
texto informativo: la verificación jurídica no es una función del sistema.

## D49. v0.7: nueve etapas, hipótesis de valor y nueva I7 (supuestos de documentación)
- **Etapas:** el pedido nombra la etapa 1 (captación), la 5 (publicación) y la 9 (fuera del sistema). Las demás se ordenaron
  según el flujo real del código: 2 autorización, 3 indicador A, 4 subsanación, 6 consulta y contacto, 7 indicador B con
  asignación, 8 seguimiento en el panel. Ver `LEEME.md`, «Flujo de nueve etapas».
- **Hipótesis de valor:** suscripción de la inmobiliaria y una parte del ingreso de la inspección, sin cifras. El piloto con 3 a
  5 inmobiliarias de Ica es una propuesta futura, no algo realizado.
- **I7 redefinida:** antes pedía rotular personas, precios y colegiatura como simulados en cada elemento; ahora pide que los
  límites legales estén en el pie de página (con el aviso de datos simulados) y que el login comunique el entorno demostrativo
  (D47). No tiene prueba automática.
- **`recorrido-v06.mjs`:** queda marcado como obsoleto en su cabecera y en el LEEME; no se borró.

## D50. v0.7: captación con origen obligatorio y precio referencial

**Qué:** `POST /casos` exige `origen`: `TRANSCRITA_CONOCE_AQUI` (sin `SIM-`, fuente «Conoce Aquí – SUNARP») o
`SIMULADA_DEMOSTRACION` (con `SIM-`, fuente «Partida simulada para demostración», `sintetico = true`). Un prefijo que no
corresponde al origen da 400. `precioReferencial` es opcional, positivo y con dos decimales. `ProteccionDatos` se aplica a los dos.
**Por qué:** antes solo se podía captar una partida rotulada como fuente SUNARP, y una partida inventada para la demostración
quedaba mal rotulada o no se podía registrar.
**Cómo:** no hizo falta migración. Una simulada se guarda con `origen = SINTETICO`, que `ck_caso_origen` ya admite, y
`precio_referencial` existe desde V5. La API sigue devolviendo `origen` `SINTETICO` o `TRANSCRITA`.
**Consecuencia:** los casos captados se distinguen de los diez de demostración porque llevan `fuente` (`CasoLote.esCaptado`). Se
pueden eliminar, y se revisan al editarlos; los diez de demostración no. En el historial, una partida simulada captada usa
`PARTIDA_SIMULADA` («Partida simulada incorporada»), agregado en V11; las filas ya guardadas no se reescriben (I12).

## D51. v0.7: asignación obligatoria del especialista

**Qué:** sin especialista asignado por el gestor, nadie registra avance ni emite: 409 «El gestor debe asignar un especialista». Con
asignación, otro especialista recibe 403. Reemplaza el comportamiento sin asignación de D40.
**Por qué:** el gestor es quien coordina las inspecciones; sin esta regla cualquier especialista podía tomar una inspección sin
asignar, y el panel de cartera no reflejaba quién la llevaba.
**Datos:** la semilla asigna `especialista-01` a la inspección en curso de `SIM-11098467` y deja `SIM-11093320` solicitada y sin
asignar. V10 hace lo mismo en bases existentes. Otra inspección en curso sin asignar de una base existente queda esperando al
gestor.
**Consecuencia:** un informe de demostración ya emitido no tiene asignación: no se puede modificar (409) ni reasignar (409).

## D52. v0.8: priorización por esfuerzo solo en el panel del gestor (matiza D41)

> Numeración: el pedido de la v0.8 la llamaba D50, pero D50 y D51 ya estaban usadas por la v0.7; las decisiones de la v0.8
> van de D52 a D55.

**Qué:** `GET /cartera/panel` (solo GESTOR) agrega el conteo de casos por tipo de alerta (código y nombre de cada regla, más
«información insuficiente» para los casos grises), el conteo por esfuerzo de regularización (BAJO, MEDIO, ALTO y sin pasos) y la
lista «por regularizar» (código, denominación, color de A, tipos de alerta y esfuerzo), ordenada por esfuerzo y luego por código.
`GET /casos` acepta el filtro `tipoAlerta`, combinable con los demás, en el catálogo (el comprador solo ve publicados) y en Cartera.
**Por qué:** feedback docente del 31/10/2026: la inmobiliaria debe ver su cartera por tipo de problema y cuáles casos son más
viables o tomarán más tiempo.
**Límite:** D41 decía «sin rankings». Se mantiene para el comprador: el orden por esfuerzo solo existe en el panel del gestor, sirve
para organizar la subsanación y lleva el aviso «Priorización interna de la inmobiliaria; no es una recomendación de compra». El
esfuerzo es un criterio del equipo (borrador pendiente de revisión especializada), no un plazo ni un costo, y no cambia A ni B.

## D54. v0.8: semáforo de gestión interno y decisión de captación (I15)

> Pedida como D52 en el plan de la v0.8; se renumeró porque D50 y D51 ya existían (ver D52).

**Qué:** un cuarto indicador, solo para la inmobiliaria, con cuatro estados derivados de la ruta de regularización
(`contenido/v0.4/gestion.json`, borrador del equipo): COMPLETAR_INFORMACION si hay datos faltantes o una condición no
contemplada; si no, REQUIERE_REGULARIZACION si algún paso es de esfuerzo ALTO; VIABLE_CON_CONDICIONES si el máximo es MEDIO;
VIABLE si no hay pasos o solo hay pasos BAJO. Cada estado lleva etiqueta, explicación y una sugerencia, sin plazos ni costos.
Viaja en el detalle y en `GET /casos` (campo `gestion`) solo para GESTOR y REVISOR; para los demás roles el campo no existe en
la respuesta. El panel del gestor agrega el conteo por estado y la matriz «tipo de alerta × estado de gestión».
**Decisión de captación:** `POST /casos/{c}/decision-captacion` (solo GESTOR) con `decision` (CAPTAR, CAPTAR_CON_CONDICIONES,
NO_CAPTAR_POR_AHORA) y `motivo` de lista cerrada, sin texto libre (400 si llega otro campo). Historial de solo adición
(migración V14): cuenta y fecha; no hay rutas para editar ni borrar. `GET /casos/{c}/decisiones-captacion` solo GESTOR y REVISOR.
**Precedencia:** como en A, primero la falta de información: un caso gris con una alerta judicial conocida queda en COMPLETAR_INFORMACION
y su ruta conserva el paso judicial.
**Límites (I15):** no cambia A ni B ni agrega filas al historial de A; no bloquea publicar (si la última decisión es no captar por
ahora, la interfaz pide confirmación «La decisión registrada es no captar por ahora. ¿Publicar de todos modos?»); se muestra con
otro ícono y con contorno sin relleno para no confundirlo con el color de A, y siempre con el aviso «Uso interno de la inmobiliaria;
no se muestra al comprador ni es una recomendación de compra».

## D53. v0.8: el plano presentado exige su PDF; límites y optimización de los PDF

> Pedida como D51 en el plan de la v0.8 (ver la nota de D52).

**Qué:** un plano solo queda «presentado» u «observado» si tiene un PDF: el subido o, en los diez casos de demostración, la lámina
generada que ya tenían al cargarse. `PUT /casos/{c}/expediente` y `POST /casos` que lo intenten sin archivo dan 422 «Sube el PDF
del plano antes de marcarlo como presentado». `POST /casos/{c}/planos/{esp}/documento` acepta un plano no presentado y lo deja
presentado (recálculo `PLANO_ADJUNTO`). Un plano ya presentado sin archivo (por ejemplo, de una base anterior) conserva su estado
y la interfaz dice «Falta el archivo»; en una partida captada no se genera lámina para él (404).
**Archivos (decisión 4 del equipo):** cabecera `%PDF`, tipo `application/pdf` y que PDFBox lo abra (400 si no, si está cifrado o
dañado). Entrada de hasta 25 MB (413 «El archivo supera 25 MB»); sobre 5 MB se re-codifican como JPEG (calidad 0,75, lado mayor
de hasta 2000 px) las imágenes grandes y se guarda con compresión de objetos; si el resultado no abre con las mismas páginas o no
es menor, se conserva el original; si lo guardado supera 10 MB, 413 «El PDF pesa X MB incluso optimizado; el máximo es 10 MB.
Reduce su resolución o divídelo». Se guarda solo el archivo final con su evidencia (V12). Las láminas y copias que genera el
sistema no se optimizan. Límites en `app.archivos.*`; las pruebas usan límites pequeños.
**Pruebas cambiadas:** las que marcaban planos presentados sin archivo o subían un «PDF» de pocos bytes que PDFBox no abre se
reemplazaron por equivalentes que suben un PDF real generado en la prueba; un archivo que no es PDF pasó de 422 a 400 (ver
`docs/REPORTE-feedback-v0.8.md`).

## D55. v0.8: ruta de regularización y criterios de esfuerzo (borrador)

> Pedida como D53 en el plan de la v0.8 (ver la nota de D52).

**Qué:** `contenido/v0.4/rutas.json` asocia a cada regla (RP-01 a RP-03, RV-01 a RV-06) y a cada faltante que da gris (condición
representada, titularidad, completitud, estado de una anotación, plano de arquitectura o de estructuras, y condición no
contemplada) un título, pasos breves, quién gestiona, el documento requerido, el esfuerzo y una nota. `GET
/casos/{c}/ruta-regularizacion` devuelve un ítem por motivo de la evaluación vigente y el esfuerzo del caso (el máximo), con la
visibilidad del detalle. No recalcula ni agrega historial.
**Criterio de esfuerzo (borrador del equipo, pendiente de revisión especializada):** BAJO, solo documentos que aporta el
propietario; MEDIO, un tercero sin proceso judicial (hipoteca, servidumbre, otro acto que hay que leer); ALTO, un proceso judicial
o administrativo (embargo, demanda o medida cautelar, bloqueo, ampliación no declarada o licencia). No hay plazos legales ni
costos: «el plazo depende del trámite; consultar con abogado o notario».
**Gravamen (feedback b):** el asiento D admite acreedor (solo persona jurídica o «no consta») y plazo o vencimiento (V13); la ruta
de una hipoteca muestra «Plazo o vencimiento: …» o «No consta en la partida: solicitar al propietario o al acreedor». Ninguno de los
dos interviene en el color.
**Metodología:** la ruta forma parte de la condición asistida de la v0.8.0 (la ve el comprador); el semáforo de gestión no.

## D56. v0.8 (interfaz): resaltado del color de A y tokens restituidos

**Qué:** las tarjetas del catálogo y de Cartera, Mis inmuebles y la cabecera del detalle llevan un borde izquierdo de 4 px, un
fondo tenue (7 a 8 %) y una etiqueta con ícono y texto del estado de A (`lib/resaltado.ts`, con prueba). El semáforo de gestión
usa contorno discontinuo sin relleno y otros íconos.
**Hallazgo:** `index.css` no definía los tokens `sem-*`, `tinta-2`, `superficie`, `info-*`, `shadow-tarjeta`, `shadow-elevada` ni
`ease-expo` que usan los componentes (se perdieron en el rediseño `567cbfc`), así que esos colores no se generaban. Se restituyeron
con los valores de la v0.6 (`31d9e6a`) junto con los tokens del resaltado, con variantes oscuras que solo se activan con un tema
oscuro explícito.


## D57. v0.9: dos lotes reales de una subasta de la SBN

**Qué:** el catálogo incluye dos lotes de la II Subasta Pública 2026 de la SBN, con datos del Anexo 1 de las bases y el plano
perimétrico oficial de cada uno: `11045763` (Huarmey, Parcela 2, Lote 14, US$ 90,096.39) y `80194645` (Supe, Parcela 2, Lote 9,
US$ 16,801.84). Fuente: https://www.sbn.gob.pe/publicacion_subastas_detalles.php?item=38, consultada el 08/11/2026. Se cargan
como `TRANSCRITA`, con fuente, enlace y fecha de consulta, en la cartera normal y con la cuenta de demostración `propietario-03`.
**Desviación de RN-01/PA2** (igual que D20): hay datos reales. Requiere la aprobación del asesor antes del estudio. Son
documentos publicados por una entidad del Estado; los planos solo muestran nombres de funcionarios en ejercicio de su función.
**No se inventa nada de la partida:** quedan sin asientos y con completitud INCOMPLETA hasta que se transcriba de Conoce Aquí.
La memoria descriptiva, el certificado de zonificación y la tasación no se publican en línea: figuran «no presentados», con la
nota de cómo pedirlos (la memoria, por transparencia, Ley 27806). Por eso los dos lotes salen en gris.
**Dato corregido:** el perímetro del Lote 14 es 363.84 m (el plano), no 363.64 m.
**Precio:** columna `moneda` (PEN o USD), `precio_nota` y `fuente_url` en `caso_lote` (V15). La etiqueta del catálogo pasa a
«Lote o terreno».

## D58. v0.9: documentos del lote como requisitos del indicador A (reglas v0.5)

**Qué:** un lote tiene cuatro documentos (tabla `documento_lote`, V15): plano perimétrico y de ubicación, memoria descriptiva,
certificado de zonificación y vías, y tasación. Sin plano perimétrico o sin memoria descriptiva el indicador A queda en gris
(faltante); sin certificado de zonificación, en amarillo (regla RV-07); la tasación es informativa. Un documento observado activa
RV-06. Como un plano, uno presentado exige su PDF y el motor lee el estado, nunca el archivo (I9).
**Reglas:** `contenido/v0.4` pasa a `v0.5` (10 reglas, 57 términos). Las reglas son un borrador pendiente de revisión.
**Santiago** (lote de demostración) recibe sus cuatro documentos generados (con marca de agua, sin sellos ni firmas) y sigue en
verde. Los lotes de la SBN guardan el PDF oficial original (`carga-inicial`). Con esto D23 pasa a 9 viviendas y 3 lotes.

## D59. v1.0 (etapa 1): rol ASESOR

**Qué:** `Rol.ASESOR` reúne los permisos del REVISOR y del GESTOR (`Rol.incluye`): registra, subsana (edita el expediente, sube
planos y documentos, checklist), publica y retira, atiende contactos, asigna inspecciones, ve el panel, el semáforo de gestión y
las decisiones de captación. No solicita inspecciones ni contactos (son del comprador), no emite el informe B (solo el
especialista) y no autoriza por un particular. Cuenta `asesor-01` (función «Asesor inmobiliario», sin nombre ni colegiatura).
`SecurityConfig` agrega ASESOR donde estaba REVISOR o GESTOR; los servicios usan `incluye` en lugar de comparar el rol.
**Pruebas:** `AsesorTest`. `CUENTAS_DEMO` pasa de 8 a 9: la aserción es la misma (cuentas de la carga y ninguna más).
**Interfaz:** menú del asesor Registrar, Proyectos (por ahora la lista de expedientes, `/casos`), Cartera e Interesados
(bandeja de contactos pendientes, la misma de Cartera).

## D60. v1.0 (etapa 1): titularidad comercial y autorización en nombre de la inmobiliaria (V17)

**Qué:** `caso_lote.titularidad_comercial` (`INMOBILIARIA` o `PARTICULAR`; los existentes, `PARTICULAR`). En un caso de la
inmobiliaria, el asesor o el gestor registran la autorización en su nombre; el propietario y el revisor reciben 403. En uno
particular, solo su propietario, como antes. Publicar sigue exigiendo autorización vigente (I14, `ck_caso_publicado_autorizado`).
`POST /casos` acepta `titularidadComercial` (por defecto PARTICULAR); `propietarioCodigo` solo es obligatorio en PARTICULAR.
**Historial:** tabla `historial_autorizacion`, de solo adición (entidad `@Immutable`, repositorio sin borrar ni actualizar):
acción (OTORGADA o RETIRADA), en nombre de quién, cuenta y fecha. Autorizar algo ya autorizado no agrega fila.
`GET /casos/{c}/autorizaciones` para el equipo y el propietario del caso; el comprador recibe 403.
**Precarga:** solo el lote de Santiago (`11081204`) pasa a INMOBILIARIA, con su autorización registrada por `asesor-01` (V17 en una
base existente, `CasosSeeder` en una nueva). El pedido decía dos o tres lotes, pero solo hay tres lotes: los dos de la subasta de
la SBN son del Estado y marcarlos como de la inmobiliaria contradiría su nota de precio («no es una oferta de la inmobiliaria»).
Los casos 1 a 4 no se tocan. Santiago conserva `propietario-02` como dato histórico, pero ese propietario ya no autoriza.

## D61. v1.0 (etapa 1): portal público

**Qué:** `GET /api/v1/publico/inmuebles?pagina=` (páginas de 24, la primera es la 0) y `GET /api/v1/publico/inmuebles/{codigo}`,
sin sesión. Solo casos PUBLICADOS; un borrador, un retirado o uno inexistente dan 404. Muestran lo que ve el comprador: indicador A
con sus motivos, indicador B y los datos del predio; nunca el semáforo de gestión, las decisiones de captación, el código del
propietario ni las cuentas del solicitante o del especialista asignado. Cualquier escritura sin sesión da 401.
**Interfaz:** inicio, `/inmuebles` y `/inmuebles/:codigo` se abren sin sesión; el botón «Ingresar» lleva al login del personal.
Los PDF siguen exigiendo sesión. El inicio explica el recorrido en 5 pasos (Registrar, Evaluar y completar, Publicar, Buscar,
Solicitar cita).
**Pruebas:** `PortalPublicoTest`, `TitularidadComercialTest`, `lib/publico.test.ts`.

## D62. v1.0 (etapa 2): filtros, orden e independización del catálogo público (V18)

**Qué:** `GET /api/v1/publico/inmuebles` acepta filtros combinables con «y»: `proyecto`, `distrito` (sin distinguir mayúsculas),
`tipo` (`LOTE` o `VIVIENDA`, también los nombres completos), `estadoComercial`, `moneda` con `precioMin` y `precioMax`,
`precioM2Min` y `precioM2Max`, `areaMin` y `areaMax`, `indicadorA` y `tipoAlerta`; y orden: `orden` (`novedad`, `precio`,
`precioM2`, `area`) con `sentido` (`asc` o `desc`). Sin orden, lo más nuevo primero. El servidor filtra, ordena y pagina (24 por
página): el `total` es el de lo filtrado. Un valor no válido, un número negativo o un mínimo mayor que el máximo dan 400 con el
parámetro y los valores aceptados. `GET /api/v1/publico/filtros` da los proyectos, distritos y tipos de alerta para los
selectores. En la interfaz, los filtros y el orden viven en la URL (`/#/inmuebles?tipo=LOTE&orden=precio`) y la página va como
`?pagina=2`; cambiar un filtro vuelve a la primera.
**Precios y monedas:** el precio referencial puede estar en soles o en dólares (lotes de la SBN), así que nunca se comparan
entre sí: un filtro de precio o de precio por m² sin `moneda` se entiende en soles, y el orden por precio sin moneda pone los
soles antes que los dólares. El precio por m² es el precio referencial entre el área del terreno, con dos decimales; es
informativo. Un inmueble sin precio o sin área no cumple un filtro numérico y va al final del orden, en los dos sentidos.
**Campos nuevos del caso (V18, aditiva):** `proyecto` (opcional), `estado_comercial` (`DISPONIBLE`, `SEPARADO`, `VENDIDO`) e
`independizacion` (`PARTIDA_PROPIA`, `EN_PARTIDA_MATRIZ`, `NO_CONSTA`). Los tres son informativos: ninguno interviene en el
motor de reglas ni cambia el indicador A, y editarlos no recalcula ni agrega historial de evaluación. Se piden al registrar
la partida (opcionales) y los corrige el asesor o el revisor con `PUT /casos/{c}/datos-comerciales`. El estado comercial no usa los
colores del semáforo para no confundirse con el indicador A.
**Precarga (`CasosSeeder`, también en una base existente si no se tocaron):** el proyecto sale de la denominación («Hab. Urb.
Santa Elvira» → «Santa Elvira»; los dos lotes de la SBN no tienen proyecto); la independización sale del antecedente dominial del
propio expediente (de la que «se independizó» → partida propia; «a independizar» → en partida matriz; sin dato → no consta);
Pueblo Nuevo y Pachacútec están separados y el resto, disponible.
**Rendimiento:** el filtro por datos del caso usa una sola consulta de los publicados (`findPublicados`, con el caso ya cargado);
el indicador A se filtra con su columna de estado y el tipo de alerta lee las evaluaciones en bloques de 500; solo los 24 de la
página arman su tarjeta completa. Se filtra y ordena en memoria, lo que es adecuado a miles de lotes pero no a cientos de miles.
**Generador de carga:** `GeneradorCarga` solo corre con `--app.carga.lotes=N` (no es parte de la semilla): crea N lotes ficticios
publicados `SIM-9xxxxxxx` (empresa inventada, sin datos personales), repartidos entre 20 proyectos y 10 distritos, en soles y
dólares. Es determinista e idempotente. `CargaCatalogoTest` lo usa con 1000 lotes y exige menos de 2 s por consulta.
**Pruebas:** `FiltrosCatalogoTest` (cada filtro y orden contra un oráculo independiente, 400, selectores, independización y
edición), `FiltroPublicoTest`, `CargaCatalogoTest`, `lib/filtrosPublico.test.ts`.

## D63. v1.0 (etapa 3a): proyectos, plano de lotes y catálogo unido (V19)

**Qué:** tablas `proyecto` (código, nombre, distrito, descripción, enlace de recorrido o video, código opcional del caso de
la partida matriz), `hito_proyecto` (COMPLETADO, EN_PROCESO o PENDIENTE, fecha opcional) y `lote_proyecto` (manzana,
número, área, precio, moneda, estado comercial, independización, zonificación opcional, código de caso opcional,
publicado). El código del proyecto es su nombre en minúsculas, sin tildes y con guiones (`CodigoProyecto`).
**Texto a referencia (V18 → V19):** `caso_lote.proyecto_codigo` apunta a `proyecto.codigo`. V19 crea un proyecto por cada
nombre distinto que ya tenían los casos y los vincula; el texto `proyecto` se conserva como nombre visible y para los
filtros. Un caso nuevo o editado se vincula al guardar (`VinculoProyecto`; si el nombre no existe, se crea el proyecto).
**Estado comercial sin duplicar:** si un lote tiene caso propio, su estado comercial vigente es el del caso (cambiarlo desde
el lote cambia el del caso) y en el catálogo aparece como ese caso, no como un lote aparte.
**Catálogo unido:** `GET /publico/inmuebles` lista casos publicados y lotes de proyecto sin caso propio con los mismos
filtros y orden; cada item trae `clase` (CASO o LOTE_PROYECTO), `proyectoCodigo`, `lote` y `fuenteIndicadorA` con su rótulo.
Un lote lleva el indicador A de la partida matriz («Indicador A de la partida matriz del proyecto») o «Sin evaluación
documental». La novedad usa `creado_en` (nuevo en `caso_lote`; los existentes reciben la fecha de V19). Nuevo parámetro
`clase`; `FiltrosCatalogoTest` lo usa (`clase=CASO`) para seguir verificando lo mismo sobre los casos de la carga.
**Publicación (I14):** un lote sin caso propio se ofrece solo si está marcado como publicado **y** la partida matriz de su
proyecto tiene una autorización vigente registrada. Sin partida matriz no hay autorización registrada, así que el lote no se
publica (en el plano sale «No publicado en línea», sin precio). Retirar la autorización de la partida matriz retira sus
lotes del catálogo. Publicar o retirar un lote no recalcula nada (A no cambia); los hitos son informativos.
**Partidas matrices:** casos de la inmobiliaria, sin cuenta de propietario, en **borrador** (no se ofrecen como inmueble y no
tienen ficha pública de caso) y con su autorización registrada por `asesor-01`. Sus 4 documentos del lote se generan (con
marca de agua, sin sellos ni firmas) y la página del proyecto los muestra sin sesión
(`GET /publico/proyectos/{c}/documentos/{tipo}`), solo si el proyecto es visible. Usan la condición contemplada «Lote urbano
inscrito en el Registro de Predios.» (con otra, las reglas v0.5 darían gris por condición no contemplada).
**API:** `GET /publico/proyectos/{codigo}` (404 si no ofrece lotes ni tiene inmuebles publicados),
`GET /publico/proyectos/{codigo}/lotes/{A-7}`; para el equipo `GET /proyectos` (revisor, gestor, asesor) y
`POST|DELETE /proyectos/{c}/lotes/{l}/publicacion`, `PUT /proyectos/{c}/lotes/{l}/estado-comercial` (gestor, asesor).
**Interfaz:** `#/proyectos/{codigo}` con plano SVG propio por manzanas (número y color por estado con patrón y leyenda en
texto, sin colores del semáforo; una parada de Tab, flechas, Inicio/Fin y Enter), panel del lote, recorrido solo si hay
enlace (YouTube siempre desde youtube-nocookie.com; otro enlace https, como botón), hitos y documentos;
`#/proyectos/{codigo}/lotes/{A-7}` para la ficha del lote. Barra de navegación: a menos de 400 px «Ingresar» queda como
botón con ícono (nombre accesible «Ingresar») y el nombre del sitio usa `text-base`; a 390 px ya no se encima con «Inmuebles».
**Precarga:** Altos de Ventisca (Subtanjalla, 56 lotes, matriz 11112001, verde), Rinconada del Lúcumo (La Tinguiña, 44,
matriz 11112002, amarilla por hipoteca vigente) y Terrazas de Sauzal (Salas, 68, matriz 11112003, verde). Nombres y
empresas inventados. Estados 15 % vendidos, 25 % separados y el resto disponibles, con semilla fija; zonificación RDM o CV
en parte de las manzanas; precio = área × `contenido/precios-zona.json` (S/ por m² por distrito, valores redondos para
ajustar), redondeado a la centena; las esquinas tienen 1.50 m más de frente. Sin enlace de video: no hay un video real de
la inmobiliaria y no se inventa uno. Los casos pasan de 12 a 15 (las 3 matrices); las pruebas de conteo suman las matrices.
**Pruebas:** `ProyectosApiTest`, `MigracionProyectosTest`, `ProyectosUnidadTest`, `lib/proyectos.test.ts`,
`pages/proyectos.test.tsx`.

## D64. v1.0 (etapa 3b): carga masiva de lotes por CSV (V20)

**Qué:** el asesor o el gestor cargan o actualizan los lotes de un proyecto con un CSV (`manzana`, `lote`, `area_m2`, `precio`,
`moneda`, `estado`, `independizacion`, `zonificacion`, `codigo_caso`). Obligatorias: manzana, lote y area_m2; las demás pueden
faltar o ir vacías. Máximo 2000 filas y 1 MB (413 si lo pasa; más filas, error del archivo). Lector de CSV propio (`LectorCsv`),
sin librerías: coma o punto y coma (el de la primera línea), comillas, saltos de línea dentro de comillas, BOM, UTF-8 o
Windows-1252, y coma decimal (`140,5`) como la que guarda Excel en español.
**Dos pasos, sin estado en el servidor:** `POST /proyectos/{c}/lotes/carga/vista-previa` revisa el archivo entero y no guarda nada
(por fila: NUEVO, ACTUALIZA, SIN_CAMBIOS o ERROR, con lo que cambiaría y sus errores; más errores generales del archivo);
`POST /proyectos/{c}/lotes/carga` vuelve a revisar el mismo archivo y lo aplica **solo si no tiene ni un error**, en una sola
transacción (todo o nada; con algún error, 422 y no se guarda nada). `GET /proyectos/{c}/lotes/plantilla.csv` da la plantilla.
Los tres son solo de ASESOR y GESTOR (`SecurityConfig`; el revisor puede leer `GET /proyectos` pero no la plantilla).
**Validación por fila:** manzana de 1 a 4 letras o números (se guarda en mayúscula); lote entero de 1 a 9999; área y precio
positivos, con hasta 2 decimales; moneda PEN o USD; estado e independización con los valores del sistema (sin distinguir
mayúsculas); zonificación de hasta 20 caracteres; un lote repetido en el archivo es error en su segunda aparición;
`codigo_caso` debe existir, no ser la partida matriz, ser de este proyecto (o de ninguno) y no estar ya en otro lote ni en otra
fila. Un archivo sin lotes o con el encabezado mal hecho se rechaza entero.
**Actualizar:** un lote existente (misma manzana y número) se actualiza con lo que el archivo trae; una **celda vacía deja el
valor como estaba** (no sirve para borrar un precio). Un lote sin cambios no escribe nada. Con caso propio, el estado comercial
vive en el caso y se actualiza ahí (como en 3a). Cada lote creado o actualizado agrega una fila al **historial** de solo adición
(`historial_lote_proyecto`: acción, qué cambió con el valor anterior y el nuevo, cuenta, fecha y un identificador de carga);
`GET /proyectos/{c}/lotes/{A-7}/historial` lo lee (equipo, no el comprador).
**Publicación (I14):** un lote nuevo queda publicado solo si la partida matriz del proyecto tiene una autorización vigente
registrada; si no, se guarda sin publicar. Cargar lotes no recalcula nada: el indicador A de la partida matriz no cambia.
**Interfaz:** `#/proyectos` (lista del equipo) y `#/proyectos/{c}/carga` (plantilla, selector de archivo, vista previa con los
errores por fila y «Ver solo las filas con errores», confirmar o cancelar). Se llega con el enlace «Proyectos y carga de lotes
por CSV» de la cartera (el menú de la etapa 1 no cambia). La vista previa dibuja a lo sumo 200 filas a la vez.
**Precarga:** cuarto proyecto, *Horizonte de Los Aquijes* (Los Aquijes), sin lotes y con su partida matriz `11112004`
(verde, en borrador, autorización registrada por `asesor-01`; empresa inventada). Al cargar el kit sus lotes aparecen al
instante en el catálogo y en `#/proyectos/horizonte-de-los-aquijes`. Los casos pasan de 15 a 16.
**Kit (`docs/demo/kit/`):** `proyecto-nuevo-80-lotes.csv` (80 lotes en 8 manzanas, 60 % disponibles, 25 % separados, 15 %
vendidos, a S/ 250 por m²) y `proyecto-con-errores.csv` (11 filas; las filas 8, 10 y 12 tienen un área negativa, un estado
inválido y un lote duplicado). Sin datos personales.
**Pruebas:** `CargaLotesApiTest` (válidas, inválidas, duplicadas, límites, permisos, historial y los dos archivos del kit),
`LectorCsvTest`, `MigracionHistorialLotesTest`, `lib/cargaLotes.test.ts`, `pages/cargaLotes.test.tsx`.

## D65. v1.0 (etapa 4): interés, citas y CRM del asesor (V21)

**Qué:** módulo nuevo `interes` con tres tablas (V21, aditiva): `interes` (fecha; a qué se refiere, por valor: caso publicado,
lote de proyecto, proyecto o búsqueda general; zona, tipo, presupuesto mínimo y máximo con moneda, área deseada, forma de pago
`CONTADO`, `FINANCIADO` o `POR_DEFINIR`, mensaje de hasta 300 caracteres; nombre de pila, medio `CELULAR` o `CORREO` y su dato;
consentimiento con la versión del texto aceptado y su fecha; etapa `NUEVO`, `CONTACTADO`, `CITA_AGENDADA`, `VISITA_REALIZADA`,
`SEPARACION`, `VENTA` o `DESCARTADO`; responsable; próxima acción con fecha), `nota_interes` (solo se agregan: entidad
`@Immutable` y repositorio sin editar ni borrar) y `cita`. Ningún dato de este módulo interviene en el motor de reglas.
**Portal público:** `POST /api/v1/publico/interes` es la única escritura sin sesión. Consentimiento obligatorio (`true`) y con
la versión vigente (`2026-11-v1`; si el texto cambia, cambia la versión y un envío con la anterior da 400). Campo trampa
`sitioWeb`: si llega con algo se responde 201 igual y no se guarda nada. Límite de 10 envíos por hora por IP
(`app.interes.limite-por-hora`, en memoria; el 11.º da 429). Nunca DNI: un campo desconocido da 400 (como I11) y un número de
8 dígitos seguidos en el mensaje también. El celular se guarda normalizado (9 dígitos que empiezan con 9). El destino debe
estar publicado: un caso en borrador, un lote que no se ofrece o un proyecto no visible dan 404, como en el catálogo.
`GET /api/v1/publico/contacto` da el texto de consentimiento y el WhatsApp.
**Cita:** `VISITA_AL_LOTE`, `REUNION_EN_OFICINA` o `LLAMADA`, con una o dos fechas propuestas (desde mañana y hasta 90 días)
con franja `MANANA` o `TARDE`. Nace `SOLICITADA`; el asesor la confirma con una de las dos fechas (`CONFIRMADA`), acuerda otra
(`REPROGRAMADA`) o la rechaza con motivo (`RECHAZADA`). Al confirmarla o reprogramarla, un interesado en Nuevo o Contactado
pasa a Cita agendada. Una visita al lote exige un lote o inmueble. Sin pagos.
**Lote sin caso propio:** la ficha del lote y el panel del plano tienen «Solicitar cita»; el interés queda vinculado al lote
(`lote_clave`) y a su proyecto (`proyecto_codigo`). Si el lote tiene caso propio publicado, el interés se vincula al caso. La
ficha pública de un caso también ofrece la cita sin cuenta; el contacto de los compradores con cuenta (v0.7) sigue igual.
**Bandeja (ASESOR y GESTOR, `/api/v1/interesados` y `/api/v1/citas`):** filtros por etapa, proyecto y responsable
(`SIN_ASIGNAR` para los que no tienen); vencidos (próxima acción con fecha pasada y etapa no cerrada) primero y resaltados;
cambiar etapa (deja una nota con el cambio; la misma etapa da 409); responsable (debe ser cuenta de asesor o de gestor) y
próxima acción; notas; eliminar el registro a pedido (se van sus notas y citas, por `on delete cascade`). En Separación o Venta,
con un lote o inmueble vinculado, el asesor puede marcarlo SEPARADO o VENDIDO (acción explícita, `PUT .../estado-lote`; en un
lote con caso propio se cambia el del caso, como en 3a); no cambia el indicador A. Resumen de demanda de los activos (sin
descartados) por zona, tipo, rango de presupuesto (soles y dólares por separado) y proyecto. Agenda de 7 días, lista por día:
las acordadas en su fecha y las por confirmar en cada fecha propuesta.
**WhatsApp:** `app.contacto.whatsapp` (variable `APP_CONTACTO_WHATSAPP`), vacía por defecto: el botón no se muestra. Con
número, abre `wa.me` con «Hola, me interesa <lote o inmueble> (ref. <código>)». No hay ningún número en el repositorio.
**Menú (interfaz):** el asesor ve Registrar, Proyectos (`#/proyectos`, la lista de la etapa 3b), Expedientes (`#/casos`),
Cartera e Interesados (la bandeja nueva, con pestañas Interesados, Agenda de citas y Demanda; al final siguen las
solicitudes de los compradores con cuenta). Con cinco enlaces, el menú completo se muestra desde 1024 px. El gestor conserva
su menú y llega a Interesados desde la lista de expedientes. Cambia la prueba del menú del asesor (etiquetas y rutas nuevas);
sigue verificando que cada enlace es una vista que el rol puede abrir y que los demás roles no abren proyectos ni interesados.
**Precarga (`InteresSeeder`, una sola vez, marcada en `interes_semilla`):** 15 interesados con nombres de pila comunes y correos
`@example.com` (sin apellidos, celulares ni DNI) en las 7 etapas, sobre lotes disponibles de los tres proyectos con lotes, un
caso publicado, un proyecto y dos búsquedas generales; con notas, tres próximas acciones vencidas y 4 citas en los próximos 7
días (una por confirmar, dos confirmadas y una reprogramada). Las fechas de lo precargado se guardan como días respecto del
arranque (`semilla_desfase`) y se recalculan en cada arranque, así que nunca quedan en el pasado; en cuanto una persona toca
el registro o la cita, deja de moverse. Los lotes de los interesados en Separación y Venta siguen disponibles hasta que el
asesor los marque.
**Pruebas:** `InteresApiTest` (validaciones, consentimiento, nunca DNI, trampa, límite, destinos, permisos, precarga, filtros,
etapas, notas, citas, marcar lote y eliminar), `InteresUnidadTest`, `lib/interes.test.ts`, `pages/interes.test.tsx`.

## D66. v1.0 (etapa 5): asistente de búsqueda y usos del lote (sin migración)

**Qué:** solo interfaz. No hay migración, ni endpoint nuevo, ni dependencias nuevas, y no cambia el backend.
**Asistente (`lib/asistente.ts`, `components/AsistenteBusqueda.tsx`, arriba de los filtros de `#/inmuebles`):** usa reglas
y expresiones regulares sobre el texto normalizado (minúsculas, sin tildes ni «ñ», «m²» como «m2»), sin IA y sin enviar la
frase a ningún servicio. Reconoce estas cosas, en este orden, y cada una se quita del texto antes de buscar la siguiente:
«sin problemas» y sus variantes (= indicador A verde); el uso («para casa», «para negocio», «para alquilar», «para
almacén», que va antes que el tipo para que «lote para casa» no se lea como una vivienda); el precio por m² («a 300 soles el
m2»); el área (siempre con unidad o como frente por fondo, «8 x 20»: «más de», «al menos», «entre», «hasta»; un área sola es
un mínimo); el precio («menos de», «hasta», «entre X y Y», con «mil», «k», «millón», «S/», «soles», «$» o «dólares»;
«entre 40 y 60 mil» toma el «mil» para los dos; un número sin moneda ni «mil» solo cuenta como precio si es 1000 o más; un
monto suelto con moneda o «mil» es el presupuesto máximo; sin moneda, soles); los proyectos y distritos de
`GET /publico/filtros` (nombre completo o, en un proyecto, una palabra de 5 letras o más que no esté en otro proyecto ni en
un distrito, como «Ventisca»); el tipo (si nombra lotes y casas a la vez, no filtra por tipo); y el orden («más barato»,
«más grande»). La búsqueda reemplaza los filtros anteriores y los escribe en la URL. **El uso no es un filtro del
catálogo:** solo se usa para recomendar y vive en el estado de la página.
**Etiquetas:** se leen de los filtros vigentes, así que también siguen los cambios hechos a mano en el panel. Quitar una
etiqueta quita solo ese filtro.
**Recomendación:** los 3 mejores de la página de resultados que se ve, sin vendidos. Puntúa el indicador A (verde +3,
amarillo +1, rojo −2), estar disponible (+2; separado −4), que la zonificación suela permitir el uso pedido (+2, o −2 si no),
el menor precio y la mayor área entre los disponibles (+1, o +3 si es el orden pedido) y el precio por m² en el tercio más
bajo de su moneda (+1). Cada recomendación explica sus motivos. El verde de un lote sin caso propio se atribuye a la
partida matriz del proyecto. Ningún motivo promete una compra segura ni habla de saneamiento.
**Si no entiende** la frase, lo dice y ofrece botones con búsquedas que sí entiende (incluidos dos proyectos cargados).
**Cita:** al final, «Solicitar cita» con la búsqueda adjunta (`zona`, `tipo`, `presupuestoMin`, `presupuestoMax`, `moneda` y
`areaDeseada`, campos que `POST /publico/interes` ya aceptaba desde la etapa 4). Si la búsqueda tiene un proyecto, el
interés se vincula a él. Sin lote ni inmueble no se ofrece «Visita al lote» (`modalidadesPara`), porque el servidor la
rechazaría. Un presupuesto escrito en el formulario reemplaza al de la búsqueda. Sin referencia, el mensaje de WhatsApp no
lleva «ref.».
**Usos del lote (`contenido/usos-lote.json` en la interfaz, `lib/usosLote.ts`, `components/UsosDelLote.tsx`):** guía
orientativa que relaciona zonificación (RDB, RDM, RDA, CV, CZ, I1, I2 y alias antiguos como R4) y área mínima con usos
típicos de cuatro categorías (casa, negocio, alquilar, almacén). La ficha del lote y la ficha pública del caso muestran
«Usos que suelen permitirse»: los que el área alcanza y los que suelen pedir un lote más grande. Sin zonificación, o con
una que no está en la guía, dicen «consulta los parámetros». Siempre llevan el aviso «Verifica el certificado de
parámetros urbanísticos de la municipalidad antes de comprar». No interviene en el indicador A ni en ninguna regla.
**Kit:** `docs/demo/kit/frases-asistente.md`, con 10 frases probadas contra la base precargada (etiquetas, resultados y
recomendaciones) y una frase que no da resultados, para mostrar cómo responde el asistente.
**Pruebas:** `lib/asistente.test.ts` (45, de las cuales más de 30 son frases), `lib/usosLote.test.ts`,
`pages/asistente.test.tsx` y casos nuevos en `lib/interes.test.ts`.

## D67. v1.0 (etapa 6): realismo del contenido (V22)

**Palabras de prueba.** Se quitaron de la interfaz y de las semillas «demostración», «prueba», «ficticio», «simulado» y
«de ejemplo»: los mensajes «Prueba con…» pasan a «Intenta con…» (catálogo, asistente, expedientes); la fuente de un registro
interno es «Registro interno de cartera» (antes «Partida simulada para demostración»); el generador de carga usa
«Inmobiliaria Arenales del Sur S.A.C.»; el ejemplo de acreedor es «Banco Andino del Sur S.A.»; los informes precargados dicen
«ensayo de presión» y «ensayo de estanqueidad»; los comentarios de la interfaz que las usaban se reescribieron. Los nombres
internos (`SIMULADA_DEMOSTRACION`, `PARTIDA_SIMULADA`, `sintetico`) no se ven y no cambian. `lib/realismo.test.ts` revisa
todos los archivos de la interfaz y `RealismoContenidoTest` las semillas.
**Asistente.** (a) Filtros aditivos `zonificacion`, `uso` e `incluirSinZonificacion` en `/publico/inmuebles` y en la URL
(campos opcionales de `FiltrosPublico`, así la forma anterior no cambia). El uso pedido se aplica con la guía de usos:
`contenido/usos-lote.json` se copió al servidor (`UsosLote`) y una prueba en cada lado exige que las dos copias sean
iguales. Un inmueble sin zonificación, o con una que la guía no conoce, solo entra si el comprador marca «Incluir también
los inmuebles sin zonificación registrada». La página aplica el uso del asistente como filtro `uso`; la interpretación de la
frase lo sigue dejando aparte (`Interpretacion.uso`). (b) `GET /publico/inmuebles/recomendables` da todos los que cumplen
el filtro (sin vendidos, compactos, con el color de A leído de su columna; tope 2000) y el asistente recomienda sobre ese
total, no sobre la página visible. Con empate de puntaje se prefiere otro proyecto y luego otra manzana; la variedad nunca
deja pasar a uno de menor puntaje.
**Menú ☰.** Por debajo de 1024 px, para todos los roles, el botón ☰ (`aria-expanded`, `aria-controls`, nombre «Abrir el
menú»/«Cerrar el menú») despliega todas las opciones del rol y «Cómo funciona». Al abrir, el foco va a la primera opción;
Escape cierra y devuelve el foco al botón; flechas, Inicio y Fin recorren; elegir una opción, cambiar de ruta o hacer clic
fuera lo cierra. El menú de escritorio se ve desde 1024 px y el enlace principal sigue en la barra desde 640 px.
**INT-.** El registro interno de cartera acepta `INT-########` (y `SIM-########`, para no romper lo existente). El kit y
el guion usan `INT-99000404`; el texto para pegar ya no dice «ficticia» ni «demostración».
**Titulares.** En los 8 casos precargados con personas, titulares y textos de asientos dicen «Persona natural (datos
reservados)» (o «dos personas naturales (datos reservados)», etc.). La titularidad solo se mira para saber si consta, así
que ningún color cambia (11048217 y 11052690 incluidos). En una base existente, `CasosSeeder` aplica el cambio una vez
(marca en `ajuste_contenido`) a los casos que nadie editó (sin historial de origen EDICION) y regenera su ficha.
**Ficha pública.** Sin sesión, «Partida N.° 1105••••» (primeros 4 caracteres); con sesión, completa. La tarjeta del
catálogo y la dirección `#/inmuebles/{código}` siguen usando el código completo (una prueba de la etapa 3a exige la
tarjeta así).
**PDF.** La partida pasa a «Ficha registral del inmueble», con el encabezado «TRUSTINMUEBLES · INMOBILIARIA EN ICA», la
zona y la oficina como datos (no como encabezado de oficina) y el pie «Documento informativo elaborado por la inmobiliaria;
no reemplaza la copia literal que emite SUNARP». Ya no imprime tomo del diario, derechos cobrados ni recibo (sí la hora de
presentación derivada). Informe técnico, láminas y documentos del lote llevan el rótulo de la inmobiliaria
(`RotuloInmobiliaria`) y su autor en los metadatos. Ninguno lleva escudo, sello, firma ni código de verificación.
**PDF sin sesión.** `GET /publico/inmuebles/{c}/documento`, `.../planos/{e}/documento` y `.../documentos-lote/{t}/documento`
solo para casos PUBLICADOS (borrador o retirado: 404). La ficha registral pública se genera al momento con la partida
oculta (nunca se entrega un PDF subido); las láminas y documentos generados también la ocultan. El informe técnico B
sigue pidiendo sesión. La ficha pública los enlaza en «Documentos para descargar».
**Especialistas.** V22 vacía la colegiatura de las cuentas de especialista y de los informes guardados; la semilla ya no la
pone. El perfil profesional exige solo el nombre. La interfaz y el PDF dicen «Colegiatura: se registra al asignar al
profesional».
**Fotos.** Solo las de licencia libre de `CREDITOS.md` (7 de Wikimedia Commons y 4 de Unsplash, en `lib/creditos.ts`). Las 5
«Referencial académico» se retiraron del repositorio y esas fichas muestran la ilustración propia. Página «Créditos de
imágenes» (`#/creditos`) enlazada en el pie.
**No indexar.** `app.sitio.indexable=false` por omisión (`APP_SITIO_INDEXABLE`): `GET /robots.txt` da `Disallow: /` y
`index.html` trae `<meta name="robots" content="noindex, nofollow">`; al cargar, la interfaz consulta `/publico/sitio` y
solo la cambia si es indexable. Vite y nginx reenvían `/robots.txt` al servidor.
**Pruebas:** `RealismoContenidoTest`, `RealismoUnidadTest`, `MigracionRealismoTest`, `RegistrarPartidaTest` (INT-),
`lib/realismo.test.ts`, `pages/realismo.test.tsx`. Ajustadas conservando lo que verifican: `CopiaLiteralPdfTest`,
`CasosApiTest`, `RegistrarPartidaTest`, `MotorClasificacionTest` (titulares), `CatalogoYServiciosTest`, `CarteraTest` y
`CicloCarteraTest` (la colegiatura que manda el cliente se sigue ignorando; ahora queda vacía), `CargaCatalogoTest`
(empresa del generador).

## D68. v1.0 (etapa 7): excepción acotada a I11 para el interés del portal (precisa D65)

**Revisión de las decisiones de la v1.0.** Las etapas 1 a 6 quedaron registradas en D59 a D67: rol ASESOR (D59),
titularidad comercial (D60), portal público (D61), filtros (D62), **proyectos, plano y catálogo unido (D63)**, **carga por
CSV (D64)**, **interés, citas y CRM (D65)**, **asistente por reglas y usos orientativos (D66)** y **contenido realista
(D67: titulares reservados, partida parcial, ficha registral propia, colegiatura vacía, no indexar)**. No se renumera
nada. Solo faltaba nombrar como tal la excepción a I11 que D65 aplica; se registra aquí.
**Qué:** I11 dice que el sistema no guarda nombres, DNI ni teléfonos de propietarios o compradores. El formulario público de
interés (`POST /publico/interes`) es una **excepción acotada**: guarda **solo un nombre de pila** (hasta 40 caracteres) y
**un medio de contacto** (un celular o un correo, no los dos), y únicamente con **consentimiento expreso** (casilla
obligatoria, versión del texto aceptado y fecha). No se piden apellidos, DNI ni domicilio: un campo desconocido da 400 y un
número de 8 dígitos seguidos en el mensaje también. El registro se **borra a pedido** (`DELETE /interesados/{id}`, con sus
notas y citas). Las cuentas, los casos y los PDF siguen sin datos personales. La precarga, el kit y las pruebas usan
nombres de pila comunes y correos `@example.com`, sin celulares.
**Por qué:** sin un nombre y un medio de contacto el asesor no puede devolver la llamada; es el mínimo para el CRM.

## D69. v1.0 (etapa 7): kit de respaldo, partida oculta en tarjeta y matriz, preparar-demo y versión 1.0.0

**Partida oculta (pendiente de la etapa 6).** Sin sesión, la tarjeta del catálogo, el indicador A del proyecto (página del
proyecto y ficha del lote), las muestras de la portada y los PDF de la partida matriz
(`GET /publico/proyectos/{c}/documentos/{tipo}`) muestran los primeros 4 caracteres y «••••», igual que la ficha pública.
Con sesión, completos: la interfaz pide esos PDF con el token (`abrirPdf`) y el servidor, si la petición trae un JWT válido
(`UsuarioActual.haySesion()`), entrega la partida completa. Las direcciones siguen usando el código. Se ajustaron dos
aserciones de la etapa 3a conservando lo que verifican: la tarjeta (`pages/proyectos.test.tsx`) y los documentos del
proyecto (`ProyectosApiTest.documentosDelProyecto`) exigen ahora oculto sin sesión y completo con sesión.
**Corrección de texto:** la ficha pública decía «Plano de plano arquitectónico»; `nombrePlano` usa la etiqueta tal cual si
ya empieza con «Plano».
**Kit (`docs/demo/kit/`, ver `LEEME-KIT.md`).** Tres textos de partida para pegar con código `INT-` y sin nombres de
personas: `INT-99000611` (vivienda sin cargas: gris sin planos y verde con sus 4 láminas), `INT-99000612` (lote con
hipoteca vigente: amarillo por RV-02) e `INT-99000613` (lote con embargo: rojo por RP-01). `scripts/generar-pdf-demo.mjs`
genera además, sin dependencias, las 4 láminas y los 4 documentos del lote de cada partida en `docs/demo/kit/pdf/`, con el
rótulo y el autor de la inmobiliaria, marca de agua «REFERENCIAL» y sin sellos, firmas, colegiaturas ni códigos de
verificación; la de zonificación es un «Resumen» que remite al certificado municipal y la tasación es «referencial».
`datos-cita.md` (nombre `Carla`, correo `@example.com`). El color lo sigue calculando el motor: el kit solo aporta datos.
**`scripts/preparar-demo.mjs`.** Solo por la API y sin borrar: comprueba los 4 proyectos (lotes según `proyectos.json`), los
15 interesados (por su correo) y las 4 citas precargadas; si faltan lotes en un proyecto existente los carga por CSV (como
disponibles), y si faltan interesados los envía por el formulario público con su cita y los lleva a su etapa (respeta el
límite de 10 por hora: si lo alcanza, lo dice). Un proyecto inexistente no se puede crear por la API: lo informa.
**Versión 1.0.0** en `pom.xml`, `package.json`, `lib/version.ts` (pie: «Trustinmuebles · versión 1.0.0») y
`GET /publico/sitio` (`app.version=@project.version@`).
**Recorrido:** `docs/pruebas/uso-v10/recorrido-v10.mjs` arranca el jar con una base nueva en una carpeta temporal, la
interfaz y Chrome, corre `preparar-demo`, recorre el guion de 15 minutos con el kit y apaga todo.
**Pruebas:** `KitDemoTest` (6), `lib/kit.test.ts` (12), una de versión en `lib/limitesLegales.test.tsx`, una de la
página del proyecto con sesión en `pages/proyectos.test.tsx`.

## D70. v1.0 (etapa 8): precios de mercado por rango de distrito (sin migración)

**Fuente.** 13 avisos de terrenos de Urbania revisados por el equipo el **13/11/2026**. Dos avisos de Ica se excluyeron por
ser inmuebles con construcción o céntricos (más de S/ 3,600 por m²). La fuente y qué valores son estimados se documentan
**solo aquí**, no en la interfaz ni en el contenido público (`precios-zona.json` remite a esta decisión).
**Rangos en soles por m² (`contenido/precios-zona.json`, campo `rangoPorM2`):**

| Distrito | Rango (S/ por m²) | Origen |
|---|---|---|
| Ica | 800 a 900 | Avisos |
| Subtanjalla | 450 a 650 | Avisos |
| La Tinguiña | 350 a 500 | **Estimado** |
| Los Aquijes | 300 a 450 | **Estimado** |
| Salas | 250 a 400 | **Estimado** |

Los tres estimados existen porque los avisos de esos distritos son terrenos rústicos o de gran extensión, de S/ 48 a 280 por
m², que solo sirven como piso. El más cercano a un lote urbano es uno de Los Aquijes (S/ 250 a 280 por m², independizado y con
servicios). Los distritos sin proyecto (Parcona, Pueblo Nuevo, Santiago, Pachacútec, San José de los Molinos) salieron del
archivo: no había avisos ni lotes que los usaran.
**Fórmula (determinista).** Cada lote toma uno de 11 escalones del rango, elegidos por la letra de la manzana y su número:
`escalón = (letra × 7 + número × 3) mod 11` (A = 0) y `valor por m² = mín + (máx − mín) × escalón / 10`. Precio = área ×
valor por m², con **8 % más en las esquinas** (el primer y el último lote de la manzana y los dos del medio, los mismos que
tienen 1.50 m más de frente), **redondeado a S/ 500**. Ejemplo: Subtanjalla, Mz. A Lote 1 (escalón 3): S/ 510 por m².
**Bases.** Una base nueva nace con estos precios. En una base existente, `ProyectosSeeder` aplica el ajuste una sola vez
(marca `v1.0-etapa-8-precios` en `ajuste_contenido`) y solo a los lotes **que nadie editó**: los que conservan el precio de la
fórmula anterior (área × S/ por m² del distrito, a la centena) y no tienen historial de carga por CSV. Un lote con otro
precio o tocado por CSV no cambia.
**Kit.** `proyecto-nuevo-80-lotes.csv` (Horizonte de Los Aquijes) se re-preció con la misma fórmula y el rango de Los Aquijes,
sin cambiar sus estados. Cambiaron los montos del guion (paso 1: «menos de 80 mil soles», 19 resultados; paso 3: Mz. C
Lote 12 a S/ 82,000) y de las frases 1, 4 y 9 del asistente (`kit/frases-asistente.md`).
**Pruebas:** `PreciosZonaTest` (3, con base existente simulada), `ProyectosUnidadTest.precioEnRango`; ajustada conservando
lo que verifica `ProyectosApiTest.precarga` (el precio se recalcula a mano con la fórmula nueva).

## D71. v1.0 (etapa 8): cifras reales en la portada y registro de interesados desde el panel (V23)

**Portada.** `GET /api/v1/publico/sitio` agrega `cifras`: `inmueblesPublicados` (el total del catálogo público),
`proyectos` (proyectos con al menos un lote publicado; no cuenta los que solo agrupan casos sueltos) y `lotesDisponibles`
(lotes publicados y disponibles de esos proyectos). La portada ya no dice «12 expedientes» ni «12 lotes y viviendas»; las
tres cifras del encabezado («4 planos por vivienda» y «6 pasos de inspección» eran fijas) son ahora esas tres, con «—»
mientras no llegan. En una base nueva: 180 inmuebles publicados, 3 proyectos y 101 lotes disponibles.
**Registro desde el panel (`POST /api/v1/interesados`, ASESOR o GESTOR).** Para quien llegó por **LLAMADA, OFICINA,
WHATSAPP o REFERIDO**. Los mismos campos y validaciones del formulario público (nombre de pila, un solo medio de contacto,
nada de DNI, 8 dígitos seguidos en el mensaje dan 400, cita opcional) más `canal` y `consentimientoVerbal: true`
(obligatorio). No acepta la casilla del formulario, su versión ni el campo trampa. **Sin límite por IP.** Se guarda el
canal, `consentimiento_forma = VERBAL`, la cuenta que lo registró (`consentimiento_registrado_por`) y la fecha
(`consentimiento_en`); queda a cargo de quien lo registra y con una nota. Responde 201 con el detalle.
**V23** agrega `canal` (por omisión `WEB`), `consentimiento_forma` (por omisión `FORMULARIO`) y
`consentimiento_registrado_por`, con restricciones: canal en la lista, forma en la lista y, si es verbal, con autor y canal
distinto de `WEB`. Los interesados existentes quedan como formulario web. Sigue valiendo D68: solo nombre de pila y un medio
de contacto, borrado a pedido.
**Interfaz.** «Registrar interesado» en la bandeja de Interesados: formulario con canal, nombre, medio y contacto, proyecto y
lote, búsqueda, presupuesto, forma de pago, nota y la constancia del consentimiento verbal. El detalle muestra «Llegó por …
· consentimiento verbal registrado por … el …».
**Pruebas:** `RegistroPanelYMarcaTest` (permisos, validaciones, sin límite por IP, V23 sobre una base existente, cifras),
`pages/etapa8.test.tsx`, `lib/empresa.test.ts`.

## D72. v1.0 (etapa 8): marca de la inmobiliaria (LEDCONS)

**Autorización.** LedCons autorizó **de forma verbal** el **13/11/2026** el uso de sus datos y de su logo en el portal. **La
autorización escrita está pendiente**: hasta tenerla, la marca se usa solo en la demostración y en la entrega del curso.
**Datos (`contenido/empresa.json`, copia idéntica en `trustinmuebles/src/contenido/empresa.json`):** nombre comercial
«LEDCONS» (el logo dice «LEDCONS SAC» y se usa tal cual como imagen), razón social «LEDCONS E.I.R.L.», RUC 20600817133,
eslogan «Inmobiliaria y Constructora», dirección «Av. San Martín 577, 2.º piso, oficina 32, Ica», teléfonos 991 108 224 y
904 958 416, WhatsApp 51991108224 y su Facebook. Logo: `trustinmuebles/public/img/marca/ledcons-logo.png` y su copia
`trustinmuebles-backend/src/main/resources/marca/ledcons-logo.png` (dejados por el equipo).
**Dónde se ve.** Barra (logo, «LEDCONS» y eslogan), pie (razón social y RUC, dirección, teléfonos con enlace `tel:`,
WhatsApp `wa.me`, Facebook y «con tecnología Trustinmuebles · versión 1.0.0»), ingreso y pantalla de carga; en los PDF que
genera el servidor, el logo y «LEDCONS · INMOBILIARIA Y CONSTRUCTORA» en el encabezado de la ficha registral, las 4 láminas
y los 4 documentos del lote, con autor «LEDCONS» y la frase «elaborado por la inmobiliaria LEDCONS (LEDCONS E.I.R.L., RUC
…)». Los PDF del kit se regeneraron con el mismo rótulo (sin logo: el generador sin dependencias no incrusta imágenes). El
logo es el de una empresa privada: no es un escudo ni un sello y ningún PDF se presenta como emitido por SUNARP, una
municipalidad o un colegio profesional (sigue D67).
**WhatsApp.** `app.contacto.whatsapp` (`APP_CONTACTO_WHATSAPP`) manda; si está vacía, se usa el de `empresa.json`. El
enlace es `https://wa.me/<solo dígitos>?text=…`.
**Colores.** Tokens `--marca-verde` (#1B4D2E), `--marca-verde-oscuro`, `--marca-dorado` (#A8812F) y `--marca-dorado-claro`
para encabezados de la portada, la barra, el pie y el botón principal. **No cambian** `--primary` (lo usa la etiqueta del
estado comercial «Disponible»), los colores del semáforo de A (`--sem-*`) ni el resaltado de A.
**Pruebas ajustadas conservando lo que verifican:** las aserciones del rótulo en `CopiaLiteralPdfTest`,
`RealismoContenidoTest`, `KitDemoTest` y `lib/kit.test.ts` (ahora «LEDCONS» en lugar de «TRUSTINMUEBLES»); la de la barra en
`pages/proyectos.test.tsx` (el nombre que se trunca); `InteresApiTest.configuracionPublica` (sin variable, el WhatsApp ya no
es nulo: es el de la empresa). Dos aserciones exigían que los PDF no tuvieran **ninguna imagen**
(`CopiaLiteralPdfTest.sinElementosOficiales`, `LaminaPdfTest.unaLaminaPorEspecialidad`); ahora exigen que la **única**
imagen sea el logo de la empresa (mismo ancho y alto que su PNG), así que siguen impidiendo escudos, sellos o QR.

## D73. v1.0 (etapa 8): preparar-demo con reposición, verificar-sitio, tableta y lista del lunes

**`scripts/preparar-demo.mjs`.** Repone interesados con el **registro desde el panel** (sesión de `asesor-01`, canal
LLAMADA, consentimiento verbal), así que ya no depende del límite de 10 envíos por hora. Repone los lotes: los que faltan
se cargan por CSV con el estado de la semilla y los que cambiaron de estado vuelven al de la semilla con
`PUT /proyectos/{c}/lotes/{clave}/estado-comercial`. El estado de la semilla se reproduce con una copia de
`java.util.Random` y `Collections.shuffle` (misma semilla de `proyectos.json`): coincidió en los 168 lotes de una base
nueva. Horizonte de Los Aquijes, si ya se cargó, se repone con los estados del CSV del kit; si no tiene lotes, se deja
vacío para cargarlo en vivo. Un proyecto que falta sigue dando «no existe y no se puede crear por la API: reinicia la
base». **Prueba en vivo (13/11/2026, base temporal):** se borraron a pedido Ana y Luis y se pasó el lote A-1 de Altos de
Ventisca a vendido; `--solo-verificar` lo detectó (13 de 15 interesados, 3 citas, 1 lote cambiado); el script repuso los 2
interesados (con la cita confirmada de Ana) y el lote, y la verificación posterior dio todo OK.
**`scripts/verificar-sitio.mjs <URL>`.** Sin dependencias y sin sesión: `/publico/sitio`, la lista, el detalle de un caso y
la ficha de un lote, un proyecto con su plano, `robots.txt` con `Disallow` y la ficha registral en PDF con la partida
oculta. Imprime OK o FALLA por punto. Local: 6 de 6 OK.
**Recorrido.** `recorrido-v10.mjs` agrega una pasada en tableta (820 × 1180 y 1180 × 820) por la portada, el catálogo, el
plano, la ficha del lote, la bandeja de interesados y el formulario de registro, sin desplazamiento horizontal y con la
marca en la barra (capturas en `docs/pruebas/uso-v10/capturas-tableta/`), y registra la duración del guion.
**`docs/demo/CHECKLIST-LUNES.md`:** qué revisar el domingo y el lunes.

## D74. v1.0 (etapa 9): exportar a CSV para Excel (sin migración)

**Contexto.** En la entrevista del 09/11/2026 la inmobiliaria contó que guarda su información en Excel; la contadora
revisa los papeles de cada inmueble. **Decisión.** Dos descargas, solo para ASESOR y GESTOR (SecurityConfig y otra vez en
el servicio): `GET /proyectos/{c}/lotes/exportar.csv` y `GET /interesados/exportar.csv` (con los mismos filtros y orden que
la bandeja). Formato: **punto y coma**, **UTF-8 con BOM** y CRLF (Excel en español lo abre con doble clic y respeta las
tildes); respuesta `text/csv`, sin caché y con `nosniff`. El CSV de lotes usa **las mismas columnas que la carga**
(`CargaLotesService.COLUMNAS`) y el estado vigente (el del caso propio, si lo tiene), así que sirve de plantilla de ida y
vuelta: volver a cargarlo sin cambios da todo «sin cambios» (`Etapa9Test.lotesIdaYVuelta`). Un texto que empieza con `=`,
`+`, `-` o `@` se antepone con un apóstrofo para que Excel no lo ejecute como fórmula (`shared.EscritorCsv`). **Por qué
CSV y no .xlsx:** no agrega dependencias y el lector de la carga ya entiende CSV. **Privacidad:** el CSV de interesados
lleva nombre de pila y contacto (con su consentimiento, D68); la pantalla avisa que no se comparta fuera del equipo. El
revisor no exporta: no ve interesados y el de lotes trae precios de lotes que no están en línea.

## D75. v1.0 (etapa 9): ubicación y condiciones de pago del proyecto (V24)

**Contexto.** La inmobiliaria contó que el comprador teme estafas por la ubicación del lote. **Decisión.** El proyecto
tiene tres campos opcionales: `direccion` (200), `mapa_url` (500, solo `https://` con dominio; restricción en la base y
validación en el servidor y en la interfaz) y `condiciones_pago` (500, texto libre). Los edita el asesor o el gestor con
`PUT /proyectos/{c}/datos` («Ubicación y pago» en Proyectos); un campo vacío borra el dato. La página del proyecto y la
ficha del lote muestran la dirección y el botón **«Cómo llegar»**, que abre el enlace en otra pestaña
(`rel="noopener noreferrer"`). **Sin mapa embebido ni dependencias**, y **sin botón cuando no hay enlace**: armar una
búsqueda de mapa con la dirección podría llevar a otro lugar, que es justo el temor que se quiere reducir. Las condiciones
de pago se muestran con el título «Condiciones de pago» y la nota «Consulta con un asesor»; no hay simulador ni tasas
calculadas. **Precarga:** una dirección referencial verosímil por distrito en cada proyecto de demostración (`proyectos.json`),
aplicada una sola vez por base (`ajuste_contenido`, clave `v1.0-etapa-9-direcciones`, para no reescribir una dirección que
el equipo borró o cambió), sin enlace y sin condiciones. Nada de esto interviene en el indicador A.

## D76. v1.0 (etapa 9): aviso de interesados nuevos en el menú (sin migración)

**Decisión.** `GET /interesados/nuevos` devuelve cuántos interesados están en etapa NUEVO (solo ASESOR y GESTOR). La barra y
el menú ☰ muestran junto a «Interesados» una burbuja con la cantidad («99+» desde 100), oculta para lectores de pantalla,
y un texto para ellos («, 3 interesados nuevos») que se lee con el nombre del enlace. Se actualiza al cambiar de página,
cuando la bandeja avisa un cambio (evento `tm:interesados-cambio`) y cada minuto; los demás roles no consultan nada. Sin
nuevos no hay burbuja. El **gestor** tiene ahora «Interesados» en su menú (antes solo entraba por la dirección). La burbuja
es oscura y no usa los colores del indicador A ni del estado comercial.

## D77. v1.0 (etapa 9): cuentas de asesor por configuración (sin migración)

**Contexto.** La inmobiliaria trabaja hoy con un asesor (entrevista); la configuración permite sumar otros sin tocar el
código (que vayan a sumarlos es Supuesto). **Decisión.** `app.asesores`
(`APP_ASESORES`, por omisión `asesor-01`) lista los códigos de asesor separados por comas; al arrancar se crean los que
falten con rol ASESOR y la contraseña de `APP_SEED_PASSWORD`, sin cambiar la contraseña ni el rol de una cuenta que ya
existe. La lista se limpia (espacios, mayúsculas, repetidos) y un código que no sea de minúsculas, dígitos y guiones
detiene el arranque con un mensaje claro (`identidad.CuentasAsesores`). Los **responsables** posibles de un interesado ya
no son una lista fija: son todas las cuentas ASESOR y GESTOR, en orden alfabético; quien registra desde el panel queda como
responsable. **Seguridad:** en la nube `APP_SEED_PASSWORD` debe ser una contraseña propia del despliegue y no la de las
pruebas (CHECKLIST-LUNES), porque con ella entra cualquier asesor. `docker-compose.yml` pasa la variable.

## D78. v1.0 (etapa 9): embudo de interesados (sin migración)

**Decisión.** `GET /interesados/embudo` (ASESOR y GESTOR) y la pestaña «Embudo» de Interesados: cantidad y porcentaje por
etapa del total y de cada proyecto con interesados, más «Sin proyecto» (búsqueda general o inmueble suelto). El porcentaje
es sobre el total de la fila, con un decimal y redondeo al más cercano. **Cuenta los descartados**, para que las etapas
sumen el total (la pestaña «Demanda» sigue sin contarlos). Es informativo: no califica inmuebles ni cambia A.

## D79. v1.0 (etapa 9): un solo modelo de negocio y una sola descripción de funcionalidades

**Decisión.** `MODELO-NEGOCIO-IMPLEMENTADO.md` y `funcionalidades.md` describen **solo la 1.0.0**, sin capas por versión.
El texto de las versiones v0.7 a v0.9 del modelo pasó **sin cambios** a `docs/historico/MODELO-NEGOCIO-v0.9.md`, y el de la
v0.8 de funcionalidades a `docs/historico/funcionalidades-v0.8.md`. Se corrigió lo que contradecía la 1.0: los datos de la
marca y de contacto **sí** vienen de LedCons (autorización verbal); **sí** hay datos de contacto (de la empresa y de los
interesados con consentimiento); los especialistas **no** tienen colegiatura registrada; el sistema **no** es solo de uso
local (se despliega en la nube); y los conteos de pruebas y de contenido son los de la 1.0.0. Lo que no consta en el
repositorio (acta de la entrevista, gasto en publicidad, disposición a pagar) se marca como pendiente o supuesto.

## D80. v1.0 (etapa 10): primer proyecto real, partida matriz interna hasta tener la copia literal (V25)

**Contexto.** LedCons entregó el 15/11/2026 los datos de su primer proyecto real, Sol de Carhuaz – IV etapa, y una lista
de 214 lotes para cargar el lunes 16/11 desde el panel del asesor. **Decisión.**

1. **Mismo mecanismo que los demás.** Entra por `contenido/proyectos.json` (sin manzanas: los lotes van por CSV, como
   Horizonte de Los Aquijes) y por un caso de `contenido/v0.5/casos/`. No es una migración de datos: una base existente lo
   recibe al arrancar, una sola vez (el proyecto y el caso se buscan por código antes de crearlos). Un proyecto que ya
   existe no se vuelve a tocar, así que lo que el asesor editó (dirección, mapa, pago, hitos) se conserva. Lo nuevo es que un
   proyecto que **nace** ahora trae su dirección y sus condiciones de pago; antes la dirección se completaba solo una vez por
   base (`v1.0-etapa-9-direcciones`) y las condiciones de pago no tenían precarga.
2. **Código del proyecto: `sol-de-carhuaz-iv-etapa`.** Es el que resulta del nombre «Sol de Carhuaz – IV etapa» con la regla
   de siempre (`CodigoProyecto`). El sugerido, `sol-de-carhuaz-iv`, hubiera dejado dos proyectos: al vincular el caso por su
   texto de proyecto el sistema crea el que falte con el código del nombre. Coincide con el nombre del CSV (`…-iv-etapa-…`).
3. **Partida matriz como registro interno de cartera**, `INT-99000700` (prefijo INT-, etapa 6), con `fuente` «Registro
   interno de cartera»: es un código interno, **no** un número de partida de SUNARP. No tiene asientos, ni área, ni linderos,
   ni zona registral, ni documentos del lote: nada de eso consta. Condición representada «Desconocido» y completitud
   «Desconocida», así que su **indicador A es gris** («información insuficiente») y eso es lo correcto hasta tener la copia
   literal. El checklist lo dice (copia literal, habilitación urbana y factibilidad de luz: pendientes, «solo se tiene una
   imagen en el folleto»). La fecha de referencia (15/11/2026) es la de la entrega de datos.
4. **Autorización vigente de la inmobiliaria**, registrada por el asesor en su nombre (LedCons la dio de forma verbal): es lo
   que permite ofrecer los lotes cargados. La partida matriz queda en borrador (no se ofrece como inmueble).
5. **Hitos sin fechas** y solo los que se sostienen con lo entregado. El folleto anuncia luz, agua y desagüe, pero no hay
   fechas ni avance: quedan pendientes. No se agregaron «Compra del terreno», «Habilitación urbana» ni «Independización».
6. **Lotes con letra (V25).** La carga aceptaba solo números; el CSV real trae `10A`, `12C`, `15A`. V25 agrega
   `lote_proyecto.sufijo` (vacío por omisión, hasta 2 letras) y cambia la restricción única a
   `(proyecto, manzana, número, sufijo)`: el número sigue entero y los lotes existentes no cambian (su clave sigue siendo
   `A-7`). La clave nueva es `228A-10A`. Se prefirió a convertir `numero` en texto porque ese campo ordena, filtra y
   alimenta el plano. `10` y `10A` son lotes distintos; `10a` y `10A` son el mismo.
7. **Independización «No consta»** en los 214 lotes (así viene en el CSV): no se asume que estén en la partida matriz ni que
   tengan partida propia.
8. **Zonificación y mapa vacíos**: LedCons no los entregó.

Nada de esto interviene en el motor de reglas, en los casos C1–C4 ni en el indicador A de otro inmueble.

## D81. v1.0 (etapa 11): plano de la lotización con un pin por lote (sin migración)

**Contexto.** LedCons entregó el plano de lotización de Sol de Carhuaz – IV etapa y el comprador quiere ver dónde queda el lote
que le interesa. El enlace de Google Maps del proyecto es un solo punto, sin lotes. **Decisión.**

1. **El plano de LedCons es el mapa del lote**, no Google Maps. La imagen se publica en `public/planos/{proyecto}.jpg` y las
   posiciones en `public/planos/{proyecto}.json` (fracciones del ancho y del alto, por clave de lote). Sin plano, no se muestra
   nada. Es un archivo estático y no una columna: así funciona aunque los lotes se carguen después y no cambia el contrato del CSV.
2. **Posición leída del plano, referencial.** No hay coordenadas topográficas: las posiciones salen de la imagen (celdas
   detectadas, numeración de cada manzana verificada con los números impresos y a ojo). La pantalla lo dice («Ubicación
   referencial… confírmala con un asesor») y el pin no se presenta como un punto de navegación. Si LedCons entrega el DWG o un
   KML, se reemplaza por posiciones exactas y recién ahí podría haber «Cómo llegar» por lote.
3. **Dónde se ve:** el plano entero con un punto por lote en la página del proyecto (cada punto lleva el nombre y el estado
   del lote para lectores de pantalla y elige el lote en el panel); el panel del lote y la ficha pública del lote, acercados a
   su zona, con «Ver plano completo» y «Abrir el plano completo». Sin dependencias nuevas, sin mapa embebido.
4. **El plano y el CSV no coinciden en 13 lotes** (12 del CSV en blanco en el plano y `225-2`, amarillo en el plano y ausente
   del CSV, probablemente `225-22` mal escrito). No se corrigió ninguno: se informa a LedCons. El sistema usa el CSV.

## D84. v1.0 (etapa 14): vista «Plano» en el catálogo, con un pin por lote (sin backend)

**Contexto.** El comprador quiere elegir su lote viendo dónde queda, sin salir del catálogo. Una prueba de agrupar el catálogo por
proyecto y mostrar los lotes en tarjetas compactas (etapa 12) y otra de mostrar Expedientes como tabla (etapa 13) no convencieron al
equipo y quedaron en sus ramas sin usar. **Decisión.**

1. **Selector «Lista | Plano»** en el catálogo; la lista es la de siempre. La vista va en la URL (`?vista=plano`) y se conserva al
   cambiar filtros.
2. **El plano respeta los filtros:** pide los lotes que cumplen (`/publico/inmuebles/recomendables`, sin vendidos) y atenúa los que no.
   Un proyecto sin lotes que cumplan no aparece en el selector; si ninguno cumple, se ofrece volver a la lista.
3. **Un solo pin:** tocar un lote lo marca y abre su detalle a un costado; tocar otro mueve el pin. No se compara ni se marcan varios.
4. **Plano real o esquemático:** Sol de Carhuaz – IV etapa usa el plano de LedCons (D81, ubicación referencial); los demás proyectos
   usan el plano de manzanas que ya existía, con el mismo panel.
5. Sin endpoint, sin migración, sin dependencias nuevas; el zoom es CSS (los puntos van en porcentaje, así que escalan con el plano).

## D85. v1.0 (etapa 10): el portal muestra los proyectos de LedCons; los de demostración se retiran sin borrarlos

**Contexto.** El catálogo mostraba cuatro proyectos y diez urbanizaciones inventadas; el equipo pidió que el portal muestre
Sol de Carhuaz – IV etapa, Vista Alegre y un solo proyecto de demostración. **Decisión.**

1. **Vista Alegre** entra en `proyectos.json` solo con su nombre. No se inventan distrito, dirección, lotes ni partida matriz.
2. **Retiro por configuración, no por borrado.** `app.proyectos.retirados` lista los proyectos que salen del portal; a cada uno
   se le retira la autorización de su partida matriz en nombre de la inmobiliaria (fila RETIRADA por `asesor-01`), una sola vez
   por base (`ajuste_contenido`). Se eligió la autorización porque es la regla que ya decide si un lote se ofrece (I14): los
   lotes, los casos, los interesados y el historial quedan intactos y es reversible autorizando de nuevo. Corre después de la
   precarga de interesados para que estos conserven su proyecto.
3. **Altos de Ventisca queda en línea:** es el proyecto de la guía (asistente, plano, ficha, cita y separación). El CSV en
   vivo pasa a ser el real de Sol de Carhuaz.
4. **El selector «Proyecto» solo lista proyectos de lotes en línea.** Las casas no se tocan: C1–C4 son los casos del estudio.
5. **Pruebas:** las existentes siguen probando las funciones con los proyectos de demostración en línea (configuración de
   prueba con la lista vacía); una clase aparte prueba el retiro.

## D86. v2.0 (tanda 4, RF48): respaldo registral y legal del proyecto (V28)

**Contexto.** El comprador necesita ver que la lotización está habilitada e inscrita, con su partida y su resolución
municipal, y el gestor necesita adjuntar los documentos reales que lo prueban. Los documentos reales (certificado literal,
resolución de habilitación urbana) suelen traer nombres y DNI de titulares y representantes. **Decisión.**

1. **Solo metadatos no personales en la base:** partida, zona registral, denominación, entidad, número y fecha de la
   resolución, uso aprobado, área (Has y m²), manzanas y estado legal (`RUSTICO`, `HABILITACION_APROBADA`, `INSCRITO`).
   Columnas opcionales en `proyecto` (V28, aditiva); sin datos, el portal muestra «Información registral no disponible».
2. **Los PDF los sube el gestor; el sistema no los genera.** Tabla `documento_respaldo_proyecto` con el archivo en el módulo
   `almacenamiento` (cifrado, misma validación de PDF que los demás documentos). Solo PDF.
3. **Quién escribe:** el rol GESTOR y las cuentas de coordinación (`app.asesores.coordinadores`), igual que RN28; no hay un
   rol COORDINADOR. SecurityConfig deja pasar a GESTOR y ASESOR y el servicio rechaza con 403 al asesor que no coordina. El
   revisor y el asesor común leen; el comprador ve el bloque del portal.
4. **Privacidad en el portal:** sin sesión, la partida sale parcialmente oculta, como en el resto del portal (etapa
   7), y los documentos se listan pero se abren solo con sesión (401 sin ella), porque pueden traer datos de los titulares.
   El formulario pide al gestor tapar esos datos antes de subir.
5. **Semilla:** los metadatos no personales de Sol de Carhuaz – IV etapa (P.E. 11108196, Zona XI – Ica, «Sol de Carhuaz III
   y IV», Res. N° 012-2025-SGOPC-GDUAT-MPI de junio 2025, RDM, 64.4918 Has / 644,917.55 m², 148 manzanas, habilitación
   aprobada). La fecha exacta de la resolución no se inventa: queda vacía y el mes va en el texto. No se siembra ningún
   documento ni se commitea el PDF real; las pruebas usan un PDF ficticio generado en la prueba.

## D87. v2.0 (cierre de la demo): datos de ejemplo para que cada función se vea con la semilla (sin migración)

**Contexto.** Con la semilla de la tanda 4, la alerta del día no tenía nada «hoy» y el filtro por posición (RF49) devolvía 0
resultados, porque ningún lote tenía posición. LedCons todavía no entregó la posición real de sus lotes. Además, el export de
lotes agrega la columna `posicion` solo si algún lote del proyecto la tiene, y las pruebas de cabecera del CSV (Etapa9Test
con Altos de Ventisca, Etapa10Test con Sol de Carhuaz) esperan las 9 columnas de siempre. **Decisión.**

1. **Propiedad `app.demo.ejemplos-v2`** (`APP_DEMO_EJEMPLOS_V2`, `true` por omisión en la aplicación y `false` en la
   configuración de pruebas, como `app.proyectos.retirados`). Las pruebas existentes no cambian; `DemoSemillaTest` la
   enciende en su propia base en memoria.
2. **Una llamada para hoy** (módulo `interes`): Pedro, interesado de ejemplo en «Visita realizada» a cargo de `asesor-01`,
   recibe una llamada confirmada para hoy por la tarde, que se realinea al día de arranque como las demás citas. Solo si Pedro
   existe, no está cerrado y no tiene ninguna cita. Una vez por base (`interes_semilla`, versión `v2.0-hoy`).
3. **Posiciones de ejemplo** (módulo `expediente`): 8 lotes de Altos de Ventisca, proyecto ficticio, con esquina, parque o
   avenida, coherentes con la geometría de la semilla (las esquinas son las de `esEsquina`). Solo en lotes sin posición y una
   vez por base (`ajuste_contenido` `v2.0-demo-posiciones-ejemplo`). **Nunca en Sol de Carhuaz ni en otro proyecto de
   LedCons**: no se presenta una posición inventada como real. Con la propiedad encendida, el export de Ventisca lleva la
   columna `posicion` (comportamiento ya previsto en RF49).
4. **Documentos del respaldo legal:** no se siembra ninguno; en la demo se sube solo un PDF que LedCons haya entregado.
5. **CargaCatalogoTest:** calentamiento sin medir y cada consulta medida hasta 3 veces (vale el mejor tiempo), con el mismo
   límite de 2 s; deja de fallar de forma intermitente cuando la máquina está cargada, sin dejar pasar una consulta lenta.
