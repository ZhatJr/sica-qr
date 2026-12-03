/* ===========================================================
   V07 · Justificaciones (RF-05, RF-06)
   CU-05: el auxiliar (o el administrador) registra la justificación con su
          documento de sustento; queda PENDIENTE.
   CU-06: la dirección o el tutor de la sección la aprueban o rechazan.
   API: GET /api/justificaciones · POST /api/justificaciones (multipart)
        PUT /api/justificaciones/{id}/revision · GET /api/justificaciones/{id}/documento
   =========================================================== */

let justificaciones = [];
let seleccionada = null;
let rol = null;

async function iniciar() {
  const usuario = await iniciarPagina('justificaciones');
  rol = usuario.rol;
  // Quien registra ve primero todas las del mes; quien revisa, las pendientes
  const registra = ['ADMINISTRADOR', 'AUXILIAR'].includes(rol);
  document.getElementById('estado').value = registra ? '' : 'PENDIENTE';
  document.getElementById('mes').value = registra ? hoyIso().substring(0, 7) : '';
  ['estado', 'mes'].forEach(id => document.getElementById(id).addEventListener('change', mostrarLista));
  document.getElementById('buscar').addEventListener('input', mostrarLista);
  document.getElementById('lista').addEventListener('click', elegir);
  document.getElementById('detalle').addEventListener('click', accionDetalle);
  document.getElementById('form-rechazo').addEventListener('submit', rechazar);

  if (registra) {
    const boton = document.getElementById('boton-registrar');
    boton.hidden = false;
    boton.addEventListener('click', () => {
      const form = document.getElementById('form-justificar');
      form.reset();
      form.fecha.value = hoyIso();
      form.fecha.max = hoyIso();
      form.querySelector('.mensaje-error').textContent = '';
      abrirModal('modal-justificar');
    });
    document.getElementById('form-justificar').addEventListener('submit', registrar);
  }
  await cargar();
}

async function cargar() {
  try {
    justificaciones = await api('/justificaciones');
    mostrarLista();
    if (seleccionada) mostrarDetalle();
  } catch (error) {
    avisar(error.message, 'error');
  }
}

function mostrarLista() {
  const estado = document.getElementById('estado').value;
  const mes = document.getElementById('mes').value;
  const texto = document.getElementById('buscar').value.trim().toLowerCase();
  const lista = justificaciones.filter(j => (!estado || j.estado === estado) &&
    (!mes || j.fechaFalta.startsWith(mes)) &&
    (!texto || `${j.estudiante} ${j.motivo}`.toLowerCase().includes(texto)));

  const pendientes = justificaciones.filter(j => j.estado === 'PENDIENTE').length;
  document.getElementById('subtitulo').textContent = pendientes
    ? `${pendientes} ${pendientes === 1 ? 'justificación pendiente' : 'justificaciones pendientes'} de revisión`
    : 'No hay justificaciones pendientes de revisión';

  document.getElementById('lista').innerHTML = lista.length ? lista.map(j => `
    <article class="solicitud ${j.idJustificacion === seleccionada ? 'seleccionada' : ''}" data-id="${j.idJustificacion}">
      <div>
        <strong>${esc(j.estudiante)}</strong>
        <span>${esc(j.seccion)} · ${TEXTO_ESTADO[j.estadoAsistencia] || ''} del ${fmtFecha(j.fechaFalta)}</span>
      </div>
      ${chipEstado(j.estado)}
    </article>`).join('') : '<p class="vacio">No hay justificaciones con esos filtros.</p>';
}

function elegir(evento) {
  const item = evento.target.closest('.solicitud');
  if (!item) return;
  seleccionada = Number(item.dataset.id);
  mostrarLista();
  mostrarDetalle();
}

