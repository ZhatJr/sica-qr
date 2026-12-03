/* ===========================================================
   V02 · Panel principal
   Indicadores y gráficos del día, tendencia del mes, asistencia por sección,
   estudiantes en riesgo y accesos directos según el rol.
   API: GET /api/panel/resumen · /api/panel/tendencia · /api/panel/secciones · /api/alertas
   =========================================================== */

const campoFecha = document.getElementById('fecha');
const graficos = {};

/* Accesos directos por rol; "contar" agrega el dato pendiente de cada módulo */
const ATAJOS = [
  { pagina: 'registro', icono: 'qr', titulo: 'Registro de ingreso', texto: 'Escanear credenciales QR o registrar por DNI', roles: ['AUXILIAR'] },
  { pagina: 'notificaciones', icono: 'mensaje', titulo: 'Avisos por WhatsApp', roles: ['ADMINISTRADOR', 'AUXILIAR'],
    contar: async () => {
      const lista = await api('/notificaciones?estado=PENDIENTE');
      return lista.length ? `${lista.length} avisos por enviar a los apoderados` : 'No hay avisos pendientes';
    } },
  { pagina: 'consulta', icono: 'tabla', titulo: 'Consulta de asistencia', texto: 'Buscar por sección y fechas, y descargar en Excel', roles: TODOS },
  { pagina: 'historial', icono: 'reloj', titulo: 'Historial por alumno', texto: 'Asistencia del año de un estudiante', roles: TODOS },
  { pagina: 'justificaciones', icono: 'documento', titulo: 'Justificaciones', roles: ['ADMINISTRADOR', 'DIRECCION'],
    contar: async () => {
      const [faltas, lista] = await Promise.all([api('/justificaciones/por-justificar'), api('/justificaciones')]);
      const pendientes = lista.filter(j => j.estado === 'PENDIENTE').length;
      return `${faltas.length} por justificar · ${pendientes} por revisar`;
    } },
  { pagina: 'justificaciones', icono: 'documento', titulo: 'Justificaciones', roles: ['AUXILIAR'],
    contar: async () => {
      const faltas = await api('/justificaciones/por-justificar');
      return faltas.length ? `${faltas.length} tardanzas e inasistencias por justificar` : 'Nada por justificar';
    } },
  { pagina: 'justificaciones', icono: 'documento', titulo: 'Justificaciones', roles: ['DOCENTE'],
    contar: async () => {
      const pendientes = (await api('/justificaciones')).filter(j => j.estado === 'PENDIENTE').length;
      return pendientes ? `${pendientes} por revisar` : 'No hay justificaciones por revisar';
    } },
  { pagina: 'alertas', icono: 'alerta', titulo: 'Alertas', roles: ['DOCENTE', 'DIRECCION'],
    contar: async () => {
      const lista = await api('/alertas');
      const abiertas = lista.filter(a => a.estado !== 'ATENDIDA').length;
      return abiertas ? `${abiertas} alertas por atender` : 'No hay alertas por atender';
    } },
  { pagina: 'estudiantes', icono: 'estudiante', titulo: 'Estudiantes', texto: 'Matrícula, apoderados y fotos', roles: ['ADMINISTRADOR'] },
  { pagina: 'credenciales', icono: 'tarjeta', titulo: 'Credenciales QR', roles: ['ADMINISTRADOR'],
    contar: async () => {
      const estudiantes = await api('/estudiantes');
      const sinCredencial = estudiantes.filter(e => !e.token).length;
      return sinCredencial ? `${sinCredencial} estudiantes sin credencial activa` : 'Todos tienen credencial activa';
    } },
  { pagina: 'configuracion', icono: 'ajustes', titulo: 'Horario y calendario', texto: 'Hora de entrada, tolerancia y feriados', roles: ['ADMINISTRADOR'] }
];

async function iniciar() {
  const usuario = await iniciarPagina('panel');

  campoFecha.value = hoyIso();
  campoFecha.max = hoyIso();
  campoFecha.addEventListener('change', cargarDia);
  document.getElementById('boton-hoy').addEventListener('click', () => {
    campoFecha.value = hoyIso();
    cargarDia();
  });

  mostrarAtajos(usuario.rol);
  await Promise.all([cargarDia(), cargarTendencia(), cargarRiesgo(usuario.rol)]);
}

/* ---------- Indicadores del día ---------- */

async function cargarDia() {
  const fecha = campoFecha.value || hoyIso();
  try {
    const [r, secciones] = await Promise.all([
      api('/panel/resumen?fecha=' + fecha),
      api('/panel/secciones?fecha=' + fecha)
    ]);
    pintarResumen(r, fecha);
    pintarAnillo(r);
    pintarSecciones(secciones);
  } catch (error) {
    avisar(error.message, 'error');
  }
}

const pct = (parte, total) => total ? Math.round(parte * 100 / total) : 0;

