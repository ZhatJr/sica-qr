/* ===========================================================
   V05 · Historial por alumno (todos los roles; el docente, solo de sus secciones)
   API: GET /api/asistencias/historial?documento=
   =========================================================== */

let registros = [];
let mesVisible = new Date();
let grafico = null;

async function iniciar() {
  await iniciarPagina('historial');
  const campo = document.getElementById('documento');
  document.getElementById('boton-buscar').addEventListener('click', buscar);
  campo.addEventListener('keydown', e => { if (e.key === 'Enter') buscar(); });
  document.getElementById('mes-anterior').addEventListener('click', () => moverMes(-1));
  document.getElementById('mes-siguiente').addEventListener('click', () => moverMes(1));

  // historial.html?documento=EST-2026-0001 (enlace desde la consulta de asistencia)
  const documento = new URLSearchParams(location.search).get('documento');
  if (documento) {
    campo.value = documento;
    buscar();
  } else {
    campo.focus();
  }
}

async function buscar() {
  const documento = document.getElementById('documento').value.trim();
  if (!documento) return;
  try {
    registros = await api('/asistencias/historial?documento=' + encodeURIComponent(documento));
  } catch (e) {
    document.getElementById('resultado').hidden = true;
    avisar(e.message, 'error');
    return;
  }
  if (!registros.length) {
    document.getElementById('resultado').hidden = true;
    avisar('El estudiante todavía no tiene registros este año');
    return;
  }
  document.getElementById('resultado').hidden = false;
  pintarFicha();
  const ultimo = registros[registros.length - 1].fecha.split('-').map(Number);
  mesVisible = new Date(ultimo[0], ultimo[1] - 1, 1);
  pintarCalendario();
  pintarGrafico();
  pintarTabla();
}

function pintarFicha() {
  const r = registros[0];
  const partes = r.estudiante.split(' ');
  document.getElementById('iniciales').textContent = (partes[0][0] + (partes[1] ? partes[1][0] : '')).toUpperCase();
  document.getElementById('nombre').textContent = r.estudiante;
  document.getElementById('datos').textContent = `${r.codigo} · ${r.seccion}`;

  const contar = (estado, justificado) => registros.filter(x => x.estado === estado &&
    (justificado === undefined || x.justificado === justificado)).length;
  const puntuales = contar('PUNTUAL');
  const tardanzas = contar('TARDANZA');
  const faltas = contar('INASISTENCIA');
  document.getElementById('puntuales').textContent = puntuales;
  document.getElementById('tardanzas').textContent = tardanzas;
  document.getElementById('faltas').textContent = faltas;
  document.getElementById('tardanzas-just').textContent = contar('TARDANZA', true) ? `${contar('TARDANZA', true)} justificadas` : '';
  document.getElementById('faltas-just').textContent = contar('INASISTENCIA', true) ? `${contar('INASISTENCIA', true)} justificadas` : '';
  document.getElementById('porcentaje').textContent =
    Math.round((puntuales + tardanzas) * 100 / registros.length) + '%';
}

function moverMes(paso) {
  mesVisible = new Date(mesVisible.getFullYear(), mesVisible.getMonth() + paso, 1);
  pintarCalendario();
  pintarTabla();
}

function pintarCalendario() {
  const anio = mesVisible.getFullYear();
  const mes = mesVisible.getMonth();
  document.getElementById('titulo-mes').textContent = `${MESES[mes]} ${anio}`;
  const cabecera = ['L', 'M', 'M', 'J', 'V', 'S', 'D'].map(d => `<div class="cab">${d}</div>`).join('');
  const vacios = (new Date(anio, mes, 1).getDay() + 6) % 7;
  const total = new Date(anio, mes + 1, 0).getDate();

  let celdas = '<div class="dia vacio"></div>'.repeat(vacios);
  for (let d = 1; d <= total; d++) {
    const iso = fechaLocalIso(new Date(anio, mes, d));
    const r = registros.find(x => x.fecha === iso);
    const clase = r ? `dia est-${r.estado}${r.justificado ? ' justificado' : ''}` : 'dia';
    const titulo = r ? `${TEXTO_ESTADO[r.estado] || r.estado}${r.hora ? ' · ' + r.hora : ''}${r.justificado ? ' · justificada' : ''}` : '';
    celdas += `<div class="${clase}" title="${esc(titulo)}"><strong>${d}</strong></div>`;
  }
  document.getElementById('calendario').innerHTML = cabecera + celdas;
}

function pintarGrafico() {
  const meses = [...new Set(registros.map(r => r.fecha.substring(0, 7)))];
  const serie = estado => meses.map(m => registros.filter(r => r.fecha.startsWith(m) && r.estado === estado).length);
  const datos = {
    labels: meses.map(m => MESES[Number(m.substring(5)) - 1].substring(0, 3)),
    datasets: [
      { label: 'Puntual', data: serie('PUNTUAL'), backgroundColor: COLOR.puntual, ...ESTILO_BARRA },
      { label: 'Tardanza', data: serie('TARDANZA'), backgroundColor: COLOR.tardanza, ...ESTILO_BARRA },
      { label: 'Inasistencia', data: serie('INASISTENCIA'), backgroundColor: COLOR.falta, ...ESTILO_BARRA }
    ]
  };
  if (grafico) grafico.destroy();
  grafico = new Chart(document.getElementById('grafico-meses'), {
    type: 'bar',
    data: datos,
    options: {
      maintainAspectRatio: false,
      scales: { x: { stacked: true, grid: { display: false } }, y: { stacked: true, beginAtZero: true, ticks: { precision: 0 } } },
      interaction: { mode: 'index', intersect: false },
      plugins: { legend: { position: 'bottom' } }
    }
  });
}

/* Registros del mes que se ve en el calendario */
function pintarTabla() {
  const mes = fechaLocalIso(mesVisible).substring(0, 7);
  const delMes = registros.filter(r => r.fecha.startsWith(mes)).reverse();
  document.getElementById('titulo-tabla').textContent = `Registros de ${MESES[mesVisible.getMonth()]}`;
  document.getElementById('filas').innerHTML = !delMes.length ? filaVacia(4, 'Sin registros en el mes.') : delMes.map(r => `<tr>
    <td class="nw">${fmtFechaLarga(r.fecha)}</td>
    <td>${r.estado === 'INASISTENCIA' ? '—' : esc(r.hora)}</td>
    <td>${chipAsistencia(r)}</td>
    <td class="canal">${esc(r.metodo)}</td></tr>`).join('');
}

iniciar();
