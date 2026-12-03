/* ===========================================================
   V14 · Año escolar (ADMINISTRADOR)
   API: GET/POST /api/admin/periodos · PUT /api/admin/periodos/{id}/activar
        GET/POST /api/admin/periodos/{id}/promocion
   =========================================================== */

let periodos = [];
let secciones = [];
let planificado = null;
let estudiantes = [];

async function iniciar() {
  await iniciarPagina('anio-escolar');
  // Cantidad de matriculados por sección: los estudiantes vienen de la pantalla Estudiantes
  const [listaSecciones, matriculados] = await Promise.all([api('/secciones'), api('/admin/estudiantes')]);
  secciones = listaSecciones;
  const cantidad = id => matriculados.filter(e => e.idSeccion === id && e.estadoMatricula === 'ACTIVA').length;
  document.getElementById('seccion-origen').innerHTML = '<option value="">Seleccione</option>' +
    secciones.map(s => `<option value="${s.idSeccion}">${esc(s.etiqueta)} · ${cantidad(s.idSeccion) || 'sin'} estudiantes</option>`).join('');
  document.getElementById('seccion-destino').innerHTML =
    secciones.map(s => `<option value="${s.idSeccion}">${esc(s.etiqueta)}</option>`).join('');

  document.getElementById('boton-planificar').addEventListener('click', abrirPlanificar);
  document.getElementById('form-planificar').addEventListener('submit', planificar);
  document.getElementById('seccion-origen').addEventListener('change', cargarPromocion);
  document.getElementById('marcar-todos').addEventListener('change', marcarTodos);
  document.getElementById('filas-promocion').addEventListener('change', actualizarBoton);
  document.getElementById('boton-promover').addEventListener('click', promover);
  document.getElementById('boton-activar').addEventListener('click', activar);
  document.getElementById('boton-cancelar').addEventListener('click', cancelarPlanificacion);
  document.getElementById('filas-promocion').addEventListener('click', quitarMatricula);
  await cargar();
}

async function cargar() {
  try {
    periodos = await api('/admin/periodos');
  } catch (e) {
    avisar(e.message, 'error');
    return;
  }
  planificado = periodos.find(p => p.estado === 'PLANIFICADO') || null;
  const activo = periodos.find(p => p.estado === 'ACTIVO');

  document.getElementById('filas').innerHTML = periodos.map(p => `<tr>
    <td><strong>${p.anio}</strong></td><td>${fmtFecha(p.fechaInicio)}</td><td>${fmtFecha(p.fechaFin)}</td>
    <td>${chipEstado(p.estado)}</td><td>${p.matriculas}</td></tr>`).join('') || filaVacia(5);

  document.getElementById('subtitulo').textContent = activo ? `Año en curso: ${activo.anio}` : 'No hay un año activo';
  document.getElementById('sin-planificar').hidden = !!planificado;
  document.getElementById('preparacion').hidden = !planificado;
  if (planificado) {
    document.getElementById('texto-activar').textContent =
      `Hágalo cuando empiecen las clases del ${planificado.anio}. Ya hay ${planificado.matriculas} estudiantes matriculados en ese año.`;
    document.getElementById('boton-activar').textContent = `Activar el año ${planificado.anio}`;
    document.getElementById('boton-cancelar').textContent = `Cancelar la planificación del ${planificado.anio}`;
  }
}

function abrirPlanificar() {
  const form = document.getElementById('form-planificar');
  const ultimo = periodos.length ? Math.max(...periodos.map(p => p.anio)) : new Date().getFullYear();
  form.reset();
  form.anio.value = ultimo + 1;
  form.fechaInicio.value = `${ultimo + 1}-03-02`;
  form.fechaFin.value = `${ultimo + 1}-12-18`;
  abrirModal('modal-planificar');
}

async function planificar(evento) {
  evento.preventDefault();
  const form = evento.target;
  const datos = leerFormulario(form);
  datos.anio = Number(datos.anio);
  try {
    await api('/admin/periodos', 'POST', datos);
    cerrarModal('modal-planificar');
    avisar(`Año ${datos.anio} planificado`, 'ok');
    await cargar();
  } catch (e) {
    form.querySelector('.mensaje-error').textContent = e.message;
  }
}

/* Sugiere la misma sección del grado siguiente: Primaria 5.° A -> Primaria 6.° A */
function sugerirDestino(idOrigen) {
  const origen = secciones.find(s => s.idSeccion === idOrigen);
  const grado = s => s.etiqueta.substring(0, s.etiqueta.lastIndexOf(' '));
  const letra = s => s.etiqueta.substring(s.etiqueta.lastIndexOf(' ') + 1);
  const grados = [...new Set(secciones.map(grado))];
  const siguiente = grados[grados.indexOf(grado(origen)) + 1];
  return secciones.find(s => grado(s) === siguiente && letra(s) === letra(origen));
}

