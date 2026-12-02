/* ===========================================================
   V07 · Justificaciones
   El apoderado justifica en dirección; el administrador registra la justificación
   ya aprobada. El docente (solo sus secciones) y la dirección las consultan.
   API: GET /api/justificaciones · POST /api/justificaciones (ADMINISTRADOR)
   =========================================================== */

let justificaciones = [];
let seleccionada = null;

async function iniciar() {
  const usuario = await iniciarPagina('justificaciones');
  document.getElementById('mes').value = hoyIso().substring(0, 7);
  document.getElementById('mes').addEventListener('change', mostrarLista);
  document.getElementById('buscar').addEventListener('input', mostrarLista);
  document.getElementById('lista').addEventListener('click', elegir);

  if (usuario.rol === 'ADMINISTRADOR') {
    const boton = document.getElementById('boton-registrar');
    boton.hidden = false;
    boton.addEventListener('click', () => {
      const form = document.getElementById('form-justificar');
      form.reset();
      form.fecha.value = hoyIso();
      form.fecha.max = hoyIso();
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
  } catch (error) {
    avisar(error.message, 'error');
  }
}

function mostrarLista() {
  const mes = document.getElementById('mes').value;
  const texto = document.getElementById('buscar').value.trim().toLowerCase();
  const lista = justificaciones.filter(j => (!mes || j.fechaFalta.startsWith(mes)) &&
    (!texto || `${j.estudiante} ${j.motivo}`.toLowerCase().includes(texto)));
  document.getElementById('subtitulo').textContent =
    `${lista.length} ${lista.length === 1 ? 'justificación registrada' : 'justificaciones registradas'} en el mes`;

  document.getElementById('lista').innerHTML = lista.length ? lista.map(j => `
    <article class="solicitud ${j.idJustificacion === seleccionada ? 'seleccionada' : ''}" data-id="${j.idJustificacion}">
      <div>
        <strong>${esc(j.estudiante)}</strong>
        <span>${esc(j.seccion)} · ${TEXTO_ESTADO[j.estadoAsistencia] || ''} del ${fmtFecha(j.fechaFalta)}</span>
      </div>
      ${chipEstado(j.estado)}
    </article>`).join('') : '<p class="vacio">No hay justificaciones en el mes.</p>';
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
  document.getElementById('detalle').innerHTML = `
    <h2>${esc(j.estudiante)}</h2>
    <dl>
      <dt>Sección</dt><dd>${esc(j.seccion)}</dd>
      <dt>Fecha justificada</dt><dd>${fmtFechaLarga(j.fechaFalta)} · ${TEXTO_ESTADO[j.estadoAsistencia] || ''}</dd>
      <dt>Motivo</dt><dd>${esc(j.motivo)}</dd>
      <dt>Observación</dt><dd>${j.observacion ? esc(j.observacion) : '—'}</dd>
      <dt>Estado</dt><dd>${chipEstado(j.estado)}</dd>
      <dt>Registrada por</dt><dd>${j.revisor ? esc(j.revisor) : '—'} · ${fmtFechaHora(j.presentadaEn)}</dd>
    </dl>
    <p class="advertencia">
      El registro sigue figurando como ${(TEXTO_ESTADO[j.estadoAsistencia] || '').toLowerCase()} justificada
      y ya no cuenta para las alertas. Los avisos de WhatsApp que no se habían enviado se anularon.
    </p>`;
}

async function registrar(evento) {
  evento.preventDefault();
  const form = evento.target;
  try {
    const creada = await api('/justificaciones', 'POST', leerFormulario(form));
    cerrarModal('modal-justificar');
    avisar(`Justificación registrada para ${creada.estudiante}`, 'ok');
    seleccionada = creada.idJustificacion;
    document.getElementById('mes').value = creada.fechaFalta.substring(0, 7);
    await cargar();
    mostrarDetalle();
  } catch (e) {
    form.querySelector('.mensaje-error').textContent = e.message;
  }
}

iniciar();
