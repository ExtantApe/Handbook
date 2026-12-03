// Builds a throwaway Paper server on 127.0.0.1 in a temp folder, drives it from the console, and joins it with
// mineflayer bots. It never copies or touches a real server, and removes every folder it made when it ends.
//
//   HANDBOOK_TEST_JARS   folder filled by test/fetch.mjs, plus LanternGraves.jar
//   HANDBOOK_TEST_RUN    where servers are built; must be inside a temp folder
//   HANDBOOK_TEST_PORT   the port to listen on, 127.0.0.1 only
//   HANDBOOK_TEST_JAVA   a Java 25 to run Paper with
//   HANDBOOK_TEST_LOG    optional file to keep the server consoles in
//   HANDBOOK_TEST_EULA   set to "accepted" only if the owner has agreed to the Minecraft EULA for test servers
import { spawn, execFileSync } from 'node:child_process'
import { existsSync, mkdirSync, mkdtempSync, rmSync, writeFileSync, copyFileSync, readFileSync, readdirSync } from 'node:fs'
import os from 'node:os'
import path from 'node:path'
import { fileURLToPath } from 'node:url'
import mineflayer from 'mineflayer'

const must = name => {
  const value = process.env[name]
  if (!value) throw new Error(`Set ${name} (see the top of test/harness.mjs)`)
  return value
}

export const ROOT = path.resolve(path.dirname(fileURLToPath(import.meta.url)), '..')
export const PAPER = process.argv[2] ?? '26.1.2'
if (!['26.1.2', '26.2', '26.3'].includes(PAPER)) throw new Error('Version must be 26.1.2, 26.2 or 26.3')
// mineflayer speaks 26.1, so on newer servers the bots join through ViaVersion and ViaBackwards.
export const VIA = !PAPER.startsWith('26.1')
const BOT_VERSION = '26.1'
const JARS = path.resolve(must('HANDBOOK_TEST_JARS'))
const PORT = Number(must('HANDBOOK_TEST_PORT'))
if (!Number.isInteger(PORT) || PORT < 1024 || PORT > 65535) throw new Error('HANDBOOK_TEST_PORT must be a port')
const JAVA = process.env.HANDBOOK_TEST_JAVA ?? 'java'
if (process.env.HANDBOOK_TEST_EULA !== 'accepted') throw new Error('Accepting the Minecraft EULA is the owner\'s call')
const RUN = path.resolve(must('HANDBOOK_TEST_RUN'))
const temps = [os.tmpdir(), '/tmp', '/private/tmp', '/var/folders'].map(p => path.resolve(p))
if (!temps.some(t => RUN.startsWith(t + path.sep))) throw new Error('HANDBOOK_TEST_RUN must be inside a temp folder')

export const sleep = ms => new Promise(resolve => setTimeout(resolve, ms))

// Everything this run makes is listed here, and only what's listed gets removed.
const folders = []
const processes = []
const serverLogs = []
let cleaned = false
export function cleanUp () {
  if (cleaned) return
  cleaned = true
  for (const p of processes) if (p.exitCode === null) p.kill('SIGKILL')
  // The console of each server, kept outside the folders about to be removed, if asked for.
  if (process.env.HANDBOOK_TEST_LOG) writeFileSync(process.env.HANDBOOK_TEST_LOG, serverLogs.map(l => l.join('\n')).join('\n\n'))
  if (process.env.HANDBOOK_TEST_KEEP === '1') return console.log('Kept: ' + folders.join(', '))
  for (const f of folders) rmSync(f, { recursive: true, force: true, maxRetries: 10, retryDelay: 500 })
}
process.on('exit', cleanUp)
for (const signal of ['SIGINT', 'SIGTERM', 'SIGHUP']) process.on(signal, () => { cleanUp(); process.exit(1) })

export function tempFolder (name) {
  mkdirSync(RUN, { recursive: true })
  const dir = mkdtempSync(path.join(RUN, name + '-'))
  folders.push(dir)
  return dir
}

function addJar (dir, from, as) {
  if (!existsSync(from)) throw new Error('Missing ' + from)
  copyFileSync(from, path.join(dir, 'plugins', as))
}
export const addPlugin = (dir, name) => addJar(dir, path.join(JARS, name + '.jar'), name + '.jar')

const HELPER = path.join(ROOT, 'build/test-helper/HandbookTestHelper.jar')

/** A jar that only has another plugin's name and registers the listed commands. */
export function addStandIn (dir, name, commands = []) {
  const work = tempFolder('standin')
  execFileSync('unzip', ['-q', HELPER, 'com/*', '-d', work])
  writeFileSync(path.join(work, 'paper-plugin.yml'),
    `name: ${name}\nversion: '0'\nmain: com.extantape.handbooktest.StubPlugin\napi-version: '26.1'\n`)
  writeFileSync(path.join(work, 'stub-commands.txt'), commands.join('\n') + '\n')
  execFileSync('zip', ['-q', '-r', path.join(dir, 'plugins', name + '.jar'), '.'], { cwd: work })
}

