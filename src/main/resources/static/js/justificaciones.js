/* ===========================================================
   V07 · Justificaciones (RF-05, RF-06)
   «Por justificar»: el sistema lista las tardanzas e inasistencias sin justificar
   que siguen dentro del plazo; se elige una y se adjunta el documento.
   CU-05: lo que registra el auxiliar queda PENDIENTE.
   CU-06: la dirección, el administrador o el tutor la aprueban o rechazan;
          si la registra la dirección o el administrador, queda aprobada en el acto.
   API: GET /api/justificaciones · GET /api/justificaciones/por-justificar
        POST /api/justificaciones (multipart) · PUT /api/justificaciones/{id}/revision
        GET /api/justificaciones/{id}/documento
   =========================================================== */

let justificaciones = [];
let faltas = [];
let seleccionada = null;
let rol = null;
const APRUEBAN_AL_REGISTRAR = ['DIRECCION', 'ADMINISTRADOR'];

async function iniciar() {
  const usuario = await iniciarPagina('justificaciones');
  rol = usuario.rol;
  const registra = ['ADMINISTRADOR', 'AUXILIAR', 'DIRECCION'].includes(rol);
  // Quien revisa ve primero las pendientes; el auxiliar, todas las suyas del mes
  document.getElementById('estado').value = rol === 'AUXILIAR' ? '' : 'PENDIENTE';
  document.getElementById('mes').value = rol === 'AUXILIAR' ? hoyIso().substring(0, 7) : '';
  ['estado', 'mes'].forEach(id => document.getElementById(id).addEventListener('change', mostrarLista));
  document.getElementById('buscar').addEventListener('input', mostrarLista);
  document.getElementById('lista').addEventListener('click', elegir);
  document.getElementById('detalle').addEventListener('click', accionDetalle);
  document.getElementById('form-rechazo').addEventListener('submit', rechazar);

  if (registra) {
    document.getElementById('pestanas').hidden = false;
    document.getElementById('pestanas').addEventListener('click', cambiarPestana);
    document.getElementById('buscar-faltas').addEventListener('input', mostrarFaltas);
    document.getElementById('filas-faltas').addEventListener('click', abrirJustificar);
    document.getElementById('form-justificar').addEventListener('submit', registrar);
    mostrarPestana('por-justificar');
  }
  await cargar();
}

function cambiarPestana(evento) {
  const boton = evento.target.closest('button[data-pestana]');
  if (boton) mostrarPestana(boton.dataset.pestana);
}

function mostrarPestana(nombre) {
  document.querySelectorAll('#pestanas button').forEach(b => b.classList.toggle('activo', b.dataset.pestana === nombre));
  document.querySelectorAll('[data-panel]').forEach(p => { p.hidden = p.dataset.panel !== nombre; });
}

async function cargar() {
  try {
    const conFaltas = !document.getElementById('pestanas').hidden;
    [justificaciones, faltas] = await Promise.all([
      api('/justificaciones'),
      conFaltas ? api('/justificaciones/por-justificar') : Promise.resolve([])
    ]);
    mostrarLista();
    mostrarFaltas();
    if (seleccionada) mostrarDetalle();
  } catch (error) {
    avisar(error.message, 'error');
  }
}

/* ---------- Por justificar ---------- */

function mostrarFaltas() {
  const texto = document.getElementById('buscar-faltas').value.trim().toLowerCase();
  const lista = faltas.filter(f => !texto || `${f.estudiante} ${f.seccion} ${f.dni}`.toLowerCase().includes(texto));
  document.getElementById('cuenta-faltas').textContent = faltas.length || '';
  document.getElementById('leyenda-faltas').textContent = APRUEBAN_AL_REGISTRAR.includes(rol)
    ? 'Al justificar desde su cuenta, la justificación queda aprobada en el mismo paso.'
    : 'La justificación que registre quedará pendiente hasta que la dirección o el tutor la revisen.';
  document.getElementById('filas-faltas').innerHTML = lista.length ? lista.map(f => `<tr>
    <td class="nw">${fmtFecha(f.fecha)}</td>
    <td>${esc(f.estudiante)}<br><small class="canal">DNI ${esc(f.dni)}</small></td>
    <td class="nw">${esc(f.seccion)}</td>
    <td>${chipEstado(f.estado)}${f.hora ? ` <small class="canal">${esc(f.hora)}</small>` : ''}</td>
    <td class="nw">${fmtFecha(f.plazoHasta)}</td>
    <td><button class="boton-secundario boton-chico" data-registro="${f.idRegistro}">Justificar</button></td>
  </tr>`).join('') : filaVacia(6, 'No hay tardanzas ni inasistencias por justificar dentro del plazo.');
}

function abrirJustificar(evento) {
  const boton = evento.target.closest('button[data-registro]');
  if (!boton) return;
  const f = faltas.find(x => x.idRegistro === Number(boton.dataset.registro));
  const form = document.getElementById('form-justificar');
  form.reset();
  form.dni.value = f.dni;
  form.fecha.value = f.fecha;
  form.querySelector('.mensaje-error').textContent = '';
  document.getElementById('justificar-alumno').innerHTML =
    `<strong>${esc(f.estudiante)}</strong> · ${esc(f.seccion)}<br>${TEXTO_ESTADO[f.estado]} del ${fmtFechaLarga(f.fecha)}`;
  const aprueba = APRUEBAN_AL_REGISTRAR.includes(rol);
  document.getElementById('justificar-nota').textContent = aprueba
    ? 'Adjunte el documento que trajo el apoderado. Quedará aprobada al registrarla.'
    : 'Adjunte el documento que trajo el apoderado. Quedará pendiente hasta que la dirección o el tutor la revisen.';
  document.getElementById('boton-justificar').textContent = aprueba ? 'Registrar y aprobar' : 'Registrar';
  abrirModal('modal-justificar');
}

function mostrarLista() {
  const estado = document.getElementById('estado').value;
  const mes = document.getElementById('mes').value;
  const texto = document.getElementById('buscar').value.trim().toLowerCase();
  const lista = justificaciones.filter(j => (!estado || j.estado === estado) &&
    (!mes || j.fechaFalta.startsWith(mes)) &&
    (!texto || `${j.estudiante} ${j.motivo}`.toLowerCase().includes(texto)));

  const pendientes = justificaciones.filter(j => j.estado === 'PENDIENTE').length;
  document.getElementById('cuenta-pendientes').textContent = pendientes || '';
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
  const revisa = ['DIRECCION', 'ADMINISTRADOR', 'DOCENTE'].includes(rol) && j.estado === 'PENDIENTE';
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
    if (!(await confirmar(`La ${(TEXTO_ESTADO[j.estadoAsistencia] || '').toLowerCase()} de ${j.estudiante} del ${fmtFecha(j.fechaFalta)} quedará justificada.`,
      { titulo: 'Aprobar justificación', aceptar: 'Aprobar' }))) return;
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
    avisar(creada.estado === 'APROBADA'
      ? `Justificación de ${creada.estudiante} registrada y aprobada`
      : `Justificación de ${creada.estudiante} registrada; queda pendiente de revisión`, 'ok');
    seleccionada = creada.idJustificacion;
    document.getElementById('estado').value = '';
    document.getElementById('mes').value = creada.fechaFalta.substring(0, 7);
    await cargar();
    mostrarPestana('registradas');
  } catch (e) {
    error.textContent = e.message;
  }
}

iniciar();