function mostrarDetalle() {
  const j = justificaciones.find(x => x.idJustificacion === seleccionada);
  if (!j) return;
  const estadoAsistencia = (TEXTO_ESTADO[j.estadoAsistencia] || '').toLowerCase();
  const revisa = ['DIRECCION', 'DOCENTE'].includes(rol) && j.estado === 'PENDIENTE';
  let resultado = '';
  if (j.estado === 'APROBADA') {
    resultado = `<p class="advertencia">El registro sigue figurando como ${estadoAsistencia}, ahora justificada,
      y ya no cuenta para las alertas. Los avisos de WhatsApp que no se habían enviado se anularon.</p>`;
  } else if (j.estado === 'RECHAZADA') {
    resultado = `<p class="advertencia">La ${estadoAsistencia} sigue contando como injustificada.</p>`;
  } else if (!revisa) {
    resultado = `<p class="advertencia">Pendiente: la revisa la dirección o el tutor de la sección.</p>`;
  }

  document.getElementById('detalle').innerHTML = `
    <h2>${esc(j.estudiante)}</h2>
    <dl>
      <dt>Sección</dt><dd>${esc(j.seccion)}</dd>
      <dt>Fecha</dt><dd>${fmtFechaLarga(j.fechaFalta)} · ${TEXTO_ESTADO[j.estadoAsistencia] || ''}</dd>
      <dt>Motivo</dt><dd>${esc(j.motivo)}</dd>
      <dt>Observación</dt><dd>${j.observacion ? esc(j.observacion) : '—'}</dd>
      <dt>Documento</dt><dd>${j.tieneDocumento
        ? `<a href="/api/justificaciones/${j.idJustificacion}/documento" target="_blank" rel="noopener">Ver documento de sustento</a>`
        : '<span class="canal">Sin documento adjunto</span>'}</dd>
      <dt>Registrada por</dt><dd>${esc(j.registradaPor || '—')} · ${fmtFechaHora(j.presentadaEn)}</dd>
      <dt>Estado</dt><dd>${chipEstado(j.estado)}</dd>
      ${j.revisadaEn ? `<dt>Revisada por</dt><dd>${esc(j.revisor || '—')} · ${fmtFechaHora(j.revisadaEn)}</dd>` : ''}
      ${j.comentarioRevision ? `<dt>Comentario</dt><dd>${esc(j.comentarioRevision)}</dd>` : ''}
    </dl>
    ${resultado}
    ${revisa ? `<div class="acciones-fila acciones-revision">
      <button class="boton-principal" data-accion="aprobar">Aprobar</button>
      <button class="boton-peligro" data-accion="rechazar">Rechazar</button>
    </div>` : ''}`;
}

async function accionDetalle(evento) {
  const boton = evento.target.closest('button[data-accion]');
  if (!boton) return;
  const j = justificaciones.find(x => x.idJustificacion === seleccionada);
  if (boton.dataset.accion === 'aprobar') {
    if (!confirm(`¿Aprobar la justificación de ${j.estudiante} del ${fmtFecha(j.fechaFalta)}?`)) return;
    try {
      await api(`/justificaciones/${j.idJustificacion}/revision`, 'PUT', { aprobar: true });
      avisar('Justificación aprobada', 'ok');
      await cargar();
    } catch (e) {
      avisar(e.message, 'error');
    }
  } else {
    const form = document.getElementById('form-rechazo');
    form.reset();
    form.querySelector('.mensaje-error').textContent = '';
    document.getElementById('rechazo-alumno').innerHTML =
      `<strong>${esc(j.estudiante)}</strong> · ${fmtFecha(j.fechaFalta)} · ${esc(j.motivo)}`;
    abrirModal('modal-rechazo');
  }
}

async function rechazar(evento) {
  evento.preventDefault();
  const form = evento.target;
  const comentario = form.comentario.value.trim();
  if (!comentario) {
    form.querySelector('.mensaje-error').textContent = 'Indique el motivo del rechazo';
    return;
  }
  try {
    await api(`/justificaciones/${seleccionada}/revision`, 'PUT', { aprobar: false, comentario });
    cerrarModal('modal-rechazo');
    avisar('Justificación rechazada', 'ok');
    await cargar();
  } catch (e) {
    form.querySelector('.mensaje-error').textContent = e.message;
  }
}

async function registrar(evento) {
  evento.preventDefault();
  const form = evento.target;
  const error = form.querySelector('.mensaje-error');
  if (!form.documento.files.length) {
    error.textContent = 'Adjunte el documento de sustento: una foto o el PDF';
    return;
  }
  try {
    const creada = await api('/justificaciones', 'POST', new FormData(form));
    cerrarModal('modal-justificar');
    avisar(`Justificación de ${creada.estudiante} registrada; queda pendiente de revisión`, 'ok');
    seleccionada = creada.idJustificacion;
    document.getElementById('estado').value = '';
    document.getElementById('mes').value = creada.fechaFalta.substring(0, 7);
    await cargar();
  } catch (e) {
    error.textContent = e.message;
  }
}

iniciar();
