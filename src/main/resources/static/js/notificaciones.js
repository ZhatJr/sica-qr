/* ===========================================================
   V06 · Avisos por WhatsApp (ADMINISTRADOR y AUXILIAR)
   Cada aviso trae un enlace wa.me con el mensaje escrito; se envía desde el
   celular del colegio y luego se marca el resultado.
   API: GET /api/notificaciones · PUT /api/notificaciones/{id}/envio
        PUT /api/notificaciones/descartar
   =========================================================== */

let notificaciones = [];
let fallando = null;
const NOMBRE_TIPO = { PUNTUAL: 'Ingreso', TARDANZA: 'Tardanza', INASISTENCIA: 'Inasistencia', ALERTA: 'Alerta de asistencia' };

async function iniciar() {
  await iniciarPagina('notificaciones');
  document.getElementById('pestanas').addEventListener('click', cambiarPestana);
  ['estado', 'tipo'].forEach(id => document.getElementById(id).addEventListener('change', mostrarTabla));
  document.getElementById('buscar').addEventListener('input', mostrarTabla);
  document.getElementById('cola').addEventListener('click', accionAviso);
  document.getElementById('form-fallo').addEventListener('submit', marcarFallo);
  await mostrarModo();
  await cargar();
  // Con el envío automático, la lista se actualiza sola para ver salir los avisos
  if (modo && modo.automatico) setInterval(cargarSinMolestar, 10000);
}

/* Envío automático (Cloud API de Meta) o manual (desde el celular del colegio) */
let modo = null;
async function mostrarModo() {
  try {
    modo = await api('/notificaciones/envio');
  } catch (e) {
    return;
  }
  const aviso = document.getElementById('modo-envio');
  aviso.hidden = false;
  if (!modo.automatico) {
    aviso.className = 'modo-envio manual';
    aviso.innerHTML = '<strong>Envío manual.</strong> Cada aviso se envía desde el celular del colegio.';
    return;
  }
  aviso.className = 'modo-envio automatico';
  aviso.innerHTML = `<strong>Envío automático activo.</strong> Los avisos salen solos unos segundos después del registro${
    modo.avisaIngreso ? ', también los ingresos puntuales' : ''}.${
    modo.numeroDemo ? ` <span class="marca marca-alerta">Demostración: todos van al ${esc(modo.numeroDemo)}</span>` : ''}`;
  document.getElementById('pasos-envio').innerHTML = 'Aquí quedan los avisos que no salieron solos: los que Meta '
    + 'rechazó (<span class="muestra-fallida">borde rojo</span>, con el motivo) y los de días anteriores. '
    + 'Puede enviarlos a mano con «Abrir WhatsApp» o «Volver a intentar».'
    + (modo.numeroDemo ? ' En la demostración, las inasistencias del cierre y las alertas no salen solas.' : '');
}

/* Recarga periódica: no la hace mientras hay una ventana abierta */
async function cargarSinMolestar() {
  if (document.querySelector('dialog[open]') || document.hidden) return;
  await cargar();
}

function cambiarPestana(evento) {
  const boton = evento.target.closest('button[data-pestana]');
  if (!boton) return;
  document.querySelectorAll('#pestanas button').forEach(b => b.classList.toggle('activo', b === boton));
  document.querySelectorAll('[data-panel]').forEach(p => { p.hidden = p.dataset.panel !== boton.dataset.pestana; });
}

async function cargar() {
  try {
    notificaciones = await api('/notificaciones');
  } catch (error) {
    avisar(error.message, 'error');
    return;
  }
  const hoy = hoyIso();
  const contar = estado => notificaciones.filter(n => n.estado === estado).length;
  document.getElementById('pendientes').textContent = contar('PENDIENTE');
  document.getElementById('fallidas').textContent = contar('FALLIDA');
  document.getElementById('enviadas-hoy').textContent =
    notificaciones.filter(n => n.estado === 'ENVIADA' && n.enviadaEn && n.enviadaEn.startsWith(hoy)).length;
  document.getElementById('total').textContent = notificaciones.length;
  const porEnviar = contar('PENDIENTE') + contar('FALLIDA');
  document.getElementById('subtitulo').textContent = porEnviar
    ? `${porEnviar} apoderados por avisar` : 'No hay avisos por enviar';
  mostrarCola();
  mostrarTabla();
}

