/* ===========================================================
   V12 · Horario y calendario (ADMINISTRADOR)
   API: GET/PUT /api/admin/configuracion · PUT /api/admin/configuracion/{nivel}/quitar
        GET /api/admin/calendario?anio&mes · PUT /api/admin/calendario/{fecha}
        POST /api/asistencias/cierre?fecha=
   =========================================================== */

const NIVELES = { INICIAL: 'Inicial', PRIMARIA: 'Primaria', SECUNDARIA: 'Secundaria' };

const CAMPOS = [
  { nombre: 'horaEntrada', texto: 'Hora de entrada', tipo: 'time' },
  { nombre: 'toleranciaMinutos', texto: 'Tolerancia (minutos)', tipo: 'number', ayuda: 'Hasta entrada + tolerancia es puntual' },
  { nombre: 'horaCorte', texto: 'Hora de corte', tipo: 'time', ayuda: 'Desde esta hora es inasistencia' },
  { nombre: 'umbralTardanzas', texto: 'Tardanzas al mes para alerta', tipo: 'number' },
  { nombre: 'umbralInasistencias', texto: 'Inasistencias al mes para alerta', tipo: 'number' },
  { nombre: 'plazoJustificacionDias', texto: 'Plazo para justificar (días)', tipo: 'number' },
  { nombre: 'desfaseRelojMinutos', texto: 'Diferencia de hora tolerada (min)', tipo: 'number', ayuda: 'Entre el celular y el servidor' }
];

let configuraciones = [];
let mesVisible = new Date();
let diasMes = [];
let diaElegido = null;

async function iniciar() {
  await iniciarPagina('configuracion');
  document.getElementById('pestanas').addEventListener('click', cambiarPestana);
  document.getElementById('mes-anterior').addEventListener('click', () => moverMes(-1));
  document.getElementById('mes-siguiente').addEventListener('click', () => moverMes(1));
  document.getElementById('calendario').addEventListener('click', elegirDia);
  document.getElementById('form-dia').addEventListener('submit', guardarDia);
  document.getElementById('form-cierre').addEventListener('submit', cerrarDia);
  document.getElementById('form-cierre').fecha.value = hoyIso();
  document.getElementById('niveles').addEventListener('click', accionNivel);
  document.getElementById('niveles').addEventListener('submit', guardarConfiguracion);
  document.getElementById('form-general').addEventListener('submit', guardarConfiguracion);
  await cargarConfiguracion();
}

function cambiarPestana(evento) {
  const boton = evento.target.closest('button[data-pestana]');
  if (!boton) return;
  document.querySelectorAll('#pestanas button').forEach(b => b.classList.toggle('activo', b === boton));
  document.querySelectorAll('[data-panel]').forEach(p => { p.hidden = p.dataset.panel !== boton.dataset.pestana; });
  if (boton.dataset.pestana === 'calendario' && !diasMes.length) cargarCalendario();
}

/* ---------- Horario por nivel ---------- */

async function cargarConfiguracion() {
  try {
    configuraciones = await api('/admin/configuracion');
    pintarConfiguracion();
  } catch (e) {
    avisar(e.message, 'error');
  }
}

function camposHtml(c) {
  return CAMPOS.map(campo => {
    let valor = c ? c[campo.nombre] : '';
    if (campo.tipo === 'time' && valor) valor = String(valor).substring(0, 5);
    return `<div><label>${campo.texto}
      <input type="${campo.tipo}" name="${campo.nombre}" value="${esc(valor ?? '')}" ${campo.tipo === 'number' ? 'min="0" max="120"' : ''} required>
      ${campo.ayuda ? `<span class="ayuda">${campo.ayuda}</span>` : ''}</label></div>`;
  }).join('') + `<div class="completo pie-formulario">
      <p class="mensaje-error"></p><button class="boton-principal" type="submit">Guardar</button></div>`;
}

function pintarConfiguracion() {
  const general = configuraciones.find(c => !c.nivelEducativo);
  const formGeneral = document.getElementById('form-general');
  formGeneral.innerHTML = camposHtml(general);
  formGeneral.dataset.nivel = '';

  document.getElementById('niveles').innerHTML = Object.entries(NIVELES).map(([clave, nombre]) => {
    const propia = configuraciones.find(c => c.nivelEducativo === clave);
    if (!propia) {
      return `<div class="bloque bloque-nivel">
        <div><h2>${nombre}</h2>
          <p class="leyenda">Usa el horario general${general ? `: entrada ${String(general.horaEntrada).substring(0, 5)},
            corte ${String(general.horaCorte).substring(0, 5)}` : ''}.</p></div>
        <button class="boton-secundario" data-propio="${clave}">Definir horario propio</button>
      </div>`;
    }
    return `<div class="bloque">
      <div class="barra-herramientas"><h2>${nombre}</h2><span class="marca">horario propio</span><span class="espacio"></span>
        <button class="boton-secundario boton-chico" data-quitar="${clave}">Usar el horario general</button></div>
      <form class="formulario tres" data-nivel="${clave}" novalidate>${camposHtml(propia)}</form>
    </div>`;
  }).join('');
}

function accionNivel(evento) {
  const propio = evento.target.closest('[data-propio]');
  const quitar = evento.target.closest('[data-quitar]');
  if (propio) {
    // Se parte del horario general; queda guardado al presionar Guardar
    const tarjeta = propio.closest('.bloque');
    const general = configuraciones.find(c => !c.nivelEducativo);
    tarjeta.classList.remove('bloque-nivel');
    tarjeta.innerHTML = `<h2>${NIVELES[propio.dataset.propio]}</h2>
      <form class="formulario tres" data-nivel="${propio.dataset.propio}" novalidate>${camposHtml(general)}</form>`;
  } else if (quitar) {
    quitarNivel(quitar.dataset.quitar);
  }
}

