/* ===========================================================
   Cambio de la propia contraseña
   API: PUT /api/auth/clave
   =========================================================== */

async function iniciar() {
  const usuario = await iniciarPagina('cuenta');
  document.getElementById('aviso-obligatorio').hidden = !usuario.debeCambiarClave;
  document.getElementById('formulario').addEventListener('submit', guardar);
}

async function guardar(evento) {
  evento.preventDefault();
  const datos = leerFormulario(evento.target);
  const error = document.getElementById('error');
  error.textContent = '';

  if (datos.claveNueva !== datos.repetir) {
    error.textContent = 'Las contraseñas nuevas no coinciden';
    return;
  }
  try {
    await api('/auth/clave', 'PUT', { claveActual: datos.claveActual, claveNueva: datos.claveNueva });
    avisar('Contraseña actualizada', 'ok');
    setTimeout(() => { window.location.href = 'panel.html'; }, 900);
  } catch (e) {
    error.textContent = e.message;
  }
}

iniciar();
