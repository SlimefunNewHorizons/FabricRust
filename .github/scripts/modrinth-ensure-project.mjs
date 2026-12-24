// Se asegura de que el proyecto exista en Modrinth, DENTRO DE LA ORGANIZACION, y devuelve su id.
// Es el script de los demas repos de Slimefun: New Horizons, adaptado a este mod:
//   - Enlaza Ko-fi y no enlaza Discord.
//   - Declara el contenido hecho con IA (norma 6.1 de Modrinth).
//   - El icono es el logo del README, y no sube galeria.
//   - Cualquier error detiene la publicacion.

import { appendFileSync, readFileSync } from 'fs';

const V2 = 'https://api.modrinth.com/v2';
const V3 = 'https://api.modrinth.com/v3';
const TOKEN = process.env.MODRINTH_TOKEN;
const SLUG = process.env.PROJECT_SLUG;
const REPO = `https://github.com/${process.env.GITHUB_REPOSITORY}`;

if (!TOKEN) {
  console.error('::error::Falta MODRINTH_TOKEN.');
  process.exit(1);
}

/** La respuesta en JSON, o null si no hay nada en esa direccion. */
async function pedir(metodo, url, cuerpo) {
  const esJson = cuerpo && !(cuerpo instanceof FormData || cuerpo instanceof Blob);
  const r = await fetch(url, {
    method: metodo,
    headers: {
      Authorization: TOKEN,
      'User-Agent': 'SlimefunNewHorizons/publicador',
      ...(esJson ? { 'Content-Type': 'application/json' } : {}),
    },
    body: esJson ? JSON.stringify(cuerpo) : cuerpo,
  });
  if (metodo === 'GET' && r.status === 404) return null;
  if (!r.ok) {
    console.error(`::error::${metodo} ${url} (HTTP ${r.status}): ${(await r.text()).slice(0, 400)}`);
    process.exit(1);
  }
  const texto = await r.text();
  return texto ? JSON.parse(texto) : null;
}

const readme = readFileSync('README.md', 'utf8');

const ficha = {
  title: process.env.PROJECT_NAME,
  description: process.env.PROJECT_SUMMARY,
  body: readme.replace(/^<img .*\n+/gm, ''), // sin el logo, que ya es el icono
  categories: ['optimization'],
  client_side: 'optional',
  server_side: 'optional',
  license_id: 'GPL-3.0-only',
  source_url: REPO,
  issues_url: `${REPO}/issues`,
  donation_urls: [{ id: 'ko-fi', platform: 'Ko-fi', url: 'https://ko-fi.com/chagui68' }],
};

const organizacion = await pedir('GET', `${V3}/organization/${process.env.MODRINTH_ORG}`);
if (!organizacion) {
  console.error(`::error::La organizacion "${process.env.MODRINTH_ORG}" no existe o el token no la ve.`);
  process.exit(1);
}

let proyecto = await pedir('GET', `${V2}/project/${SLUG}`);
if (proyecto) {
  await pedir('PATCH', `${V2}/project/${proyecto.id}`, ficha);
  console.log('Ficha sincronizada con el README.');
} else {
  const formulario = new FormData();
  formulario.append('data', JSON.stringify({
    ...ficha, slug: SLUG, project_type: 'mod', is_draft: true, initial_versions: [],
  }));
  proyecto = await pedir('POST', `${V2}/project`, formulario);
  console.log('Proyecto creado como BORRADOR.');
}

// Trasladarlo a la organizacion si aun no pertenece a ella.
if (proyecto.organization !== organizacion.id) {
  await pedir('POST', `${V3}/organization/${organizacion.id}/projects`, { project_id: proyecto.id });
  console.log(`Proyecto trasladado a la organizacion ${organizacion.slug}.`);
}

// Si el proyecto ya tiene icono, se respeta.
if (!proyecto.icon_url) {
  const logo = readFileSync(readme.match(/^<img src="([^"]+)"/m)[1]);
  await pedir('PATCH', `${V2}/project/${proyecto.id}/icon?ext=png`, new Blob([logo], { type: 'image/png' }));
  console.log('Icono subido.');
}

await pedir('PATCH', `${V3}/project/${proyecto.id}/disclosures`, {
  set: [{
    type: 'ai_content',
    uses: ['code', 'assets', 'text'],
    note: 'An AI assistant wrote the code and the texts and drew the frame of the logo. Automated runs play every build in the real game.',
  }],
  remove: [],
});

appendFileSync(process.env.GITHUB_OUTPUT, `project_id=${proyecto.id}\n`);
console.log(`Proyecto en uso: ${proyecto.slug} (${proyecto.id})`);