async function cargarPromocion() {
  const idOrigen = Number(document.getElementById('seccion-origen').value);
  const cuerpo = document.getElementById('filas-promocion');
  document.getElementById('marcar-todos').checked = false;
  if (!idOrigen) {
    cuerpo.innerHTML = filaVacia(4, 'Elija una sección.');
    actualizarBoton();
    return;
  }
  const destino = sugerirDestino(idOrigen);
  // 5.° de secundaria no tiene grado siguiente: sus estudiantes egresan. Se propone la misma
  // sección (solo para quien repite) y nadie queda marcado de antemano
  document.getElementById('seccion-destino').value = destino ? destino.idSeccion : idOrigen;
  document.getElementById('aviso-egreso').hidden = !!destino;

  try {
    estudiantes = await api(`/admin/periodos/${planificado.idPeriodo}/promocion?idSeccionOrigen=${idOrigen}`);
  } catch (e) {
    avisar(e.message, 'error');
    return;
  }
  cuerpo.innerHTML = estudiantes.length ? estudiantes.map(e => `<tr class="${e.seccionNueva ? 'inactivo' : ''}">
    <td><input type="checkbox" value="${e.idEstudiante}" ${e.seccionNueva ? 'disabled' : destino ? 'checked' : ''} aria-label="Seleccionar"></td>
    <td>${esc(e.estudiante)}</td><td>${esc(e.codigo)}</td>
    <td>${e.seccionNueva
      ? `${esc(e.seccionNueva)} <button class="boton-secundario boton-chico" data-quitar="${e.idEstudiante}">Quitar</button>`
      : '<span class="canal">sin matrícula</span>'}</td></tr>`).join('')
    : filaVacia(4, 'La sección no tiene estudiantes matriculados.');
  document.getElementById('marcar-todos').checked = !!destino && estudiantes.some(e => !e.seccionNueva);
  actualizarBoton();
}

function seleccionados() {
  return [...document.querySelectorAll('#filas-promocion input:checked')].map(c => Number(c.value));
}

function marcarTodos(evento) {
  document.querySelectorAll('#filas-promocion input:not(:disabled)').forEach(c => { c.checked = evento.target.checked; });
  actualizarBoton();
}

function actualizarBoton() {
  const cantidad = seleccionados().length;
  const boton = document.getElementById('boton-promover');
  boton.disabled = cantidad === 0;
  boton.textContent = cantidad ? `Matricular ${cantidad} en ${planificado ? planificado.anio : ''}` : 'Matricular seleccionados';
}

async function promover() {
  const destino = document.getElementById('seccion-destino');
  try {
    const r = await api(`/admin/periodos/${planificado.idPeriodo}/promocion`, 'POST', {
      idSeccionDestino: Number(destino.value), idsEstudiantes: seleccionados()
    });
    avisar(`${r.matriculados} estudiantes matriculados en ${destino.selectedOptions[0].text}`, 'ok');
    await cargar();
    await cargarPromocion();
  } catch (e) {
    avisar(e.message, 'error');
  }
}

/* Quita a un estudiante matriculado por error en el año nuevo */
async function quitarMatricula(evento) {
  const boton = evento.target.closest('button[data-quitar]');
  if (!boton) return;
  const e = estudiantes.find(x => x.idEstudiante === Number(boton.dataset.quitar));
  if (!(await confirmar(`${e.estudiante} ya no quedará matriculado en el año ${planificado.anio}. Luego puede volver a matricularlo.`,
    { titulo: `Quitar del año ${planificado.anio}`, aceptar: 'Quitar', peligro: true }))) return;
  try {
    await api(`/admin/periodos/${planificado.idPeriodo}/promocion/${e.idEstudiante}/quitar`, 'PUT');
    avisar(`${e.estudiante} ya no está matriculado en ${planificado.anio}`, 'ok');
    await cargar();
    await cargarPromocion();
  } catch (error) {
    avisar(error.message, 'error');
  }
}

/* Descarta el año en planificación: sus matrículas, calendario y horario. El año activo no cambia */
async function cancelarPlanificacion() {
  if (!(await confirmar(`Se borrarán las ${planificado.matriculas} matrículas del ${planificado.anio}, su calendario y su horario. ` +
      'El año en curso no cambia.', { titulo: `Cancelar la planificación del ${planificado.anio}`, aceptar: 'Cancelar planificación', peligro: true }))) return;
  try {
    await api(`/admin/periodos/${planificado.idPeriodo}/cancelar`, 'PUT');
    avisar(`Se canceló la planificación del año ${planificado.anio}`, 'ok');
    document.getElementById('seccion-origen').value = '';
    await cargar();
    await cargarPromocion();
  } catch (error) {
    avisar(error.message, 'error');
  }
}

async function activar() {
  const activo = periodos.find(p => p.estado === 'ACTIVO');
  if (!(await confirmar(`Se cerrará el año ${activo ? activo.anio : ''} y empezará el ${planificado.anio}. Esta operación no se puede deshacer.`,
    { titulo: `Activar el año ${planificado.anio}`, aceptar: 'Activar', peligro: true }))) return;
  try {
    await api(`/admin/periodos/${planificado.idPeriodo}/activar`, 'PUT');
    avisar(`El año ${planificado.anio} está activo`, 'ok');
    await cargar();
  } catch (e) {
    avisar(e.message, 'error');
  }
}

iniciar();