export function freshServer () {
  const dir = tempFolder('server-' + PAPER)
  mkdirSync(path.join(dir, 'plugins/LuckPerms'), { recursive: true })
  copyFileSync(path.join(JARS, `paper-${PAPER}.jar`), path.join(dir, 'paper.jar'))
  writeFileSync(path.join(dir, 'eula.txt'), 'eula=true\n')
  addPlugin(dir, 'LuckPerms')
  if (VIA) { addPlugin(dir, 'ViaVersion'); addPlugin(dir, 'ViaBackwards') }
  const built = readdirSync(path.join(ROOT, 'build/libs')).filter(f => /^Handbook-.*\.jar$/.test(f))
  if (built.length !== 1) throw new Error('Run ./gradlew clean build first')
  addJar(dir, path.join(ROOT, 'build/libs', built[0]), 'Handbook.jar')
  addJar(dir, HELPER, 'HandbookTestHelper.jar')
  writeFileSync(path.join(dir, 'plugins/LuckPerms/config.yml'), 'server: global\nstorage-method: yaml\nwatch-files: false\n')
  writeFileSync(path.join(dir, 'server.properties'), [
    'server-ip=127.0.0.1', `server-port=${PORT}`, 'online-mode=false', 'level-type=minecraft\\:flat',
    'generate-structures=false', 'spawn-protection=0', 'enable-query=false', 'enable-rcon=false', 'view-distance=3',
    'simulation-distance=3', 'difficulty=peaceful', 'max-players=20', 'motd=Handbook test',
    // 26.3 turns the whitelist on in a new server.properties. This one only listens on this machine.
    'white-list=false', 'enforce-whitelist=false'].join('\n') + '\n')
  return dir
}

/** Writes a file under plugins/Handbook, or removes it if the text is null. */
export function handbookFile (dir, name, text) {
  const file = path.join(dir, 'plugins/Handbook', name)
  mkdirSync(path.dirname(file), { recursive: true })
  if (text === null) rmSync(file, { force: true })
  else writeFileSync(file, text)
}
export const readHandbookFile = (dir, name) => readFileSync(path.join(dir, 'plugins/Handbook', name), 'utf8')

const strip = l => l.replace(/\u001b\[[\d;]*m/g, '').replace(/^\[[\d:]+ \w+\]: /, '')
  .replace(/^\[[\d:]+\] \[[^\]]+\/\w+\]: /, '')

export class Server {
  log = []
  constructor (dir) { this.dir = dir; serverLogs.push(this.log) }

