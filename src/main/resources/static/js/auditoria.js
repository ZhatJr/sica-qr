/* ===========================================================
   V13 · Auditoría (ADMINISTRADOR, DIRECCION)
   API: GET /api/admin/auditoria?desde&hasta
   =========================================================== */

let entradas = [];

async function iniciar() {
  await iniciarPagina('auditoria');
  const hoy = new Date();
  document.getElementById('hasta').value = hoyIso();
  document.getElementById('desde').value = fechaLocalIso(new Date(hoy.getFullYear(), hoy.getMonth(), hoy.getDate() - 7));
  document.getElementById('boton-buscar').addEventListener('click', cargar);
  document.getElementById('filtro-operacion').addEventListener('change', pintar);
  document.getElementById('buscar').addEventListener('input', pintar);
  await cargar();
}

async function cargar() {
  const desde = document.getElementById('desde').value;
  const hasta = document.getElementById('hasta').value;
  try {
    entradas = await api(`/admin/auditoria?desde=${desde}&hasta=${hasta}`);
    pintar();
  } catch (e) {
    avisar(e.message, 'error');
  }
}

/* El detalle se guarda como JSON; se muestra como "clave: valor" */
function detalle(texto) {
  if (!texto) return '';
  try {
    return Object.entries(JSON.parse(texto)).map(([k, v]) => `${k.replaceAll('_', ' ')}: ${v}`).join(' · ');
  } catch {
    return texto;
  }
}

function pintar() {
  const operacion = document.getElementById('filtro-operacion').value;
  const texto = document.getElementById('buscar').value.trim().toLowerCase();
  const lista = entradas.filter(a => (!operacion || a.operacion === operacion) &&
    (!texto || `${a.usuario} ${a.tabla} ${a.detalle}`.toLowerCase().includes(texto)));

  document.getElementById('subtitulo').textContent = `${lista.length} operaciones en el rango`;
  document.getElementById('filas').innerHTML = lista.length ? lista.map(a => `<tr>
    <td class="nw">${fmtFechaHora(a.realizadoEn)}</td>
    <td>${esc(a.usuario || 'Sistema')}</td>
    <td><span class="marca">${esc(a.operacion)}</span></td>
    <td class="nw">${esc(a.tabla || '')}${a.idAfectado ? ` <small class="canal">#${a.idAfectado}</small>` : ''}</td>
    <td class="detalle-auditoria">${esc(detalle(a.detalle))}</td>
    <td class="nw canal">${esc(a.ip || '')}</td></tr>`).join('') : filaVacia(6);
}

iniciar();
