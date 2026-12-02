/* ===========================================================
   V09 · Usuarios (ADMINISTRADOR)
   API: GET/POST /api/admin/usuarios · PUT /api/admin/usuarios/{id}
        PUT /api/admin/usuarios/{id}/estado · PUT /api/admin/usuarios/{id}/clave
   Las cuentas no se eliminan: se desactivan, para conservar el historial.
   =========================================================== */

let usuarios = [];
let editando = null;

async function iniciar() {
  await iniciarPagina('usuarios');
  document.getElementById('boton-nuevo').addEventListener('click', () => abrirFormulario(null));
  document.getElementById('form-usuario').addEventListener('submit', guardar);
  document.getElementById('buscar').addEventListener('input', pintar);
  document.getElementById('filtro-rol').addEventListener('change', pintar);
  document.getElementById('filas').addEventListener('click', accionFila);
  await cargar();
}

async function cargar() {
  try {
    usuarios = await api('/admin/usuarios');
    pintar();
  } catch (e) {
    avisar(e.message, 'error');
  }
}

function pintar() {
  const texto = document.getElementById('buscar').value.trim().toLowerCase();
  const rol = document.getElementById('filtro-rol').value;
  const lista = usuarios.filter(u =>
    (!rol || u.rol === rol) &&
    (!texto || `${u.nombres} ${u.apellidos} ${u.nombreUsuario}`.toLowerCase().includes(texto)));

  document.getElementById('subtitulo').textContent =
    `${usuarios.filter(u => u.activo).length} cuentas activas de ${usuarios.length}`;

  document.getElementById('filas').innerHTML = lista.length ? lista.map(u => `
    <tr class="${u.activo ? '' : 'inactivo'}">
      <td>${esc(u.apellidos)}, ${esc(u.nombres)}<br><small class="canal">${esc(u.correo)}</small></td>
      <td>${esc(u.nombreUsuario)}</td>
      <td>${esc(NOMBRE_ROL[u.rol] || u.rol)}</td>
      <td>${u.activo ? chipEstado('ACTIVA') : chipEstado('REVOCADA', 'inactiva')}
          ${u.bloqueado ? '<span class="marca marca-alerta">bloqueada</span>' : ''}
          ${u.debeCambiarClave ? '<span class="marca">clave temporal</span>' : ''}</td>
      <td class="nw">${u.ultimoAcceso ? fmtFechaHora(u.ultimoAcceso) : 'Nunca'}</td>
      <td><div class="acciones-fila">
        <button class="boton-secundario boton-chico" data-accion="editar" data-id="${u.idUsuario}">Editar</button>
        <button class="boton-secundario boton-chico" data-accion="clave" data-id="${u.idUsuario}">${u.bloqueado ? 'Desbloquear' : 'Restablecer clave'}</button>
        <button class="boton-${u.activo ? 'peligro' : 'secundario'} boton-chico" data-accion="estado" data-id="${u.idUsuario}">${u.activo ? 'Desactivar' : 'Activar'}</button>
      </div></td>
    </tr>`).join('') : filaVacia(6, 'No hay cuentas que coincidan.');
}

function abrirFormulario(usuario) {
  editando = usuario;
  const form = document.getElementById('form-usuario');
  form.reset();
  document.getElementById('titulo-modal').textContent = usuario ? 'Editar cuenta' : 'Nueva cuenta';
  form.nombreUsuario.disabled = !!usuario;
  if (usuario) {
    form.nombres.value = usuario.nombres;
    form.apellidos.value = usuario.apellidos;
    form.nombreUsuario.value = usuario.nombreUsuario;
    form.correo.value = usuario.correo;
    form.rol.value = usuario.rol;
  }
  abrirModal('modal-usuario');
}

async function guardar(evento) {
  evento.preventDefault();
  const form = evento.target;
  const datos = leerFormulario(form);
  if (editando) datos.nombreUsuario = editando.nombreUsuario;
  try {
    if (editando) {
      await api('/admin/usuarios/' + editando.idUsuario, 'PUT', datos);
      avisar('Cuenta actualizada', 'ok');
      cerrarModal('modal-usuario');
    } else {
      const clave = await api('/admin/usuarios', 'POST', datos);
      cerrarModal('modal-usuario');
      mostrarClave(clave);
    }
    await cargar();
  } catch (e) {
    form.querySelector('.mensaje-error').textContent = e.message;
  }
}

function mostrarClave(clave) {
  document.getElementById('clave-usuario').textContent = clave.nombreUsuario;
  document.getElementById('clave-texto').textContent = clave.clave;
  abrirModal('modal-clave');
}

async function accionFila(evento) {
  const boton = evento.target.closest('button[data-accion]');
  if (!boton) return;
  const usuario = usuarios.find(u => u.idUsuario === Number(boton.dataset.id));
  try {
    if (boton.dataset.accion === 'editar') {
      abrirFormulario(usuario);
    } else if (boton.dataset.accion === 'clave') {
      mostrarClave(await api(`/admin/usuarios/${usuario.idUsuario}/clave`, 'PUT'));
      await cargar();
    } else if (boton.dataset.accion === 'estado') {
      await api(`/admin/usuarios/${usuario.idUsuario}/estado?activo=${!usuario.activo}`, 'PUT');
      avisar(usuario.activo ? 'Cuenta desactivada' : 'Cuenta activada', 'ok');
      await cargar();
    }
  } catch (e) {
    avisar(e.message, 'error');
  }
}

iniciar();