function pintarResumen(r, fecha) {
  const valores = { puntuales: r.puntuales, tardanzas: r.tardanzas, faltas: r.inasistencias, 'sin-registro': r.sinRegistro };
  Object.entries(valores).forEach(([id, valor]) => {
    document.getElementById(id).textContent = valor;
    document.getElementById(id + '-pct').textContent = r.matriculados ? `${pct(valor, r.matriculados)} % del total` : '';
  });
  document.getElementById('subtitulo').textContent =
    `${fmtFechaLarga(fecha)} · ${r.matriculados} estudiantes matriculados`;
  document.getElementById('lead-dia').textContent = r.sinRegistro && fecha === hoyIso()
    ? `Faltan ${r.sinRegistro} estudiantes por registrar.` : `${r.matriculados} estudiantes matriculados.`;
}

function pintarAnillo(r) {
  const asistieron = r.puntuales + r.tardanzas;
  document.getElementById('porcentaje').textContent = r.matriculados ? pct(asistieron, r.matriculados) + ' %' : '–';
  const datos = [r.puntuales, r.tardanzas, r.inasistencias, r.sinRegistro];

  if (graficos.dia) {
    graficos.dia.data.datasets[0].data = datos;
    graficos.dia.update();
    return;
  }
  graficos.dia = new Chart(document.getElementById('grafico-dia'), {
    type: 'doughnut',
    data: {
      labels: ['Puntual', 'Tardanza', 'Inasistencia', 'Sin registrar'],
      datasets: [{
        data: datos,
        backgroundColor: [COLOR.puntual, COLOR.tardanza, COLOR.falta, COLOR.suave],
        borderColor: '#ffffff', borderWidth: 2, hoverOffset: 4
      }]
    },
    options: {
      maintainAspectRatio: false,
      cutout: '72%',
      plugins: {
        legend: { display: false },
        tooltip: { callbacks: { label: c => ` ${c.label}: ${c.raw} (${pct(c.raw, r.matriculados)} %)` } }
      }
    }
  });
}

/* ---------- Tendencia ---------- */

async function cargarTendencia() {
  let puntos;
  try {
    puntos = await api('/panel/tendencia?dias=30');
  } catch (error) {
    return;
  }
  const etiquetas = puntos.map(p => {
    const [, m, d] = p.fecha.split('-').map(Number);
    return `${d} ${MESES[m - 1].substring(0, 3)}`;
  });
  graficos.tendencia = new Chart(document.getElementById('grafico-tendencia'), {
    type: 'line',
    data: {
      labels: etiquetas,
      datasets: [{
        label: 'Asistencia',
        data: puntos.map(p => p.porcentajeAsistencia),
        borderColor: COLOR.marca, backgroundColor: 'rgba(10, 108, 98, .10)', fill: true,
        borderWidth: 2, cubicInterpolationMode: 'monotone', pointRadius: 0, pointHoverRadius: 5,
        pointHoverBorderColor: '#ffffff', pointHoverBorderWidth: 2, pointBackgroundColor: COLOR.marca
      }]
    },
    options: {
      maintainAspectRatio: false,
      interaction: { mode: 'index', intersect: false },
      scales: {
        x: { grid: { display: false }, ticks: { maxRotation: 0, autoSkip: true, maxTicksLimit: 8 } },
        y: { suggestedMin: 60, max: 100, ticks: { callback: v => v + ' %', stepSize: 10 } }
      },
      plugins: {
        legend: { display: false },
        tooltip: {
          callbacks: {
            label: c => {
              const p = puntos[c.dataIndex];
              return [` Asistencia: ${String(p.porcentajeAsistencia).replace('.', ',')} %`,
                      ` ${p.puntuales} puntuales · ${p.tardanzas} tardanzas · ${p.inasistencias} inasistencias`];
            }
          }
        }
      }
    }
  });
}

/* ---------- Asistencia por sección ---------- */

const SECCIONES_INICIALES = 10;
let seccionesDia = [];
let verTodas = false;

