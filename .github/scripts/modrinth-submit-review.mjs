const V2 = 'https://api.modrinth.com/v2';
const TOKEN = process.env.MODRINTH_TOKEN;
const PROJECT_ID = process.env.MODRINTH_PROJECT_ID;
const FORZAR_DRAFT = (process.env.MODRINTH_DRAFT || '').toLowerCase() === 'true';

if (!TOKEN || !PROJECT_ID) {
  console.log('No hay token o ID de proyecto; se omite pase a revision.');
  process.exit(0);
}

if (FORZAR_DRAFT) {
  console.log('MODRINTH_DRAFT=true; se conserva como borrador.');
  process.exit(0);
}

const cabeceras = {
  Authorization: TOKEN,
  'Content-Type': 'application/json',
  'User-Agent': 'SlimefunNewHorizons/publicador'
};

async function estado() {
  const r = await fetch(`${V2}/project/${PROJECT_ID}`, { headers: cabeceras });
  if (!r.ok) {
    console.error(`::error::No se pudo leer el proyecto ${PROJECT_ID} (HTTP ${r.status}).`);
    process.exit(1);
  }
  return (await r.json()).status;
}

const antes = await estado();
if (antes !== 'draft') {
  console.log(`Proyecto ya en estado "${antes}".`);
  process.exit(0);
}

// Modrinth ignores unknown fields: the old { is_draft: false } answered 204 and left the project
// a draft. Submitting for review is status "processing"; requested_status is what it becomes
// once approved ("approved" means public).
const r = await fetch(`${V2}/project/${PROJECT_ID}`, {
  method: 'PATCH',
  headers: cabeceras,
  body: JSON.stringify({ status: 'processing', requested_status: 'approved' })
});
if (!r.ok) {
  console.error(`::error::Modrinth rechazo el envio a revision (HTTP ${r.status}): ${(await r.text()).slice(0, 400)}`);
  process.exit(1);
}

const despues = await estado();
if (despues !== 'processing') {
  console.error(`::error::El proyecto sigue en "${despues}" tras pedir la revision.`);
  process.exit(1);
}
console.log(`Proyecto ${PROJECT_ID} enviado a revision (estado "${despues}").`);
