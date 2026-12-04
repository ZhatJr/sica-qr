/* ===========================================================
   V15 · Monitoreo del sistema (ADMINISTRADOR, DIRECCION)
   API: GET  /api/admin/monitoreo
        POST /api/admin/monitoreo/prueba-log?nivel=INFO|WARN|ERROR (solo ADMINISTRADOR)
        GET/POST /api/admin/monitoreo/mantenimiento (solo ADMINISTRADOR)
   =========================================================== */

const SERIE = { a: '#008c7a', b: '#7b4fc9' };   // paleta validada (contraste y daltonismo)
const ESTADOS = {
  OPERATIVO: ['Operativo', 'Todos los indicadores dentro de la meta.'],
  DEGRADADO: ['Con alertas', 'Hay indicadores fuera de la meta: revise los marcados en ámbar.'],
  SIN_BASE_DE_DATOS: ['Sin base de datos', 'La base de datos no responde: el registro de ingreso no funciona.']
};
const graficos = {};
let temporizador = null;

async function iniciar() {
  const usuario = await iniciarPagina('monitoreo');
  const esAdministrador = usuario.rol === 'ADMINISTRADOR';
  document.getElementById('bloque-pruebas').hidden = !esAdministrador;
  document.getElementById('bloque-mantenimiento').hidden = !esAdministrador;
  if (esAdministrador) {
    document.getElementById('boton-mantenimiento').addEventListener('click', ejecutarMantenimiento);
    api('/admin/monitoreo/mantenimiento').then(pintarMantenimiento).catch(() => {});
  }
  document.querySelectorAll('[data-nivel]').forEach(b => b.addEventListener('click', () => pruebaLog(b)));
  document.getElementById('boton-actualizar').addEventListener('click', cargar);
  document.getElementById('auto').addEventListener('change', programar);
  await cargar();
  programar();
}

function programar() {
  clearInterval(temporizador);
  if (document.getElementById('auto').checked) {
    temporizador = setInterval(() => { if (!document.hidden) cargar(); }, 15000);
  }
}

async function cargar() {
  try {
    const estado = await api('/admin/monitoreo');
    pintarEstado(estado);
    pintarIndicadores(estado.indicadores);
    pintarGraficos(estado.historial.slice(-60));
    pintarTabla(estado.historial.slice(-15).reverse());
  } catch (e) {
    avisar(e.message, 'error');
  }
}

function pintarEstado(e) {
  const [texto, detalle] = ESTADOS[e.estadoGeneral] || [e.estadoGeneral, ''];
  const caja = document.getElementById('estado-sistema');
  caja.className = 'estado-sistema ' + e.estadoGeneral.toLowerCase();
  document.getElementById('estado-texto').textContent = texto;
  document.getElementById('estado-detalle').textContent =
    `${detalle} Versión ${e.version} · medido a las ${e.generadoEn.substring(11, 19)}`;
}

function pintarIndicadores(lista) {
  const grupos = { RENDIMIENTO: 'kpi-rendimiento', SALUD: 'kpi-salud', SERVICIO: 'kpi-servicio' };
  Object.entries(grupos).forEach(([categoria, id]) => {
    document.getElementById(id).innerHTML = lista.filter(i => i.categoria === categoria).map(i => `
      <div class="kpi ${i.estado.toLowerCase()}">
        <div class="kpi-cabecera"><span class="kpi-codigo">${esc(i.codigo)}</span>${chipKpi(i.estado)}</div>
        <span class="kpi-nombre">${esc(i.nombre)}</span>
        <strong class="kpi-valor">${esc(i.valor)}</strong>
        <small>Meta: ${esc(i.meta)}</small>
      </div>`).join('');
  });
}

function chipKpi(estado) {
  if (estado === 'OK') return '<span class="estado puntual">En meta</span>';
  if (estado === 'ALERTA') return '<span class="estado tardanza">Alerta</span>';
  return '<span class="marca">Informativo</span>';
}

/* ---------- Gráficos (una sola escala por gráfico) ---------- */

function horas(muestras) {
  return muestras.map(m => m.momento.substring(11, 16));
}

function linea(etiqueta, datos, color, extra = {}) {
  return {
    label: etiqueta, data: datos, borderColor: color, backgroundColor: color, borderWidth: 2,
    pointRadius: 0, pointHoverRadius: 5, pointHoverBorderColor: '#ffffff', pointHoverBorderWidth: 2,
    cubicInterpolationMode: 'monotone', ...extra
  };
}