/* Primero los de hoy; los de días anteriores van aparte, porque un aviso viejo
   puede que ya no tenga sentido. En cada grupo, los pendientes del más antiguo al más
   reciente y luego los que fallaron (borde rojo). */
function mostrarCola() {
  const hoy = hoyIso();
  const orden = (a, b) => (a.estado === b.estado ? a.creadaEn.localeCompare(b.creadaEn) : a.estado === 'PENDIENTE' ? -1 : 1);
  const cola = notificaciones.filter(n => n.estado === 'PENDIENTE' || n.estado === 'FALLIDA');
  const deHoy = cola.filter(n => n.creadaEn.startsWith(hoy)).sort(orden);
  const anteriores = cola.filter(n => !n.creadaEn.startsWith(hoy)).sort(orden);

  const grupo = (titulo, lista, nota, descartar) => `
    <li class="cola-grupo">
      <div><strong>${titulo}</strong> · ${lista.length ? `${lista.length} por enviar` : 'al día'}
        ${nota ? `<span>${nota}</span>` : ''}</div>
      ${lista.length ? `<button class="boton-secundario boton-chico" data-descartar="${descartar}">Descartar estos</button>` : ''}
    </li>${lista.map(tarjetaAviso).join('')}`;

  document.getElementById('cola').innerHTML = !cola.length
    ? '<li class="vacio">No hay avisos por enviar.</li>'
    : grupo('De hoy', deHoy, '', 'hoy') + (anteriores.length
      ? grupo('De días anteriores', anteriores,
        'Revise si todavía vale la pena enviarlos; si ya se avisó de otra forma, márquelos como enviados o descártelos.',
        'anteriores')
      : '');
}

function tarjetaAviso(n) {
  const fallo = n.estado === 'FALLIDA';
  const motivoFallo = `${n.intentos > 1 ? `${n.intentos} intentos` : 'No se pudo'}: ${n.detalleError || 'sin detalle'}`;
  return `
    <li class="aviso ${n.estado}" data-id="${n.idNotificacion}">
      <div class="aviso-cabecera">
        <div><strong>${esc(n.estudiante)}</strong>
          <span class="marca ${n.tipo === 'ALERTA' ? 'marca-alerta' : ''}">${NOMBRE_TIPO[n.tipo] || esc(n.tipo)}</span>
          ${fallo ? `<span class="marca marca-alerta">${esc(motivoFallo)}</span>` : ''}</div>
        <small class="canal">${fmtFechaHora(n.creadaEn)}</small>
      </div>
      <p class="canal">Para ${esc(n.apoderado)} · ${esc(n.destino || 'sin celular registrado')}</p>
      <p class="mensaje-previo">${esc(n.mensaje)}</p>
      <div class="acciones-fila">
        ${n.enlace
          ? `<a class="boton-whatsapp" href="${esc(n.enlace)}" target="_blank" rel="noopener" data-accion="abrir">
              ${icono('mensaje')} ${fallo ? 'Volver a intentar' : 'Abrir WhatsApp'}</a>`
          : '<span class="marca marca-alerta">Celular no válido: se corrige en Estudiantes</span>'}
        <button class="boton-secundario boton-chico" data-accion="enviado">Se envió</button>
        <button class="boton-peligro boton-chico" data-accion="fallo">No se pudo</button>
      </div>
    </li>`;
}