/* Cada barra es el 100 % de la sección, así se comparan secciones de distinto tamaño */
function pintarSecciones(secciones) {
  seccionesDia = secciones;
  const boton = document.getElementById('boton-todas');
  if (!boton.dataset.listo) {
    boton.dataset.listo = '1';
    boton.addEventListener('click', () => { verTodas = !verTodas; pintarSecciones(seccionesDia); });
  }
  const lista = verTodas ? secciones : secciones.slice(0, SECCIONES_INICIALES);
  boton.hidden = secciones.length <= SECCIONES_INICIALES;
  boton.textContent = verTodas ? 'Ver solo las de menor asistencia' : `Ver las ${secciones.length} secciones`;
  document.getElementById('lead-secciones').textContent = secciones.length > SECCIONES_INICIALES && !verTodas
    ? `Las ${SECCIONES_INICIALES} secciones con menor asistencia del día.` : 'Secciones con menor asistencia primero.';

  // Alto según la cantidad de secciones, para que cada barra tenga su espacio
  document.getElementById('lienzo-secciones').style.height = Math.max(160, lista.length * 28 + 70) + 'px';
  const serie = (texto, campo, color) => ({
    label: texto, data: lista.map(s => s.matriculados ? s[campo] * 100 / s.matriculados : 0), cantidades: lista.map(s => s[campo]),
    backgroundColor: color, maxBarThickness: 18, borderRadius: 4, borderColor: '#ffffff', borderWidth: { right: 2 }
  });
  const datos = {
    labels: lista.map(s => s.seccion),
    datasets: [
      serie('Puntual', 'puntuales', COLOR.puntual),
      serie('Tardanza', 'tardanzas', COLOR.tardanza),
      serie('Inasistencia', 'inasistencias', COLOR.falta),
      serie('Sin registrar', 'sinRegistro', COLOR.suave)
    ]
  };
  if (graficos.secciones) {
    graficos.secciones.data = datos;
    graficos.secciones.update();
    return;
  }
  graficos.secciones = new Chart(document.getElementById('grafico-secciones'), {
    type: 'bar',
    data: datos,
    options: {
      indexAxis: 'y',
      maintainAspectRatio: false,
      interaction: { mode: 'index', intersect: false, axis: 'y' },
      scales: {
        x: { stacked: true, min: 0, max: 100, ticks: { callback: v => v + ' %', stepSize: 25 } },
        y: { stacked: true, grid: { display: false } }
      },
      plugins: {
        legend: { position: 'bottom' },
        tooltip: {
          callbacks: {
            label: c => ` ${c.dataset.label}: ${c.dataset.cantidades[c.dataIndex]} (${Math.round(c.raw)} %)`,
            footer: items => {
              const fila = seccionesDia.find(x => x.seccion === items[0].label);
              return fila ? `Asistencia: ${String(fila.porcentajeAsistencia).replace('.', ',')} % de ${fila.matriculados}` : '';
            }
          }
        }
      }
    }
  });
}

/* ---------- Estudiantes en riesgo (alertas sin atender) ---------- */

async function cargarRiesgo(rol) {
  const lista = document.getElementById('riesgo');
  if (!['DOCENTE', 'DIRECCION'].includes(rol)) {
    // El administrador y el auxiliar ven los avisos de WhatsApp en lugar de las alertas
    document.getElementById('titulo-riesgo').textContent = 'Avisos por enviar';
    try {
      const avisos = await api('/notificaciones?estado=PENDIENTE');
      document.getElementById('lead-riesgo').textContent = avisos.length
        ? `${avisos.length} apoderados por avisar por WhatsApp.` : 'No hay avisos pendientes.';
      lista.innerHTML = avisos.slice(0, 6).map(n => `<li>
        <span>${esc(n.estudiante)}</span><span class="marca">${esc(TIPO_AVISO[n.tipo] || n.tipo)}</span>
        <small>Apoderado: ${esc(n.apoderado)} · ${fmtFechaHora(n.creadaEn)}</small></li>`).join('') +
        (avisos.length ? '<li><a href="notificaciones.html">Ir a los avisos</a></li>' : '');
    } catch (e) {
      lista.innerHTML = '';
    }
    return;
  }
  try {
    const alertas = (await api('/alertas')).filter(a => a.estado !== 'ATENDIDA');
    const orden = { CRITICA: 0, PREVENTIVA: 1, INFORMATIVA: 2 };
    alertas.sort((a, b) => orden[a.nivel] - orden[b.nivel]);
    document.getElementById('lead-riesgo').textContent = alertas.length
      ? `${alertas.length} alertas sin atender en sus secciones.` : 'No hay alertas por atender.';
    lista.innerHTML = alertas.slice(0, 6).map(a => `<li>
      <span>${esc(a.estudiante)}</span><span class="nivel ${a.nivel}">${TEXTO_NIVEL[a.nivel] || esc(a.nivel)}</span>
      <small>${esc(a.seccion)} · ${a.cantidad} ${a.tipo === 'TARDANZAS' ? 'tardanzas' : 'inasistencias'} en el mes</small></li>`).join('') +
      (alertas.length ? '<li><a href="alertas.html">Ver todas las alertas</a></li>' : '');
  } catch (e) {
    lista.innerHTML = '';
  }
}

const TIPO_AVISO = { PUNTUAL: 'Ingreso', TARDANZA: 'Tardanza', INASISTENCIA: 'Inasistencia', ALERTA: 'Alerta' };
const TEXTO_NIVEL = { CRITICA: 'Crítica', PREVENTIVA: 'Preventiva', INFORMATIVA: 'Informativa' };

/* ---------- Accesos directos ---------- */

function mostrarAtajos(rol) {
  const visibles = ATAJOS.filter(a => a.roles.includes(rol));
  document.getElementById('atajos').innerHTML = visibles.map(a => `
    <a class="atajo" href="${a.pagina}.html">
      <div class="ico">${icono(a.icono)}</div>
      <strong>${a.titulo}</strong>
      <small id="atajo-${a.pagina}">${a.texto || 'Cargando...'}</small>
    </a>`).join('');

  visibles.filter(a => a.contar).forEach(async a => {
    try {
      document.getElementById('atajo-' + a.pagina).textContent = await a.contar();
    } catch (e) {
      document.getElementById('atajo-' + a.pagina).textContent = '';
    }
  });
}

iniciar();