function opciones(unidad, { leyenda = false, max = undefined } = {}) {
  return {
    maintainAspectRatio: false,
    animation: false,
    interaction: { mode: 'index', intersect: false },
    scales: {
      x: { grid: { display: false }, ticks: { maxRotation: 0, autoSkip: true, maxTicksLimit: 8 } },
      y: { beginAtZero: true, max, ticks: { callback: v => `${v}${unidad}` } }
    },
    plugins: {
      legend: { display: leyenda, position: 'top', align: 'end' },
      tooltip: { callbacks: { label: c => ` ${c.dataset.label}: ${c.raw}${unidad}` } }
    }
  };
}

function dibujar(id, datasets, etiquetas, opc) {
  if (graficos[id]) {
    graficos[id].data.labels = etiquetas;
    graficos[id].data.datasets.forEach((d, i) => { d.data = datasets[i].data; });
    graficos[id].update('none');
    return;
  }
  graficos[id] = new Chart(document.getElementById(id), { type: 'line', data: { labels: etiquetas, datasets }, options: opc });
}

function pintarGraficos(muestras) {
  const etiquetas = horas(muestras);
  dibujar('grafico-peticiones',
    [linea('Peticiones', muestras.map(m => m.peticiones), SERIE.a, { fill: true, backgroundColor: 'rgba(0, 140, 122, .10)' })],
    etiquetas, opciones(''));
  dibujar('grafico-respuesta',
    [linea('Media', muestras.map(m => Math.round(m.tiempoMedioMs)), SERIE.a),
     linea('Percentil 95', muestras.map(m => m.percentil95Ms), SERIE.b, { borderDash: [5, 4] })],
    etiquetas, opciones(' ms', { leyenda: true }));
  dibujar('grafico-recursos',
    [linea('CPU', muestras.map(m => m.cpu), SERIE.a),
     linea('Memoria', muestras.map(m => m.memoria), SERIE.b, { borderDash: [5, 4] })],
    etiquetas, opciones(' %', { leyenda: true, max: 100 }));
  dibujar('grafico-sesiones',
    [linea('Usuarios', muestras.map(m => m.sesiones), SERIE.a, { stepped: true, cubicInterpolationMode: 'default' })],
    etiquetas, { ...opciones(''), scales: { ...opciones('').scales, y: { beginAtZero: true, ticks: { precision: 0 } } } });
}

function pintarTabla(muestras) {
  document.getElementById('filas').innerHTML = muestras.length ? muestras.map(m => `<tr>
    <td class="nw">${m.momento.substring(11, 16)}</td>
    <td>${m.cpu} %</td><td>${m.memoria} %</td><td>${m.peticiones}</td><td>${m.errores}</td>
    <td>${Math.round(m.tiempoMedioMs)} ms</td><td>${m.percentil95Ms} ms</td><td>${m.sesiones}</td>
    <td>${m.bdDisponible ? `En línea · ${m.latenciaBdMs} ms` : '<span class="estado falta">Sin respuesta</span>'}</td></tr>`).join('')
    : filaVacia(9, 'La primera medición se toma un minuto después de iniciar el sistema.');
}

async function pruebaLog(boton) {
  boton.disabled = true;
  try {
    const r = await api(`/admin/monitoreo/prueba-log?nivel=${boton.dataset.nivel}`, 'POST');
    avisar(r.mensaje, 'ok');
    await cargar();
  } catch (e) {
    avisar(e.message, 'error');
  } finally {
    boton.disabled = false;
  }
}

/* ---------- Mantenimiento preventivo ---------- */

function pintarMantenimiento(r) {
  if (!r) return;
  document.getElementById('mantenimiento-ultimo').textContent =
    `Última ejecución (${r.origen === 'MANUAL' ? 'manual' : 'automática'}): ${fmtFechaHora(r.ejecutadoEn)} · ` +
    `${r.avisosAnulados} avisos antiguos anulados · estadísticas ${r.estadisticasActualizadas ? 'actualizadas' : 'sin actualizar'} · ` +
    `base de datos ${r.tamanoBaseDatos} · fotos: ${r.archivosFotos} (${r.mbFotos} MB) · documentos: ` +
    `${r.archivosJustificaciones} (${r.mbJustificaciones} MB) · logs: ${r.mbLogs} MB · ${r.duracionMs} ms`;
}

async function ejecutarMantenimiento() {
  const boton = document.getElementById('boton-mantenimiento');
  boton.disabled = true;
  boton.textContent = 'Ejecutando...';
  try {
    pintarMantenimiento(await api('/admin/monitoreo/mantenimiento', 'POST'));
    avisar('Mantenimiento completado', 'ok');
  } catch (e) {
    avisar(e.message, 'error');
  } finally {
    boton.disabled = false;
    boton.textContent = 'Ejecutar mantenimiento ahora';
  }
}

iniciar();
