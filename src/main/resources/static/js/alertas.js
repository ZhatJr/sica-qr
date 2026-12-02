/* ===========================================================
   V08 · Alertas de acumulación y su seguimiento (DOCENTE y DIRECCION)
   El docente ve solo las alertas de sus secciones.
   API: GET /api/alertas · PUT /api/alertas/{id}/seguimiento
   =========================================================== */

let alertas = [];
let elegida = null;
const TEXTO_NIVEL = { CRITICA: 'Crítica', PREVENTIVA: 'Preventiva', INFORMATIVA: 'Informativa' };

async function iniciar() {
  await iniciarPagina('alertas');
  document.getElementById('mes').value = hoyIso().substring(0, 7);
  ['mes', 'nivel', 'estado'].forEach(id => document.getElementById(id).addEventListener('change', mostrarTabla));
  document.getElementById('filas').addEventListener('click', abrirSeguimiento);
  document.getElementById('form-seguimiento').addEventListener('submit', guardarSeguimiento);
  await cargar();
}

async function cargar() {
  try {
    alertas = await api('/alertas');
    mostrarTabla();
  } catch (error) {
    avisar(error.message, 'error');
  }
}

function mostrarTabla() {
  const mes = document.getElementById('mes').value;
  const nivel = document.getElementById('nivel').value;
  const estado = document.getElementById('estado').value;
  const delMes = alertas.filter(a => !mes || (a.mes && a.mes.startsWith(mes)));
  const lista = delMes.filter(a => (!nivel || a.nivel === nivel) && (!estado || a.estado === estado));

  document.getElementById('total').textContent = delMes.length;
  document.getElementById('criticas').textContent = delMes.filter(a => a.nivel === 'CRITICA').length;
  document.getElementById('preventivas').textContent = delMes.filter(a => a.nivel === 'PREVENTIVA').length;
  document.getElementById('pendientes').textContent = delMes.filter(a => a.estado !== 'ATENDIDA').length;

  document.getElementById('filas').innerHTML = lista.length
    ? lista.map(a => `
        <tr>
          <td>${esc(a.estudiante)}<br><small class="canal">${fmtFechaHora(a.generadaEn)}</small></td>
          <td class="nw">${esc(a.seccion)}</td>
          <td>${a.cantidad} ${a.tipo === 'TARDANZAS' ? 'tardanzas' : 'inasistencias'} en el mes</td>
          <td><span class="nivel ${esc(a.nivel)}">${TEXTO_NIVEL[a.nivel] || esc(a.nivel)}</span></td>
          <td>${chipEstado(a.estado)}</td>
          <td class="canal">${a.observacion ? `${esc(a.observacion)}<br>${esc(a.atendidaPor || '')}` : '—'}</td>
          <td>${a.estado !== 'ATENDIDA'
              ? `<button class="boton-secundario boton-chico" data-id="${a.idAlerta}">Atender</button>` : ''}</td>
        </tr>`).join('')
    : filaVacia(7, 'No hay alertas para los filtros seleccionados.');
}

function abrirSeguimiento(evento) {
  const boton = evento.target.closest('button[data-id]');
  if (!boton) return;
  elegida = alertas.find(a => a.idAlerta === Number(boton.dataset.id));
  const form = document.getElementById('form-seguimiento');
  form.reset();
  form.observacion.value = elegida.observacion || '';
  if (elegida.estado === 'EN_ATENCION') form.estado.value = 'ATENDIDA';
  document.getElementById('seguimiento-alumno').innerHTML =
    `<strong>${esc(elegida.estudiante)}</strong> · ${esc(elegida.seccion)} · ${elegida.cantidad}
     ${elegida.tipo === 'TARDANZAS' ? 'tardanzas' : 'inasistencias'} · nivel ${TEXTO_NIVEL[elegida.nivel].toLowerCase()}`;
  abrirModal('modal-seguimiento');
}

async function guardarSeguimiento(evento) {
  evento.preventDefault();
  const form = evento.target;
  try {
    await api(`/alertas/${elegida.idAlerta}/seguimiento`, 'PUT', leerFormulario(form));
    cerrarModal('modal-seguimiento');
    avisar('Seguimiento guardado', 'ok');
    await cargar();
  } catch (e) {
    form.querySelector('.mensaje-error').textContent = e.message;
  }
}

iniciar();
