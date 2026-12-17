const AFORO = 100;
const TEXTOS = {
  'sin-control': ['Mirar y vender', 'Lee cuántas quedan y, si hay, vende. Está en una transacción, pero otros leen el mismo número antes de que cambie.'],
  'cerrojo-java': ['Cerrojo en Java', 'Lo mismo, de uno en uno con un cerrojo en memoria. Cada servidor tiene el suyo y no conoce los demás.'],
  serializable: ['Transacción serializable', 'PostgreSQL detecta los choques y cancela las ventas que sobran. Hay que repetirlas.'],
  optimista: ['Bloqueo optimista', 'Vende solo si la versión no ha cambiado desde que la leyó. Si ha cambiado, vuelve a empezar.'],
  pesimista: ['Bloqueo pesimista', 'Reserva la fila con SELECT … FOR UPDATE. Los demás hacen cola en la base de datos.'],
  atomica: ['Un solo UPDATE', 'Pregunta y resta en la misma sentencia. La pausa queda fuera y nadie espera por ella.'],
};

const el = (selector) => document.querySelector(selector);
const numero = new Intl.NumberFormat('es-ES', { useGrouping: 'always' });
const formulario = el('form');
const boton = el('.abrir');
const estado = el('.estado');
const estilo = getComputedStyle(document.documentElement);
const color = (nombre) => estilo.getPropertyValue(nombre).trim();

// --- Tarjetas -------------------------------------------------------------------

function crearTarjeta(id) {
  const [titulo, texto] = TEXTOS[id] ?? [id, ''];
  const nodo = document.createElement('article');
  nodo.innerHTML = `<div><h2></h2><p></p></div><canvas role="img"></canvas><p class="veredicto"></p>
    <dl><div><dt>Tiempo total</dt><dd data-dato="ms"></dd></div><div><dt>Espera p95</dt><dd data-dato="espera"></dd></div><div><dt>Reintentos</dt><dd data-dato="reintentos"></dd></div></dl>`;
  nodo.querySelector('h2').textContent = titulo;
  nodo.querySelector('h2 + p').textContent = texto;
  const lienzo = nodo.querySelector('canvas');
  const veredicto = nodo.querySelector('.veredicto');
  const dato = (nombre, valor) => (nodo.querySelector(`[data-dato=${nombre}]`).textContent = valor);
  let ultimo = { compradores: 1000, vendidas: 0, agotadas: 0 };

  function pintar(marcador = ultimo) {
    ultimo = marcador;
    const { compradores, vendidas, agotadas } = marcador;
    const ancho = lienzo.clientWidth;
    const columnas = compradores <= 200 ? 25 : compradores <= 1000 ? 50 : 75;
    const paso = ancho / columnas;
    const filas = Math.ceil(compradores / columnas);
    const escala = devicePixelRatio || 1;
    lienzo.style.height = `${filas * paso}px`;
    lienzo.width = Math.round(ancho * escala);
    lienzo.height = Math.round(filas * paso * escala);
    const g = lienzo.getContext('2d');
    g.scale(escala, escala);
    const grupos = [
      [Math.min(vendidas, AFORO), color('--tinta'), 0.4],
      [Math.max(0, vendidas - AFORO), color('--mal'), 0.4],
      [agotadas, color('--fuera'), 0.4],
      [compradores - vendidas - agotadas, color('--sala-2'), 0.2],
    ];
    let i = 0;
    for (const [cuantos, tono, radio] of grupos) {
      g.fillStyle = tono;
      g.beginPath();
      for (const fin = i + cuantos; i < fin; i++) {
        const x = ((i % columnas) + 0.5) * paso;
        const y = (Math.floor(i / columnas) + 0.5) * paso;
        g.moveTo(x + paso * radio, y);
        g.arc(x, y, paso * radio, 0, Math.PI * 2);
      }
      g.fill();
    }
  }

  return {
    id,
    nodo,
    pintar,
    preparar(compradores) {
      nodo.classList.remove('corriendo');
      veredicto.className = 'veredicto';
      veredicto.textContent = '';
      for (const nombre of ['ms', 'espera', 'reintentos']) dato(nombre, '–');
      lienzo.setAttribute('aria-label', 'Todavía no se ha abierto la venta');
      pintar({ compradores, vendidas: 0, agotadas: 0 });
    },
    avanzar(marcador, compradores) {
      nodo.classList.add('corriendo');
      pintar({ compradores, ...marcador });
      dato('ms', `${numero.format(marcador.ms)} ms`);
      dato('reintentos', numero.format(marcador.reintentos));
    },
    terminar({ marcador, entradas, contador, deMas, esperaP95Ms }, compradores) {
      this.avanzar(marcador, compradores);
      nodo.classList.remove('corriendo');
      dato('espera', `${numero.format(esperaP95Ms)} ms`);
      const vacios = Math.min(AFORO, compradores) - Math.min(AFORO, entradas);
      veredicto.classList.toggle('mal', deMas > 0);
      veredicto.textContent =
        deMas > 0
          ? `${numero.format(entradas)} entradas vendidas. El contador dice ${numero.format(contador)}.`
          : vacios > 0
            ? `Quedan ${numero.format(vacios)} asientos sin vender: alguien se ha cansado de reintentar.`
            : `${numero.format(entradas)} entradas vendidas, ni una de más.`;
      lienzo.setAttribute('aria-label', `De ${numero.format(compradores)} personas, ${numero.format(entradas)} tienen entrada y ${numero.format(deMas)} no tienen asiento.`);
    },
  };
}

