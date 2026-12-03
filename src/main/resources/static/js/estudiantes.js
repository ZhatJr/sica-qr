/* ===========================================================
   V10 · Estudiantes (ADMINISTRADOR)
   API: GET/POST /api/admin/estudiantes · PUT /api/admin/estudiantes/{id}
        PUT /api/admin/estudiantes/{id}/retiro · POST /api/admin/estudiantes/{id}/foto
   Sin el consentimiento del apoderado no se registra al estudiante (Ley N.° 29733).
   =========================================================== */

let estudiantes = [];
let editando = null;
let seleccionado = null;
let verTodos = false;
const FILAS_INICIALES = 60;

async function iniciar() {
  await iniciarPagina('estudiantes');
  const secciones = await cargarSecciones('filtro-seccion');
  document.getElementById('seccion-form').innerHTML =
    secciones.map(s => `<option value="${s.idSeccion}">${esc(s.etiqueta)}</option>`).join('');

  document.getElementById('boton-nuevo').addEventListener('click', () => abrirFormulario(null));
  document.getElementById('form-estudiante').addEventListener('submit', guardar);
  document.getElementById('form-retiro').addEventListener('submit', retirar);
  document.getElementById('form-foto').addEventListener('submit', subirFoto);
  document.getElementById('foto-elegir').addEventListener('click', () => document.querySelector('#form-foto [name=foto]').click());
  document.querySelector('#form-foto [name=foto]').addEventListener('change', elegirFoto);
  document.getElementById('foto-imagen').addEventListener('error', () => mostrarFoto(null, 'No se pudo cargar la foto', 'Elegir foto'));
  document.getElementById('foto-eliminar').addEventListener('click', eliminarFoto);
  document.getElementById('modal-foto').addEventListener('close', liberarVistaPrevia);
  document.getElementById('buscar').addEventListener('input', pintar);
  document.getElementById('filtro-seccion').addEventListener('change', pintar);
  document.getElementById('filas').addEventListener('click', accionFila);
  document.getElementById('boton-mas').addEventListener('click', () => { verTodos = true; pintar(); });
  await cargar();
}

async function cargar() {
  try {
    estudiantes = await api('/admin/estudiantes');
    pintar();
  } catch (e) {
    avisar(e.message, 'error');
  }
}

function pintar() {
  const texto = document.getElementById('buscar').value.trim().toLowerCase();
  const seccion = document.getElementById('filtro-seccion').value;
  const lista = estudiantes.filter(e =>
    (!seccion || String(e.idSeccion) === seccion) &&
    (!texto || `${e.nombres} ${e.apellidos} ${e.dni} ${e.codigo}`.toLowerCase().includes(texto)));

  const activos = estudiantes.filter(e => e.estadoMatricula === 'ACTIVA').length;
  const sinConsentimiento = estudiantes.filter(e => e.estadoMatricula === 'ACTIVA' && !e.consentimientoEn).length;
  document.getElementById('subtitulo').textContent = `${activos} estudiantes matriculados` +
    (sinConsentimiento ? ` · ${sinConsentimiento} sin consentimiento registrado` : '');

  // Con muchos estudiantes se muestran los primeros; el filtro por sección acota la lista
  const visibles = verTodos ? lista : lista.slice(0, FILAS_INICIALES);
  const botonMas = document.getElementById('boton-mas');
  botonMas.hidden = lista.length <= visibles.length;
  botonMas.textContent = `Mostrar los ${lista.length} estudiantes`;

  document.getElementById('filas').innerHTML = visibles.length ? visibles.map(e => `
    <tr class="${e.estadoMatricula === 'ACTIVA' ? '' : 'inactivo'} ${e.consentimientoEn ? '' : 'fila-sin-consentimiento'}">
      <td>${esc(e.apellidos)}, ${esc(e.nombres)}<br><small class="canal">${esc(e.codigo)}${e.tieneFoto ? ' · con foto' : ''}</small></td>
      <td>${esc(e.dni)}</td>
      <td class="nw">${esc(e.seccion)}</td>
      <td>${e.apoderadoNombres ? `${esc(e.apoderadoNombres)} ${esc(e.apoderadoApellidos)}<br><small class="canal">${esc(e.parentesco)} · ${esc(e.apoderadoTelefono)}</small>` : '—'}</td>
      <td>${e.estadoMatricula ? chipEstado(e.estadoMatricula) : '—'}</td>
      <td>${e.estadoCredencial === 'ACTIVA' ? chipEstado('ACTIVA') : '<span class="marca">sin credencial</span>'}</td>
      <td><div class="acciones-fila">
        <button class="boton-secundario boton-chico" data-accion="editar" data-id="${e.idEstudiante}">Editar</button>
        <button class="boton-secundario boton-chico" data-accion="foto" data-id="${e.idEstudiante}">Foto</button>
        ${e.estadoMatricula === 'ACTIVA' ? `<button class="boton-peligro boton-chico" data-accion="retiro" data-id="${e.idEstudiante}">Retiro</button>` : ''}
      </div></td>
    </tr>`).join('') : filaVacia(7, 'No hay estudiantes que coincidan.');
}