async function guardarConfiguracion(evento) {
  evento.preventDefault();
  const form = evento.target;
  const datos = leerFormulario(form);
  CAMPOS.filter(c => c.tipo === 'number').forEach(c => { datos[c.nombre] = datos[c.nombre] === '' ? null : Number(datos[c.nombre]); });
  datos.nivelEducativo = form.dataset.nivel || null;
  try {
    await api('/admin/configuracion', 'PUT', datos);
    avisar(`Horario ${datos.nivelEducativo ? 'de ' + NIVELES[datos.nivelEducativo] : 'general'} guardado. Rige desde el próximo registro.`, 'ok');
    await cargarConfiguracion();
  } catch (e) {
    form.querySelector('.mensaje-error').textContent = e.message;
  }
}

async function quitarNivel(nivel) {
  if (!(await confirmar(`${NIVELES[nivel]} volverá a usar el horario general.`,
    { titulo: 'Usar el horario general', aceptar: 'Continuar' }))) return;
  try {
    await api(`/admin/configuracion/${nivel}/quitar`, 'PUT');
    avisar(`${NIVELES[nivel]} usa ahora el horario general`, 'ok');
    await cargarConfiguracion();
  } catch (e) {
    avisar(e.message, 'error');
  }
}

/* ---------- Calendario escolar ---------- */

function moverMes(paso) {
  mesVisible = new Date(mesVisible.getFullYear(), mesVisible.getMonth() + paso, 1);
  cargarCalendario();
}

async function cargarCalendario() {
  const anio = mesVisible.getFullYear();
  const mes = mesVisible.getMonth() + 1;
  document.getElementById('titulo-mes').textContent = `${MESES[mes - 1]} ${anio}`;
  try {
    diasMes = await api(`/admin/calendario?anio=${anio}&mes=${mes}`);
  } catch (e) {
    diasMes = [];
    avisar(e.message, 'error');
  }
  pintarCalendario(anio, mes);
}

function pintarCalendario(anio, mes) {
  const cabecera = ['Lun', 'Mar', 'Mié', 'Jue', 'Vie', 'Sáb', 'Dom'].map(d => `<div class="cab">${d}</div>`).join('');
  const primero = new Date(anio, mes - 1, 1);
  const vacios = (primero.getDay() + 6) % 7;
  const total = new Date(anio, mes, 0).getDate();
  const hoy = hoyIso();

  let celdas = '<div class="dia vacio"></div>'.repeat(vacios);
  for (let d = 1; d <= total; d++) {
    const iso = fechaLocalIso(new Date(anio, mes - 1, d));
    const registro = diasMes.find(x => x.fecha === iso);
    const finSemana = [0, 6].includes(new Date(anio, mes - 1, d).getDay());
    let clase = 'dia';
    let texto = '';
    if (!registro) {
      clase += ' fin-semana';
      texto = finSemana ? '' : 'Fuera del año escolar';
    } else if (finSemana) {
      clase += ' fin-semana';
    } else if (!registro.esLaborable) {
      clase += ' sin-clases';
      texto = registro.descripcion;
    }
    if (iso === hoy) clase += ' hoy';
    const elegible = registro && !finSemana;
    celdas += `<button type="button" class="${clase}" ${elegible ? `data-fecha="${iso}"` : 'disabled'}>
      <strong>${d}</strong><small>${esc(texto)}</small></button>`;
  }
  document.getElementById('calendario').innerHTML = cabecera + celdas;
}

function elegirDia(evento) {
  const celda = evento.target.closest('[data-fecha]');
  if (!celda) return;
  diaElegido = diasMes.find(x => x.fecha === celda.dataset.fecha);
  const form = document.getElementById('form-dia');
  document.getElementById('titulo-dia').textContent = fmtFechaLarga(diaElegido.fecha);
  form.esLaborable.checked = diaElegido.esLaborable;
  form.descripcion.value = diaElegido.esLaborable ? '' : diaElegido.descripcion;
  abrirModal('modal-dia');
}

async function guardarDia(evento) {
  evento.preventDefault();
  const form = evento.target;
  const datos = leerFormulario(form);
  try {
    await api('/admin/calendario/' + diaElegido.fecha, 'PUT', {
      fecha: diaElegido.fecha, esLaborable: datos.esLaborable, descripcion: datos.descripcion
    });
    cerrarModal('modal-dia');
    avisar(datos.esLaborable ? 'Día marcado con clases' : 'Día marcado sin clases', 'ok');
    await cargarCalendario();
  } catch (e) {
    form.querySelector('.mensaje-error').textContent = e.message;
  }
}

/* ---------- Cierre manual ---------- */

async function cerrarDia(evento) {
  evento.preventDefault();
  const form = evento.target;
  const fecha = form.fecha.value;
  if (!fecha) {
    form.querySelector('.mensaje-error').textContent = 'Indique la fecha';
    return;
  }
  if (!(await confirmar(`Se registrará la inasistencia de todos los estudiantes sin ingreso el ${fmtFechaLarga(fecha)}.`,
    { titulo: 'Cierre manual del día', aceptar: 'Generar inasistencias', peligro: true }))) return;
  try {
    const r = await api('/asistencias/cierre?fecha=' + fecha, 'POST');
    avisar(r.inasistenciasCreadas ? `${r.inasistenciasCreadas} inasistencias registradas` : 'No faltaba ninguna inasistencia por registrar', 'ok');
  } catch (e) {
    form.querySelector('.mensaje-error').textContent = e.message;
  }
}

iniciar();