  async start () {
    const from = this.log.length
    this.proc = spawn(JAVA, ['-Xms1G', '-Xmx2G', '-Dterminal.jline=false', '-Dterminal.ansi=false', '-jar',
      'paper.jar', 'nogui'], { cwd: this.dir, stdio: ['pipe', 'pipe', 'pipe'] })
    processes.push(this.proc)
    this.exited = new Promise(resolve => this.proc.on('exit', resolve))
    let rest = ''
    const add = data => {
      const parts = (rest + data.toString()).split('\n')
      rest = parts.pop()
      for (const line of parts) if (line.trim()) this.log.push(line)
    }
    this.proc.stdout.on('data', add)
    this.proc.stderr.on('data', add)
    await this.waitFor(/Done \(\d/, 240000, from)
    await sleep(2000)
    return from
  }

  async waitFor (re, ms = 20000, from = 0) {
    const end = Date.now() + ms
    while (Date.now() < end) {
      const hit = this.log.slice(from).find(l => re.test(l))
      if (hit) return hit
      if (this.proc.exitCode !== null) {
        throw new Error(`Server stopped while waiting for ${re}:\n${this.log.slice(-15).join('\n')}`)
      }
      await sleep(50)
    }
    throw new Error('Timed out waiting for ' + re)
  }

  /** Runs a console command and returns what it printed. */
  async ask (command, ms = 700) {
    const from = this.log.length
    this.proc.stdin.write(command + '\n')
    await sleep(ms)
    return this.log.slice(from).map(strip)
  }

  /** Runs a test helper command and waits for it to finish. */
  async helper (command) {
    const from = this.log.length
    this.proc.stdin.write('hbtest ' + command + '\n')
    await this.waitFor(/hbtest (done|failed)/, 20000, from)
    const lines = this.log.slice(from).map(strip).filter(l => l.includes('hbtest ')).map(l => l.slice(l.indexOf('hbtest ') + 7))
    const failed = lines.find(l => l.startsWith('failed'))
    if (failed) throw new Error('test helper: ' + failed)
    return lines.filter(l => l !== 'done')
  }

  /** What a player carries: [{ where: 'slot 3', type, amount, book }]. */
  async inventory (name) {
    return (await this.helper('inv ' + name)).map(line => {
      const m = line.match(/^(slot \d+|cursor|grid \d+) (\w+) x(\d+)(?: book (.*))?$/)
      if (!m) throw new Error('test helper line: ' + line)
      return { where: m[1], type: m[2], amount: Number(m[3]), book: m[4] ? JSON.parse(m[4]) : null }
    })
  }

  async stop () {
    if (this.proc.exitCode !== null) return
    this.proc.stdin.write('stop\n')
    const done = await Promise.race([this.exited.then(() => true), sleep(90000).then(() => false)])
    if (!done) { this.proc.kill('SIGKILL'); await this.exited }
  }
}

/** All the text in a decoded component: its words, and anything in its clicks and hovers. */
export const everything = value => JSON.stringify(value)

export function plain (c) {
  if (c == null) return ''
  if (typeof c === 'string' || typeof c === 'number') return String(c)
  if (Array.isArray(c)) return c.map(plain).join('')
  return plain(c.text ?? c[''] ?? '') + (c.extra ? plain(c.extra) : '')
}

/** Every part of a component with a click: [{ label, click }]. */
export function clicks (c, out = []) {
  if (Array.isArray(c)) c.forEach(x => clicks(x, out))
  else if (c && typeof c === 'object') {
    const click = c.click_event ?? c.clickEvent
    if (click) out.push({ label: plain(c), click, hover: c.hover_event ?? c.hoverEvent })
    if (c.extra) clicks(c.extra, out)
  }
  return out
}

/** Turns protocol NBT ({type, value}) into plain values. */
export function simplify (tag) {
  if (!tag || typeof tag !== 'object' || !('type' in tag)) return tag
  if (tag.type === 'compound') return Object.fromEntries(Object.entries(tag.value).map(([k, v]) => [k, simplify(v)]))
  if (tag.type === 'list') {
    const items = tag.value.value ?? []
    return items.map(v => simplify({ type: tag.value.type, value: v }))
  }
  return tag.value
}

export async function bot (username) {
  const b = mineflayer.createBot({ host: '127.0.0.1', port: PORT, username, version: BOT_VERSION, auth: 'offline', viewDistance: 'tiny', hideErrors: true })
  if (VIA) {
    // Through ViaBackwards a 26.1 bot's movement packets get it kicked from a newer server. These tests never need
    // a bot to walk, so there it confirms teleports and never reports moving.
    const write = b._client.write.bind(b._client)
    b._client.write = (name, data) => /^(position|position_look|look|flying)$/.test(name) ? undefined : write(name, data)
  }
  b.chats = []
  b.books = []
  b.packets = []
  b.on('error', () => {})
  b.on('end', () => { b.gone = true })
  b.on('kicked', reason => console.log(`${username} was kicked: ${JSON.stringify(reason)}`))
  b._client.on('packet', (data, meta) => {
    if (meta.name === 'system_chat') b.chats.push(simplify(data.content))
    if (['set_slot', 'set_player_inventory', 'window_items', 'open_book'].includes(meta.name)) b.packets.push({ name: meta.name, data })
  })
  await new Promise((resolve, reject) => {
    const timer = setTimeout(() => reject(new Error(username + ' did not spawn')), 60000)
    b.once('spawn', () => { clearTimeout(timer); resolve() })
    b.once('kicked', r => reject(new Error('kicked: ' + JSON.stringify(r))))
    b.once('end', r => reject(new Error(username + ' disconnected: ' + r)))
  })
  // Long enough for the join book, which waits a second.
  await sleep(2500)
  return b
}

export async function quit (b) {
  // A bot the server already kicked never ends again, so waiting for it would hang the run.
  if (b.gone) return
  const gone = new Promise(resolve => {
    b.once('end', resolve)
    setTimeout(resolve, 10000)
  })
  b.quit()
  await gone
  await sleep(800)
}

const results = []
export function check (name, ok, detail = '') {
  results.push({ name, ok: !!ok, detail })
  console.log(`${ok ? 'PASS' : 'FAIL'}  ${name}${!ok && detail ? '  (' + String(detail).slice(0, 1500) + ')' : ''}`)
  return !!ok
}
export function summary () {
  const failed = results.filter(r => !r.ok)
  console.log(`\nPaper ${PAPER}: ${results.length - failed.length}/${results.length} passed`)
  for (const f of failed) console.log('  FAILED: ' + f.name)
  if (failed.length) process.exitCode = 1
}
