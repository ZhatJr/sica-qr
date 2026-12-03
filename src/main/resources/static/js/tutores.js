/* ===========================================================
   V11 · Secciones y tutores (ADMINISTRADOR)
   API: GET /api/secciones · GET /api/admin/docentes
        GET/POST /api/admin/asignaciones · PUT /api/admin/asignaciones/{id}/quitar
   =========================================================== */

let secciones = [];
let asignaciones = [];

async function iniciar() {
  await iniciarPagina('tutores');
  const [listaSecciones, docentes] = await Promise.all([api('/secciones'), api('/admin/docentes')]);
  secciones = listaSecciones;
  document.getElementById('seccion-form').innerHTML =
    secciones.map(s => `<option value="${s.idSeccion}">${esc(s.etiqueta)}</option>`).join('');
  document.getElementById('docente-form').innerHTML = docentes.length
    ? docentes.map(d => `<option value="${d.idUsuario}">${esc(d.apellidos)}, ${esc(d.nombres)}</option>`).join('')
    : '<option value="">No hay docentes activos</option>';

  document.getElementById('boton-asignar').addEventListener('click', () => abrirAsignacion(null));
  document.getElementById('form-asignar').addEventListener('submit', asignar);
  document.getElementById('buscar').addEventListener('input', pintar);
  document.getElementById('filtro-nivel').addEventListener('change', pintar);
  document.getElementById('filas').addEventListener('click', accionFila);
  await cargar();
}

async function cargar() {
  try {
    asignaciones = await api('/admin/asignaciones');
    pintar();
  } catch (e) {
    avisar(e.message, 'error');
  }
}

function etiquetaDocente(a) {
  return `<span class="marca docente">${esc(a.docente)}
    <button class="quitar" data-quitar="${a.idAsignacion}" title="Quitar asignación" aria-label="Quitar">×</button></span>`;
}

function pintar() {
  const texto = document.getElementById('buscar').value.trim().toLowerCase();
  const nivel = document.getElementById('filtro-nivel').value;
  const sinTutor = secciones.filter(s => !asignaciones.some(a => a.idSeccion === s.idSeccion && a.tipo === 'TUTOR')).length;
  document.getElementById('subtitulo').textContent = `${secciones.length} secciones` +
    (sinTutor ? ` · ${sinTutor} sin tutor asignado` : ' · todas tienen tutor');

  const filas = secciones.filter(s => {
    const docentes = asignaciones.filter(a => a.idSeccion === s.idSeccion).map(a => a.docente).join(' ');
    return (!nivel || s.etiqueta.startsWith(nivel)) &&
      (!texto || `${s.etiqueta} ${docentes}`.toLowerCase().includes(texto));
  });

  document.getElementById('filas').innerHTML = filas.length ? filas.map(s => {
    const deSeccion = asignaciones.filter(a => a.idSeccion === s.idSeccion);
    const tutor = deSeccion.find(a => a.tipo === 'TUTOR');
    const otros = deSeccion.filter(a => a.tipo !== 'TUTOR');
    return `<tr>
      <td class="nw"><strong>${esc(s.etiqueta)}</strong></td>
      <td>${tutor ? etiquetaDocente(tutor)
                  : `<button class="boton-secundario boton-chico" data-seccion="${s.idSeccion}">Asignar tutor</button>`}</td>
      <td><div class="acciones-fila">${otros.map(etiquetaDocente).join('') || '<span class="canal">—</span>'}</div></td>
    </tr>`;
  }).join('') : filaVacia(3, 'No hay secciones que coincidan.');
}

function abrirAsignacion(idSeccion) {
  const form = document.getElementById('form-asignar');
  form.reset();
  if (idSeccion) {
    form.idSeccion.value = idSeccion;
    form.tipo.value = 'TUTOR';
  }
  abrirModal('modal-asignar');
}

async function asignar(evento) {
  evento.preventDefault();
  const form = evento.target;
  const datos = leerFormulario(form);
  try {
    await api('/admin/asignaciones', 'POST', {
      idUsuario: Number(datos.idUsuario), idSeccion: Number(datos.idSeccion), tipo: datos.tipo
    });
    cerrarModal('modal-asignar');
    avisar('Sección asignada', 'ok');
    await cargar();
  } catch (e) {
    form.querySelector('.mensaje-error').textContent = e.message;
  }
}

async function accionFila(evento) {
  const quitar = evento.target.closest('[data-quitar]');
  const nueva = evento.target.closest('[data-seccion]');
  if (nueva) {
    abrirAsignacion(nueva.dataset.seccion);
    return;
  }
  if (!quitar) return;
  const asignacion = asignaciones.find(a => a.idAsignacion === Number(quitar.dataset.quitar));
  if (!(await confirmar(`${asignacion.docente} dejará de ver la asistencia de ${asignacion.seccion}.`,
    { titulo: 'Quitar asignación', aceptar: 'Quitar', peligro: true }))) return;
  try {
    await api(`/admin/asignaciones/${asignacion.idAsignacion}/quitar`, 'PUT');
    avisar('Asignación retirada', 'ok');
    await cargar();
  } catch (e) {
    avisar(e.message, 'error');
  }
}

iniciar();