// --- Venta ------------------------------------------------------------------------

/** Lee los eventos según llegan. EventSource no sirve porque solo sabe hacer GET. */
async function* escuchar(respuesta) {
  const lector = respuesta.body.pipeThrough(new TextDecoderStream()).getReader();
  let pendiente = '';
  for (;;) {
    const { done, value } = await lector.read();
    if (done) return;
    pendiente += value;
    const eventos = pendiente.split('\n\n');
    pendiente = eventos.pop();
    for (const evento of eventos) {
      const campo = (nombre) => evento.split('\n').filter((l) => l.startsWith(`${nombre}:`)).map((l) => l.slice(nombre.length + 1)).join('\n');
      yield { nombre: campo('event'), datos: JSON.parse(campo('data')) };
    }
  }
}

async function correr(tarjeta, opciones) {
  const respuesta = await fetch('api/carreras', {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify({ estrategia: tarjeta.id, aforo: AFORO, ...opciones }),
  });
  if (!respuesta.ok) throw new Error((await respuesta.json()).detail ?? 'El servidor no ha aceptado la venta.');
  let terminada = false;
  for await (const { nombre, datos } of escuchar(respuesta)) {
    terminada = nombre === 'final';
    if (terminada) tarjeta.terminar(datos, opciones.compradores);
    else tarjeta.avanzar(datos, opciones.compradores);
  }
  if (!terminada) throw new Error('La venta se ha cortado antes de terminar.');
}

const leerOpciones = () => Object.fromEntries([...new FormData(formulario)].map(([nombre, valor]) => [nombre, Number(valor)]));

const tarjetas = (await (await fetch('api/estrategias')).json()).map(crearTarjeta);
el('.ventas').append(...tarjetas.map((t) => t.nodo));
const preparar = () => tarjetas.forEach((t) => t.preparar(leerOpciones().compradores));
preparar();

formulario.addEventListener('change', () => !boton.disabled && preparar());
formulario.addEventListener('submit', async (evento) => {
  evento.preventDefault();
  const opciones = leerOpciones();
  boton.disabled = true;
  boton.textContent = 'Vendiendo…';
  estado.textContent = '';
  preparar();
  try {
    for (const tarjeta of tarjetas) await correr(tarjeta, opciones);
  } catch (error) {
    estado.textContent = error instanceof TypeError ? 'No se puede hablar con el servidor. ¿Sigue en marcha?' : error.message;
    tarjetas.forEach((t) => t.nodo.classList.remove('corriendo'));
  } finally {
    boton.disabled = false;
    boton.textContent = 'Abrir otra vez';
  }
});
new ResizeObserver(() => tarjetas.forEach((t) => t.pintar())).observe(el('.ventas'));