function abrirFormulario(estudiante) {
  editando = estudiante;
  const form = document.getElementById('form-estudiante');
  form.reset();
  document.getElementById('titulo-modal').textContent = estudiante ? 'Editar estudiante' : 'Registrar estudiante';
  if (estudiante) {
    ['nombres', 'apellidos', 'dni', 'fechaNacimiento', 'apoderadoNombres', 'apoderadoApellidos',
     'apoderadoDni', 'apoderadoTelefono'].forEach(c => { form[c].value = estudiante[c] || ''; });
    if (estudiante.idSeccion) form.idSeccion.value = estudiante.idSeccion;
    if (estudiante.parentesco) form.parentesco.value = estudiante.parentesco;
    form.consentimiento.checked = !!estudiante.consentimientoEn;
  }
  abrirModal('modal-estudiante');
}

async function guardar(evento) {
  evento.preventDefault();
  const form = evento.target;
  const datos = leerFormulario(form);
  datos.idSeccion = Number(datos.idSeccion);
  const error = form.querySelector('.mensaje-error');

  if (!datos.consentimiento && !editando) {
    error.textContent = 'Marque la casilla de consentimiento: sin él no se registran los datos del menor.';
    return;
  }
  try {
    if (editando) {
      await api('/admin/estudiantes/' + editando.idEstudiante, 'PUT', datos);
      avisar('Datos actualizados', 'ok');
    } else {
      const creado = await api('/admin/estudiantes', 'POST', datos);
      avisar(`${creado.nombres} quedó matriculado con el código ${creado.codigo} y su credencial QR`, 'ok');
    }
    cerrarModal('modal-estudiante');
    await cargar();
  } catch (e) {
    error.textContent = e.message;
  }
}

function accionFila(evento) {
  const boton = evento.target.closest('button[data-accion]');
  if (!boton) return;
  seleccionado = estudiantes.find(e => e.idEstudiante === Number(boton.dataset.id));
  if (boton.dataset.accion === 'editar') {
    abrirFormulario(seleccionado);
  } else if (boton.dataset.accion === 'retiro') {
    document.getElementById('form-retiro').reset();
    document.getElementById('retiro-nombre').textContent = `${seleccionado.apellidos}, ${seleccionado.nombres} · ${seleccionado.seccion}`;
    abrirModal('modal-retiro');
  } else if (boton.dataset.accion === 'foto') {
    abrirFoto();
  }
}

async function retirar(evento) {
  evento.preventDefault();
  const form = evento.target;
  try {
    await api(`/admin/estudiantes/${seleccionado.idEstudiante}/retiro`, 'PUT', leerFormulario(form));
    cerrarModal('modal-retiro');
    avisar('Matrícula cerrada y credencial revocada', 'ok');
    await cargar();
  } catch (e) {
    form.querySelector('.mensaje-error').textContent = e.message;
  }
}

/* ---------- Foto: muestra la actual y permite cambiarla ---------- */
const MAXIMO_FOTO = 2 * 1024 * 1024;
let vistaPrevia = null;

