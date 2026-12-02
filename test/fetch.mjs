// Downloads what the bot suite needs and checks each file against its publisher's checksum.
//   node test/fetch.mjs <folder>
// Paper comes from PaperMC's download service (SHA-256); LuckPerms, GriefPrevention, ViaVersion and ViaBackwards
// from Modrinth (SHA-512). LanternGraves has no published download yet, so build it and copy its jar in by hand.
import { createHash } from 'node:crypto'
import { existsSync, mkdirSync, writeFileSync } from 'node:fs'
import path from 'node:path'

const dir = process.argv[2]
if (!dir) throw new Error('usage: node test/fetch.mjs <folder>')
mkdirSync(dir, { recursive: true })
const headers = { 'User-Agent': 'handbook-tests' }
const get = async u => { const r = await fetch(u, { headers }); if (!r.ok) throw new Error(u + ' ' + r.status); return r }

async function save (url, name, algorithm, expected) {
  const target = path.join(dir, name)
  if (existsSync(target)) return console.log(name, 'already there')
  const bytes = Buffer.from(await (await get(url)).arrayBuffer())
  if (createHash(algorithm).update(bytes).digest('hex') !== expected) throw new Error(name + ': checksum mismatch')
  writeFileSync(target, bytes)
  console.log(name, url.split('/').pop(), algorithm, 'ok')
}

for (const version of ['26.1.2', '26.2', '26.3']) {
  const build = await (await get(`https://fill.papermc.io/v3/projects/paper/versions/${version}/builds/latest`)).json()
  const file = build.downloads['server:default']
  await save(file.url, `paper-${version}.jar`, 'sha256', file.checksums.sha256)
}

for (const [project, version, name] of [
  ['luckperms', 'v5.5.71-bukkit', 'LuckPerms.jar'],
  ['griefprevention', '16.18.7', 'GriefPrevention.jar'],
  ['viaversion', '5.12.2', 'ViaVersion.jar'],
  ['viabackwards', '5.12.2', 'ViaBackwards.jar']
]) {
  const all = await (await get(`https://api.modrinth.com/v2/project/${project}/version`)).json()
  const found = all.find(v => v.version_number === version)
  if (!found) throw new Error(`${project} ${version} isn't on Modrinth`)
  const file = found.files.find(f => f.primary) ?? found.files[0]
  await save(file.url, name, 'sha512', file.hashes.sha512)
}