/* Descarta (anula) de una vez los avisos de un grupo que no se van a enviar */
async function descartarGrupo(boton) {
  const hoy = hoyIso();
  const ayer = new Date();
  ayer.setDate(ayer.getDate() - 1);
  const deHoy = boton.dataset.descartar === 'hoy';
  const cantidad = notificaciones.filter(n => (n.estado === 'PENDIENTE' || n.estado === 'FALLIDA')
    && n.creadaEn.startsWith(hoy) === deHoy).length;
  const ok = await confirmar(`Se descartarán ${cantidad} avisos ${deHoy ? 'de hoy' : 'de días anteriores'} que aún no se envían. `
    + 'No se enviarán ni podrán reenviarse; en «Todos los avisos» quedarán como anulados.',
  { titulo: 'Descartar avisos', aceptar: 'Descartar', peligro: true });
  if (!ok) return;
  try {
    const respuesta = await api('/notificaciones/descartar', 'PUT',
      deHoy ? { desde: hoy, hasta: hoy } : { hasta: fechaLocalIso(ayer) });
    avisar(`${respuesta.descartados} avisos descartados`, 'ok');
    await cargar();
  } catch (e) {
    avisar(e.message, 'error');
  }
}

async function accionAviso(evento) {
  const descartar = evento.target.closest('[data-descartar]');
  if (descartar) {
    await descartarGrupo(descartar);
    return;
  }
  const elemento = evento.target.closest('[data-accion]');
  if (!elemento) return;
  const tarjeta = elemento.closest('.aviso');
  const aviso = notificaciones.find(n => n.idNotificacion === Number(tarjeta.dataset.id));

  if (elemento.dataset.accion === 'abrir') {
    tarjeta.classList.add('abierto');   // resalta los botones para marcar el resultado
  } else if (elemento.dataset.accion === 'enviado') {
    await registrar(aviso, { enviado: true });
  } else if (elemento.dataset.accion === 'fallo') {
    fallando = aviso;
    document.getElementById('form-fallo').reset();
    abrirModal('modal-fallo');
  }
}

async function marcarFallo(evento) {
  evento.preventDefault();
  const form = evento.target;
  try {
    await registrar(fallando, { enviado: false, detalle: form.detalle.value });
    cerrarModal('modal-fallo');
  } catch (e) {
    form.querySelector('.mensaje-error').textContent = e.message;
  }
}

async function registrar(aviso, datos) {
  try {
    await api(`/notificaciones/${aviso.idNotificacion}/envio`, 'PUT', datos);
    avisar(datos.enviado ? `Aviso a ${aviso.apoderado} marcado como enviado` : 'Aviso marcado como fallido', 'ok');
    await cargar();
  } catch (e) {
    avisar(e.message, 'error');
    throw e;
  }
}

function mostrarTabla() {
  const estado = document.getElementById('estado').value;
  const tipo = document.getElementById('tipo').value;
  const texto = document.getElementById('buscar').value.trim().toLowerCase();

  const lista = notificaciones.filter(n =>
    (!estado || n.estado === estado) &&
    (!tipo || n.tipo === tipo) &&
    (!texto || (n.estudiante + ' ' + n.apoderado).toLowerCase().includes(texto)));

  document.getElementById('filas').innerHTML = lista.length
    ? lista.map(n => `
        <tr>
          <td class="nw">${fmtFechaHora(n.creadaEn)}</td>
          <td>${esc(n.estudiante)}</td>
          <td class="nw">${NOMBRE_TIPO[n.tipo] || esc(n.tipo)}</td>
          <td>${esc(n.apoderado)}</td>
          <td class="canal">${esc(n.destino)}</td>
          <td>${chipEstado(n.estado)}${n.detalleError ? `<br><small class="canal">${esc(n.detalleError)}</small>` : ''}</td>
          <td class="canal">${n.enviadoPor ? `${esc(n.enviadoPor)}<br>${fmtFechaHora(n.enviadaEn || n.creadaEn)}`
            : n.enviadaEn ? `Automático<br>${fmtFechaHora(n.enviadaEn)}` : '—'}</td>
        </tr>`).join('')
    : filaVacia(7);
}

iniciar();