function abrirFoto() {
  const form = document.getElementById('form-foto');
  form.reset();
  form.querySelector('.mensaje-error').textContent = '';
  document.getElementById('foto-nombre').textContent = `${seleccionado.apellidos}, ${seleccionado.nombres}`;
  document.getElementById('foto-iniciales').textContent =
    (seleccionado.nombres.charAt(0) + seleccionado.apellidos.charAt(0)).toUpperCase();
  if (seleccionado.tieneFoto) {
    mostrarFoto(`/api/estudiantes/${seleccionado.idEstudiante}/foto?v=${Date.now()}`,
      'Foto actual', 'Cambiar foto');
  } else {
    mostrarFoto(null, 'Todavía no tiene foto', 'Elegir foto');
  }
  document.getElementById('foto-guardar').hidden = true;
  document.getElementById('foto-eliminar').hidden = !seleccionado.tieneFoto;
  document.getElementById('foto-cerrar').textContent = 'Cerrar';
  abrirModal('modal-foto');
}

function mostrarFoto(origen, estado, textoBoton) {
  const imagen = document.getElementById('foto-imagen');
  imagen.hidden = !origen;
  if (origen) imagen.src = origen; else imagen.removeAttribute('src');
  document.getElementById('foto-estado').textContent = estado;
  document.getElementById('foto-elegir').textContent = textoBoton;
}

function elegirFoto() {
  const form = document.getElementById('form-foto');
  const archivo = form.foto.files[0];
  const error = form.querySelector('.mensaje-error');
  error.textContent = '';
  if (!archivo) return;
  if (!['image/jpeg', 'image/png'].includes(archivo.type)) {
    error.textContent = 'La foto debe ser JPG o PNG';
    form.foto.value = '';
    return;
  }
  if (archivo.size > MAXIMO_FOTO) {
    error.textContent = 'La foto pesa más de 2 MB; elija una más liviana';
    form.foto.value = '';
    return;
  }
  liberarVistaPrevia();
  vistaPrevia = URL.createObjectURL(archivo);
  mostrarFoto(vistaPrevia, 'Vista previa: todavía no se guarda', 'Elegir otra');
  document.getElementById('foto-eliminar').hidden = true;
  const guardar = document.getElementById('foto-guardar');
  guardar.hidden = false;
  guardar.textContent = seleccionado.tieneFoto ? 'Reemplazar foto' : 'Guardar foto';
  document.getElementById('foto-cerrar').textContent = 'Cancelar';
}

function liberarVistaPrevia() {
  if (vistaPrevia) URL.revokeObjectURL(vistaPrevia);
  vistaPrevia = null;
}

async function eliminarFoto() {
  const nombre = `${seleccionado.nombres} ${seleccionado.apellidos}`;
  if (!(await confirmar(`¿Eliminar la foto de ${nombre}? Al escanear su QR ya no se mostrará la foto.`,
    { titulo: 'Eliminar foto', aceptar: 'Eliminar', peligro: true }))) return;
  try {
    await api(`/admin/estudiantes/${seleccionado.idEstudiante}/foto`, 'DELETE');
    cerrarModal('modal-foto');
    avisar('Foto eliminada', 'ok');
    await cargar();
  } catch (e) {
    document.querySelector('#form-foto .mensaje-error').textContent = e.message;
  }
}

async function subirFoto(evento) {
  evento.preventDefault();
  const form = evento.target;
  const archivo = form.foto.files[0];
  if (!archivo) {
    form.querySelector('.mensaje-error').textContent = 'Seleccione una imagen';
    return;
  }
  const datos = new FormData();
  datos.append('foto', archivo);
  try {
    await api(`/admin/estudiantes/${seleccionado.idEstudiante}/foto`, 'POST', datos);
    cerrarModal('modal-foto');
    avisar(seleccionado.tieneFoto ? 'Foto reemplazada' : 'Foto guardada', 'ok');
    await cargar();
  } catch (e) {
    form.querySelector('.mensaje-error').textContent = e.message;
  }
}

iniciar();
