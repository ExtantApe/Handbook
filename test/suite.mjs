// Handbook's bot tests: node test/suite.mjs 26.1.2   (or 26.2, 26.3)
//
// First: ./gradlew clean build, cd test && npm ci, node fetch.mjs <jars folder>, and put LanternGraves.jar in that
// folder. The environment variables are listed at the top of harness.mjs. One server runs at a time, and every
// folder this makes is removed when it ends.
//
// Real: Paper, LuckPerms, GriefPrevention and LanternGraves. Stand-ins: "Posse" is a jar that only has that name
// and a /circles command. Every player, group, world rule and page below is made up.
//
// Bots can't check: how the menu and the book look in a real game client; that clicking a button in a client does
// what the click event says (the bots read each event and run its command or follow its page number); whether the
// narrator reads the book; Geyser or phone clients; putting a book on a lectern or bookshelf (they can't use blocks
// on 26.3, so no version tries). The open chest, crafting table and anvil are opened by the test helper. On 26.2 and
// 26.3 the bots join through ViaVersion and ViaBackwards.
//
// HANDBOOK_TEST_ONLY=bare or main runs just that half while working on it. A release run leaves it unset.
import {
  PAPER, Server, freshServer, addPlugin, addStandIn, handbookFile, readHandbookFile, bot, quit, sleep, check,
  summary, plain, clicks, simplify, everything, cleanUp
} from './harness.mjs'

// Words that appear only in admin pages. If one reaches a blocked player by any route, a test fails.
const ADMIN_MARKS = ['Example admin notes', 'SECRETNOTES', 'SECRETWIDENA', 'SECRETWIDENB', 'SECRETWIDENC',
  'SECRETWIDEND', 'Checking the Handbook', 'handbook why name', 'example-admin', 'admin-check', 'Admin pages']
const marksIn = text => ADMIN_MARKS.filter(m => text.includes(m))

const adminPage = (id, title, mark, order) => `id: ${id}
tier: admin
title: "${title}"
order: ${order}
sections:
  - id: body
    lines: ["${mark}: made-up admin notes."]
`
const playerPage = (id, title, text, extra = '') => `id: ${id}
tier: player
title: "${title}"
order: 60
${extra}sections:
  - id: body
    lines: ["${text}"]
`

const WIDENED = ['example-widen-a', 'example-widen-b', 'example-widen-c', 'example-widen-d']
const config = ({ never = '[example_kids]', pages, skip } = {}) => `${skip ? `more-commands:\n  skip: ${skip}\n` : ''}pages:
${pages ?? `  example-widen-a:
    permission: ""
  example-widen-b:
    permission: some.other.node
  example-widen-c:
    groups-any: [example_kids]
  example-widen-d:
    enabled: true
  example-gates:
    permission: ""
    enabled: true
  example-vip:
    permission: ""
`}never-admin:
  groups: ${never}
`

function writePages (dir) {
  handbookFile(dir, 'pages/example-admin.yml', adminPage('example-admin', 'Example admin notes', 'SECRETNOTES', 200))
  WIDENED.forEach((id, i) => handbookFile(dir, `pages/${id}.yml`,
    adminPage(id, `Notes ${'ABCD'[i]}`, 'SECRETWIDEN' + 'ABCD'[i], 210 + i)))
  // A server file that tries to turn the built-in admin page into a player page.
  handbookFile(dir, 'pages/admin-check.yml', playerPage('admin-check', 'Checking the Handbook', 'SECRETNOTES open to all'))
  handbookFile(dir, 'pages/example-gates.yml',
    playerPage('example-gates', 'Example gates', 'GATESTEXT', 'needs:\n  plugins: [ExampleGates]\n'))
  handbookFile(dir, 'pages/example-vip.yml', playerPage('example-vip', 'Example extras', 'VIPTEXT', 'permission: example.vip\n'))
  handbookFile(dir, 'pages/example-news.yml', playerPage('example-news', 'Example news', 'NEWSTEXT one. Try [/examplegone now].'))
  handbookFile(dir, 'pages/example-broken.yml', 'id: example-broken\ntier: player\ntitle: "Broken\nsections: [\n')
}

/** Everything the bot has been sent in chat since the last call to forget(). */
const chatText = b => b.chats.map(plain).join('\n')
const chatRaw = b => everything(b.chats)
const forget = b => { b.chats.length = 0; b.packets.length = 0 }

async function say (b, command, ms = 900) {
  forget(b)
  b.chat(command)
  await sleep(ms)
  return chatText(b)
}

/** Runs a command and returns the pages of the book it opened on the bot's screen, or null. */
async function openBook (b, command) {
  forget(b)
  b.chat(command)
  for (let i = 0; i < 60; i++) {
    const at = b.packets.findIndex(p => p.name === 'open_book')
    if (at >= 0) {
      for (let j = at - 1; j >= 0; j--) {
        const item = b.packets[j].data.contents ?? b.packets[j].data.item
        const content = item?.components?.find(c => c.type === 'written_book_content')
        if (content) return content.data.pages.map(p => simplify(p.content))
      }
      return null
    }
    await sleep(50)
  }
  return null
}

const menu = async b => { await say(b, '/help'); return [...b.chats] }
const buttons = lines => clicks(lines)
const topicButtons = lines => buttons(lines).filter(c => /^\/help (?!all$|book$)/.test(c.click.command ?? ''))
const bookText = pages => pages ? pages.map(plain).join('\n---\n') : ''

/** Looks for admin words in every way this player can get them: menu, topics, whole book, item and suggestions. */
async function adminLeaks (server, b) {
  const seen = []
  const lines = await menu(b)
  seen.push(['menu', everything(lines)])
  const all = await openBook(b, '/help all')
  seen.push(['book on screen', all ? everything(all) : ''])
  for (const id of ['example-admin', 'admin-check', ...WIDENED]) {
    const pages = await openBook(b, '/help ' + id)
    // The reply must be the same one a page that doesn't exist gets, and nothing may open.
    seen.push(['/help ' + id, pages ? 'OPENED ' + everything(pages) : ''])
    if (!/No topic called that/.test(chatText(b))) seen.push(['reply for ' + id, 'Admin pages: wrong reply ' + chatText(b)])
  }
  await say(b, '/help book')
  const items = await server.inventory(b.username)
  seen.push(['book item', everything(items)])
  const suggested = await b.tabComplete('/help ').catch(e => [{ match: 'tab failed ' + e.message }])
  seen.push(['suggestions', suggested.map(m => m.match ?? m).join(' ')])
  return {
    leaks: seen.flatMap(([where, text]) => marksIn(text).map(m => `${where}: ${m}`)),
    menu: lines,
    book: all,
    items,
    suggested: suggested.map(m => m.match ?? m)
  }
}

const handbooks = items => items.filter(i => i.book?.title === 'Handbook')
const groundBooks = async server => (await server.helper('ground')).filter(l => l.includes('WRITTEN_BOOK'))

// ---------------------------------------------------------------- a server with none of the soft dependencies

async function bare () {
  const dir = freshServer()
  const server = new Server(dir)
  await server.start()
  const { existsSync } = await import('node:fs')
  const configFile = dir + '/plugins/Handbook/config.yml'
  check('a first start writes the default config', existsSync(configFile) && /never-admin:/.test(readHandbookFile(dir, 'config.yml')))
  const b = await bot('BotBare')
  const log = () => server.log.join('\n')
  check('starts with no GriefPrevention or LanternGraves', /Enabling Handbook/.test(log()) &&
    !/(Exception|Error occurred|Could not load).*[Hh]andbook/.test(log()) && !/at com\.extantape\.handbook/.test(log()))
  const lines = await menu(b)
  const labels = topicButtons(lines).map(t => t.label)
  // The homes page (D365) teaches the game's own beds and respawn anchors, so it's the one page that needs nothing.
  check('bare: pages that need a missing plugin are not listed, and the homes page is',
    labels.length === 1 && labels[0] === '[Your home]' && topicButtons(lines)[0].click.command === '/help homes', plain(lines))
  const homes = bookText(await openBook(b, '/help homes'))
  check('bare: the homes page opens and teaches beds and respawn anchors', homes.startsWith('Your home') &&
    /bed/.test(homes) && /respawn anchor/.test(homes) && /glowstone/.test(homes) && !/—/.test(homes), homes)
  const keptHomes = everything(handbooks(await server.inventory('BotBare')).map(i => i.book))
  check('bare: a new player\'s book holds the homes page', /respawn anchor/.test(keptHomes), keptHomes.slice(0, 300))
  const consoleHelp = await server.ask('help', 1200)
  check('the console still gets the server\'s own help', consoleHelp.some(l => /Help: Index/.test(l)), consoleHelp.slice(0, 5).join(' | '))

  // ---- a config rule switches the homes page off like any other page
  const defaultConfig = readHandbookFile(dir, 'config.yml')
  handbookFile(dir, 'config.yml', defaultConfig.replace(/^pages: \{\}$/m, 'pages:\n  homes:\n    enabled: false'))
  await server.ask('handbook reload', 1200)
  const off = await menu(b)
  check('bare: a config rule hides the homes page', topicButtons(off).length === 0 && !/Your home/.test(plain(off)), plain(off))
  check('bare: the menu says there is nothing yet', /no Handbook topics/.test(plain(off)), plain(off))
  check('bare: /help homes then opens nothing', (await openBook(b, '/help homes')) === null && /No topic called that/.test(chatText(b)), chatText(b))

  // ---- a config.yml deleted after the first start is not quietly replaced by the default
  handbookFile(dir, 'pages/example-bare.yml', playerPage('example-bare', 'Example bare', 'BARETEXT'))
  await server.ask('handbook reload', 1200)
  check('control: with its config a page needing nothing is listed', /Example bare/.test(plain(await menu(b))))
  await quit(b)
  await server.stop()
  handbookFile(dir, 'config.yml', null)
  const from = await server.start()
  const again = await bot('BotBare')
  const restarted = server.log.slice(from).join('\n')
  check('a config.yml deleted later is not written again', !existsSync(configFile))
  check('a missing config.yml hides every page and the log says how to get it back',
    topicButtons(await menu(again)).length === 0 && /config\.yml is missing/.test(restarted) && /out of the Handbook jar/.test(restarted),
    restarted.split('\n').filter(l => /Handbook/.test(l)).join('\n'))
  const newcomer = await bot('BotBareNew')
  await sleep(1500)
  check('bare: no book is handed out when it would be empty', handbooks(await server.inventory('BotBareNew')).length === 0)
  await quit(newcomer)
  await quit(again)
  await server.stop()
}

// ---------------------------------------------------------------- the main server

async function main () {
  const dir = freshServer()
  addPlugin(dir, 'GriefPrevention')
  addPlugin(dir, 'LanternGraves')
  addStandIn(dir, 'Posse', ['circles'])
  // One command for everyone and one only operators may use, so the More commands page has both to sort.
  addStandIn(dir, 'ExampleTools', ['examplehelp', 'examplesecret=example.secretcmd'])
  handbookFile(dir, 'config.yml', config())
  writePages(dir)
  const { mkdirSync, writeFileSync } = await import('node:fs')
  mkdirSync(dir + '/plugins/LanternGraves', { recursive: true })
  writeFileSync(dir + '/plugins/LanternGraves/config.yml', 'disabled-worlds: [world_nether]\n')
  // GriefPrevention turns away a fourth player from one address, and every bot comes from this machine.
  mkdirSync(dir + '/plugins/GriefPreventionData', { recursive: true })
  writeFileSync(dir + '/plugins/GriefPreventionData/config.yml',
    'GriefPrevention:\n  MaxPlayersPerIpAddress: 40\n  Spam:\n    Enabled: false\n')
  const server = new Server(dir)
  await server.start()
  const ask = (c, ms) => server.ask(c, ms)
  const reload = async () => ask('handbook reload', 1200)
  const brokenLines = () => server.log.filter(l => /example-broken/.test(l) && /WARN/.test(l)).length
  check('a bad page file is logged once', brokenLines() === 1, brokenLines())

  await ask('lp creategroup example_staff')
  await ask('lp creategroup example_kids')
  await ask('lp creategroup example_kids_nested')
  await ask('lp group example_staff permission set handbook.admin true')
  await ask('lp group example_staff permission set posse.circles true')
  await ask('lp group example_kids_nested parent add example_kids')
  const bots = {}
  for (const name of ['BotAdmin', 'BotBlocked', 'BotKid', 'BotNested', 'BotOp', 'BotPlain']) bots[name] = await bot(name)
  const { BotAdmin, BotBlocked, BotKid, BotNested, BotOp, BotPlain } = bots
  for (const name of ['BotAdmin', 'BotBlocked', 'BotKid', 'BotNested']) await ask(`lp user ${name} parent add example_staff`)
  await ask('lp user BotBlocked permission set handbook.never-admin true')
  await ask('lp user BotKid parent add example_kids')
  await ask('lp user BotNested parent add example_kids_nested')
  await ask('lp user BotPlain permission set posse.circles true')
  await ask('op BotOp', 1500)

  // ---- the control: a real admin sees admin pages on screen, so the checks below can see them too
  const admin = await adminLeaks(server, BotAdmin)
  check('control: an admin sees admin pages in the menu', /Admin pages/.test(plain(admin.menu)) && /Example admin notes/.test(plain(admin.menu)), plain(admin.menu))
  check('control: an admin sees admin text in the book on screen', /SECRETNOTES/.test(bookText(admin.book)), bookText(admin.book))
  check('control: an admin is offered the admin topic as a suggestion', admin.suggested.includes('example-admin'), admin.suggested)
  const notes = await openBook(BotAdmin, '/help example-admin')
  check('control: /help opens an admin topic for an admin', /SECRETNOTES/.test(bookText(notes)))
  check('an admin\'s book item holds no admin text', handbooks(admin.items).length === 1 &&
    marksIn(everything(admin.items)).length === 0 && /Claim your land/.test(everything(admin.items)), everything(admin.items))

  // ---- everyone who must see none of it
  for (const [b, who] of [[BotBlocked, 'handbook.admin and handbook.never-admin'],
    [BotKid, 'handbook.admin and a never-admin group'], [BotNested, 'handbook.admin and a group inside a never-admin group'],
    [BotOp, 'op without handbook.admin'], [BotPlain, 'no admin permission']]) {
    const result = await adminLeaks(server, b)
    check(`${who}: no admin page anywhere`, result.leaks.length === 0, result.leaks.join('; '))
    check(`${who}: still gets player pages`, /Claim your land/.test(plain(result.menu)) && handbooks(result.items).length === 1, plain(result.menu))
    const why = (await ask('handbook why ' + b.username, 1200)).join('\n')
    check(`${who}: handbook why shows every admin page hidden`,
      ['example-admin', ...WIDENED].every(id => new RegExp(`${id}: hidden`).test(why)) && /admin-check: hidden/.test(why), why)
  }
  const whyKid = (await ask('handbook why BotKid', 1200)).join('\n')
  check('why names the group that blocks', /example-admin: hidden: never-admin group example_kids/.test(whyKid), whyKid)
  const who = (await ask('handbook who example-admin', 1200)).join('\n')
  check('handbook who lists only the real admin', /example-admin is shown to BotAdmin\./.test(who), who)

  // ---- config can't widen an admin page
  const checked = (await ask('handbook check', 1500)).join('\n')
  for (const id of WIDENED) {
    check(`widening ${id} is refused and reported`, new RegExp(`${id} \\[admin[^\\]]*\\] hidden, refused`).test(checked), checked)
    const forAdmin = await openBook(BotAdmin, '/help ' + id)
    const forPlain = await openBook(BotPlain, '/help ' + id)
    check(`widening ${id} shows it to nobody`, !forAdmin && !forPlain)
  }
  check('a page file turning the built-in admin page into a player page is refused',
    /admin-check \[file\] hidden/.test(checked) && !/SECRETNOTES open to all/.test(bookText(await openBook(BotPlain, '/help all'))) &&
    !/SECRETNOTES open to all/.test(bookText(await openBook(BotAdmin, '/help all'))), checked)
  check('check reports a command that is not there', /example-news\/body: names \/examplegone/.test(checked), checked)
  check('check reports the bad file', /example-broken \[file\] hidden/.test(checked), checked)

  // ---- widened player pages
  const plainMenu = plain(await menu(BotPlain))
  check('control: config can widen a player page', /Example extras/.test(plainMenu), plainMenu)
  check('a widened player page with a missing plugin stays hidden', !/Example gates/.test(plainMenu) &&
    !(await openBook(BotPlain, '/help example-gates')), plainMenu)
  check('a bad page file hides only its own page', /Example news/.test(plainMenu) && /Claim your land/.test(plainMenu) && !/Broken/.test(plainMenu), plainMenu)

  // ---- a permission check that throws
  for (const node of ['handbook.admin', 'handbook.never-admin', 'group.example_kids']) {
    await server.helper(`break BotAdmin ${node}`)
    const lines = await menu(BotAdmin)
    const all = await openBook(BotAdmin, '/help all')
    const one = await openBook(BotAdmin, '/help example-admin')
    check(`a check for ${node} that throws hides every admin page`,
      marksIn(everything(lines) + (all ? everything(all) : '')).length === 0 && !one && /Claim your land/.test(plain(lines)),
      plain(lines))
    await server.helper('fix BotAdmin')
  }
  await server.helper('break BotAdmin lanterngraves.use')
  const noGraves = plain(await menu(BotAdmin))
  check('a page permission check that throws hides that page only', !/If you die/.test(noGraves) && /Claim your land/.test(noGraves), noGraves)
  await server.helper('fix BotAdmin')
  check('control: with the checks fixed the admin pages are back', /Example admin notes/.test(plain(await menu(BotAdmin))))

  // ---- who may use handbook commands
  for (const b of [BotPlain, BotOp, BotKid]) {
    let got = ''
    for (const command of ['/handbook why BotAdmin', '/handbook who example-admin', '/handbook check', '/handbook reload',
      '/handbook admin', '/handbook:handbook why BotAdmin']) {
      await say(b, command, 700)
      got += chatRaw(b)
    }
    check(`${b.username} without handbook.manage is refused why, who, check, reload and admin`,
      !/is shown to|: shown|: hidden|ready,|reloaded/.test(got) && marksIn(got.replaceAll(/(example-admin|admin-check)(?=<--\[HERE\])/g, '')).filter(m => m !== 'example-admin' && m !== 'admin-check').length === 0 &&
      /Unknown|Incorrect/i.test(got), got)
  }
  await ask('lp user BotPlain permission set handbook.manage true', 1200)
  const managed = await say(BotPlain, '/handbook why BotKid', 1500)
  check('control: handbook.manage allows why', /claims: shown/.test(managed), managed)
  await say(BotPlain, '/handbook admin')
  check('handbook admin is refused to players, even managers', !/SECRETNOTES|== /.test(chatRaw(BotPlain)), chatRaw(BotPlain))
  check('handbook.manage alone shows no admin page', (await adminLeaks(server, BotPlain)).leaks.length === 0)
  // ---- handbook.manage never says anything about admin pages to someone who fails the admin locks
  await ask('lp user BotKid permission set handbook.manage true')
  await ask('lp user BotOp permission set handbook.manage true')
  await ask('lp user BotAdmin permission set handbook.manage true', 1200)
  const HIDDEN_FROM_THEM = /example-widen|example-broken|would widen|admin-approve|\[admin|\/handbook admin|handbook admin:/
  const pageCount = text => Number(text.match(/reloaded: (\d+) pages/)?.[1])
  const report = async b => {
    let got = ''
    for (const command of ['/handbook', '/handbook why BotAdmin', `/handbook why ${b.username}`,
      '/handbook why BotAdmin example-admin', '/handbook why BotAdmin admin-check', '/handbook why BotAdmin example-broken',
      '/handbook check', '/handbook who example-admin', '/handbook who admin-check', '/handbook who example-widen-a',
      '/handbook who example-broken', '/handbook who claims', '/handbook reload']) {
      await say(b, command, 1500)
      got += chatText(b) + '\n'
    }
    return got
  }
  // The server sends no reply at all when it has nothing to suggest, so a wait that runs out means nothing.
  const offered = async (b, typed) => (await b.tabComplete(typed).catch(e => {
    if (!/did not fire/.test(e.message)) throw e
    return []
  })).map(m => m.match ?? m).join(' ')
  const allowed = await report(BotAdmin)
  check('control: a manager who passes the admin lock gets admin pages in why, who, check and reload',
    /example-admin \[admin/.test(allowed) && /example-admin: shown/.test(allowed) &&
    /example-admin is shown to BotAdmin\./.test(allowed) && /example-broken \[file\]/.test(allowed), allowed)
  for (const [b, who] of [[BotPlain, 'no handbook.admin'], [BotOp, 'op without handbook.admin']]) {
    const got = await report(b)
    // The refusal repeats the id that was typed, the same as for a page that doesn't exist.
    const rest = got.replaceAll(/No page called [\w-]+\./g, '')
    check(`a manager with ${who} hears nothing about admin pages from why, who, check, reload or usage`,
      marksIn(rest).length === 0 && !HIDDEN_FROM_THEM.test(rest) && /No page called example-admin\./.test(got) &&
      /No page called admin-check\./.test(got) && /No page called example-broken\./.test(got) && /ready,/.test(got) &&
      /claims: shown/.test(got) && /claims is shown to /.test(got), got)
    check(`a manager with ${who}: reload counts fewer pages than an admin is told`,
      pageCount(got) > 0 && pageCount(got) < pageCount(allowed), `${pageCount(got)} and ${pageCount(allowed)}`)
    const tabs = [await offered(b, '/handbook '), await offered(b, '/handbook why '),
      await offered(b, '/handbook why BotAdmin '), await offered(b, '/handbook who ')]
    // Asked directly, the server also lists the word admin, a console-only command that a client's own command
    // list leaves out. It names no page, and running it is refused (checked below).
    check(`a manager with ${who}: handbook suggestions name no admin page`,
      /why/.test(tabs[0]) && /BotAdmin/.test(tabs[1]) && !/example-|admin-/i.test(tabs.join(' ')), tabs.join(' | '))
  }
  // ---- the never-admin block shuts why, who, check and reload: they name other players, worlds and groups
  await ask('lp user BotBlocked permission set handbook.manage true', 1200)
  for (const [b, who] of [[BotKid, 'a never-admin group'], [BotBlocked, 'handbook.never-admin']]) {
    let got = ''
    for (const command of ['/handbook', '/handbook why BotPlain', '/handbook who claims', '/handbook check',
      '/handbook reload', '/handbook:handbook why BotPlain']) {
      await say(b, command, 900)
      got += chatRaw(b)
    }
    check(`a manager under ${who} is refused why, who, check and reload`,
      !/is shown to|: shown|: hidden|ready,|reloaded|BotPlain in /.test(got) && /Unknown|Incorrect|can't use that/i.test(got), got)
    check(`a manager under ${who} is offered no handbook commands`, !/why|who|check/.test(await offered(b, '/handbook ')))
  }
  await ask('lp user BotBlocked permission unset handbook.manage')
  await ask('lp user BotAdmin permission unset handbook.manage')
  await ask('lp user BotOp permission unset handbook.manage')
  await ask('lp user BotKid permission unset handbook.manage')
  await ask('lp user BotPlain permission unset handbook.manage', 1200)
  const consoleAdmin = (await ask('handbook admin', 1500)).join('\n')
  check('the console can print admin pages as text', /SECRETNOTES/.test(consoleAdmin) && !/SECRETWIDEN/.test(consoleAdmin), consoleAdmin)

  // ---- /help clicks land where they say
  const lines = await menu(BotAdmin)
  const topics = topicButtons(lines)
  check('the menu lists topics as bracketed buttons with hover text',
    topics.length >= 6 && buttons(lines).every(c => /^\[.+\]$/.test(c.label) && c.hover), JSON.stringify(buttons(lines).map(c => c.label)))
  const wrong = []
  for (const t of topics) {
    const title = t.label.slice(1, -1)
    // Paper kicks a player who sends about ten commands in a burst, and the menu now has more topics than that.
    await sleep(1100)
    const pages = await openBook(BotAdmin, t.click.command)
    if (t.click.action !== 'run_command' || !pages || !plain(pages[0]).startsWith(title)) wrong.push(title)
  }
  check('each menu button opens its own topic', wrong.length === 0, wrong)
  check('Get your Handbook is the last button', buttons(lines).at(-1)?.label === '[Get your Handbook]' && buttons(lines).at(-1).click.command === '/help book')
  const full = await openBook(BotAdmin, '/help all')
  const bad = []
  const contents = []
  full.forEach((page, index) => {
    for (const c of clicks(page)) {
      if (c.click.action !== 'change_page') continue
      const to = full[c.click.page - 1]
      if (!to) { bad.push(`${c.label} goes to missing page ${c.click.page}`); continue }
      if (c.label === '[List]' && c.click.page !== 1) bad.push('List does not go to page 1')
      else if (c.label === '[Next]' && c.click.page <= index + 1) bad.push('Next goes backward')
      else if (c.label === '[Back]' && c.click.page >= index + 1) bad.push('Back goes forward')
      else if (!['[List]', '[Next]', '[Back]'].includes(c.label)) {
        contents.push(c.label)
        if (!plain(to).startsWith(c.label.slice(1, -1))) bad.push(`${c.label} lands on ${plain(to).slice(0, 40)}`)
      }
    }
  })
  check('every contents entry, Back, Next and List in the book lands on the right page',
    bad.length === 0 && contents.length === topics.length && /Click a topic/.test(plain(full[0])), bad.concat(contents).join('; '))
  const trust = await openBook(BotPlain, '/help claims-trust')
  const fill = clicks(trust).filter(c => c.click.action === 'suggest_command')
  check('command buttons fill the chat box and run nothing', fill.some(c => c.click.command === '/trust ') &&
    clicks(trust).every(c => c.click.action !== 'run_command' || c.click.command.startsWith('/help ')), JSON.stringify(fill))

  // ---- More commands: only what every player may use, the same list for everyone, admins included
  const listedIn = text => [...new Set([...text.matchAll(/\[\/([a-z0-9_-]+)\]/g)].map(m => m[1]))].sort()
  const moreFor = async b => {
    // The bots have just sent a burst of commands. Paper kicks a player who sends too many too fast.
    await sleep(5000)
    const pages = await openBook(b, '/help more-commands')
    return { pages, text: bookText(pages), names: pages ? listedIn(bookText(pages)) : [] }
  }
  const morePlain = await moreFor(BotPlain)
  check('More commands opens for a player and lists plugin commands for everyone',
    morePlain.pages && /^More things you can type/.test(morePlain.text) &&
    ['circles', 'examplehelp', 'grave', 'trust'].every(n => morePlain.names.includes(n)), morePlain.text)
  check('More commands lists an alias once, under the command\'s name', !morePlain.names.includes('graves'), morePlain.names.join(' '))
  const tabbed = (await BotOp.tabComplete('/example').catch(() => [])).map(m => m.match ?? m)
  check('control: an operator may use the admin stand-in command', tabbed.some(t => /examplesecret/.test(t)), tabbed)
  // Admin commands from the real plugins and the stand-in, and commands of the game and server.
  const ADMIN_COMMANDS = ['examplesecret', 'deleteclaim', 'deleteallclaims', 'adminclaims', 'ignoreclaims',
    'lanterngraves', 'handbook', 'help', 'lp', 'luckperms', 'op', 'gamemode', 'stop', 'tp', 'give', 'plugins', 'version']
  for (const b of [BotPlain, BotKid, BotBlocked, BotOp, BotAdmin]) {
    const m = b === BotPlain ? morePlain : await moreFor(b)
    const bad = m.names.filter(n => ADMIN_COMMANDS.includes(n))
    check(`${b.username}: More commands lists no admin command`, m.pages && bad.length === 0, bad.join(' ') || m.names.join(' '))
    check(`${b.username}: More commands lists the same as a plain player`, m.names.join(' ') === morePlain.names.join(' '), m.names.join(' '))
    check(`${b.username}: More commands buttons only fill the chat box`, clicks(m.pages ?? []).every(c =>
      c.click.action === 'change_page' || c.click.action === 'suggest_command' ||
      (c.click.action === 'run_command' && c.click.command.startsWith('/help '))), JSON.stringify(clicks(m.pages ?? [])))
  }
  check('More commands shows each plugin\'s own description', /\[\/circles\] stand-in/.test(morePlain.text) &&
    !/stand-in for admins/.test(morePlain.text), morePlain.text)
  handbookFile(dir, 'config.yml', config({ skip: '[circles, /GRAVE]' }))
  await reload()
  const skipped = await moreFor(BotPlain)
  check('the skip list leaves commands out', skipped.pages && !skipped.names.includes('circles') &&
    !skipped.names.includes('grave') && skipped.names.includes('examplehelp'), skipped.names.join(' '))
  handbookFile(dir, 'config.yml', config({ pages: '  more-commands:\n    enabled: false\n' }))
  await reload()
  check('a config rule switches More commands off', (await openBook(BotPlain, '/help more-commands')) === null &&
    !/More things you can type/.test(plain(await menu(BotPlain))))
  handbookFile(dir, 'config.yml', config())
  await reload()
  const whyPlain = (await ask('handbook why BotPlain', 1200)).join('\n')
  check('handbook why counts the commands and names none', /more-commands: shown/.test(whyPlain) &&
    !/examplesecret|examplehelp/.test(whyPlain), whyPlain)

  // ---- facts from the real plugins
  const claims = bookText(await openBook(BotPlain, '/help claims'))
  check('claim facts come from GriefPrevention', /golden shovel/.test(claims) && /stick/.test(claims) && /You have [\d,]+ claim blocks/.test(claims), claims)
  const more = bookText(await openBook(BotPlain, '/help claims-more'))
  check('claim block numbers are read', /started with [\d,]+ blocks/.test(more.replace(/\n/g, ' ')), more)
  check('the fast-changing block count is left out of the book item',
    !/You have [\d,]+ claim blocks/.test(everything(await server.inventory('BotPlain'))))
  const homesAbove = bookText(await openBook(BotPlain, '/help homes'))
  check('homes page opens with the plugins installed', /respawn anchor/.test(homesAbove), homesAbove)
  const above = bookText(await openBook(BotPlain, '/help graves'))
  check('graves page where graves are on', /In this world, what you would drop/.test(above) && !/Some worlds have graves/.test(above), above)
  await say(BotPlain, '/help book')
  const keptBook = async () => everything(handbooks(await server.inventory('BotPlain')).map(i => i.book))
  const kept = await keptBook()
  check('the kept book promises nothing about the world it was made in', /Some worlds have graves/.test(kept) && /falls into the void, it's gone/.test(kept) &&
    /Some worlds let you claim land/.test(kept) && !/In this world|This world has no|claim land in this world/.test(kept), kept.slice(0, 600))
  // Creative, so the fall from wherever the bot lands in the other world can't send it back by dying.
  await ask('gamemode creative BotPlain', 800)
  await ask('execute in minecraft:the_nether run tp BotPlain 0 100 0', 4000)
  const below = bookText(await openBook(BotPlain, '/help graves'))
  check('graves page where graves are off says things drop and the void keeps them', /This world has no graves/.test(below) && /falls into the void, it's gone/.test(below) && !/In this world, what you would drop/.test(below), below)
  const netherClaims = bookText(await openBook(BotPlain, '/help claims'))
  check('the claims page says so where claims are off', /can't claim land in this world/.test(netherClaims) && !/golden shovel/.test(netherClaims), netherClaims)
  check('the kept book says the same in a world without graves or claims', (await keptBook()) === kept)
  check('the homes page says the same in the Nether', bookText(await openBook(BotPlain, '/help homes')) === homesAbove)
  check('the kept book holds the homes page', /Your home/.test(kept) && /respawn anchor/.test(kept), kept.slice(0, 600))
  check('the kept book points to More commands and holds no list', /lists the ones you can use here/.test(kept) &&
    !/stand-in/.test(kept), kept.slice(0, 600))
  await ask('execute in minecraft:overworld run tp BotPlain 0 -60 0', 4000)
  await ask('gamemode survival BotPlain', 800)
  for (const b of Object.values(bots)) await quit(b)

  await bookTests(server, dir)
  await brokenConfig(server, dir, reload)
  const traces = server.log.filter(l => /at com\.extantape\.handbook\./.test(l))
  // The permission checks broken on purpose above belong to these pages. Any other failed check is a fault.
  const failed = server.log.map(l => l.match(/\[Handbook\].*A check for (\S+) failed/)?.[1]).filter(Boolean)
  const planned = ['example-admin', 'admin-check', 'graves', ...WIDENED]
  check('the only failed checks logged are the ones broken on purpose',
    failed.length > 0 && failed.every(id => planned.includes(id)), failed)
  check('nothing in Handbook failed', traces.every(l => !/Command|suggest/i.test(l)) &&
    !server.log.some(l => /A handbook command failed|\/help failed|suggestions failed/.test(l)), traces.slice(0, 5).join('\n'))
  await server.stop()
}

// ---------------------------------------------------------------- the book item

async function bookTests (server, dir) {
  const ask = (c, ms) => server.ask(c, ms)
  let b = await bot('BotBook')
  const inv = () => server.inventory('BotBook')
  const one = async () => handbooks(await inv())
  const first = await one()
  check('a new player is given one Handbook', first.length === 1, everything(await inv()).slice(0, 300))
  check('the book is titled, signed by the server, tattered and marked', first[0]?.book.author === 'The server' &&
    first[0].book.generation === 'TATTERED' && /handbook:book/.test(first[0].book.keys) && /handbook:stamp/.test(first[0].book.keys),
  everything(first).slice(0, 400))
  const again = await say(b, '/help book')
  check('asking again makes no second book', (await one()).length === 1 && /already have/.test(again), again)
  const copy = await server.helper(`copy BotBook ${first[0].where.split(' ')[1]}`)
  check('the book can\'t be copied by crafting', copy.includes('copy handbook AIR') && copy.includes('copy control WRITTEN_BOOK'), copy)
  const slot = () => one().then(list => Number(list[0].where.split(' ')[1]))
  await server.helper(`duplicate BotBook ${await slot()} 22`)
  await say(b, '/help book')
  check('an extra copy in the inventory is removed', (await one()).length === 1, everything(await one()).slice(0, 200))
  for (const [where, open] of [['cursor', null], ['grid', null]]) {
    await server.helper(`move BotBook ${await slot()} ${where}`)
    await say(b, '/help book')
    const now = await one()
    check(`a book on the ${where === 'grid' ? 'crafting grid' : 'cursor'} counts as held`, now.length === 1 && now[0].where.startsWith(where), everything(now.map(i => i.where)))
    await quit(b)
    b = await bot('BotBook')
    if ((await one()).length === 0) await say(b, '/help book')
    check(`after rejoining there is still at most one book (${where})`, (await one()).length === 1, everything((await inv()).map(i => i.where)))
    const left = await groundBooks(server)
    check(`nothing was left on the ground (${where})`, left.length === 0, left.join('\n').slice(0, 200))
    await ask('kill @e[type=item]')
  }
  for (const screen of ['table', 'anvil']) {
    const from = await slot()
    await server.helper(screen + ' BotBook')
    await sleep(500)
    await server.helper(`top BotBook ${from} ${screen === 'table' ? 1 : 0}`)
    await say(b, '/help book')
    const now = await one()
    check(`a book in an open ${screen} counts as held`, now.length === 1 && now[0].where.startsWith('grid'), everything(now.map(i => i.where)))
    await quit(b)
    b = await bot('BotBook')
    if ((await one()).length === 0) await say(b, '/help book')
    await ask('kill @e[type=item]')
  }

  // ---- a copy in a chest is not the player's to lose
  const inChest = async () => (await server.helper('chestinv BotBook')).filter(l => l.startsWith('chest '))
  await server.helper(`chest BotBook ${await slot()}`)
  await sleep(500)
  await say(b, '/help book')
  check('/help book leaves a copy in an open chest alone', (await inChest()).includes('chest WRITTEN_BOOK x1') &&
    (await one()).filter(i => !i.where.startsWith('grid')).length === 1, [await inChest(), (await one()).map(i => i.where)])
  await server.helper(`chest BotBook ${await slot()}`)
  await sleep(500)
  await ask('kill BotBook', 5000)
  check('dying with a chest open leaves the chest\'s copy alone', (await inChest()).includes('chest WRITTEN_BOOK x1') &&
    (await one()).length === 1, [await inChest(), (await one()).map(i => i.where)])
  await ask('kill @e[type=item]')

  // ---- thrown away
  await server.helper(`drop BotBook ${await slot()}`)
  await sleep(500)
  check('a thrown Handbook doesn\'t lie on the ground', (await one()).length === 0 && (await groundBooks(server)).length === 0)
  await server.helper('clear BotBook')
  await ask('give BotBook cobblestone 1', 800)
  await server.helper(`drop BotBook ${(await inv())[0].where.split(' ')[1]}`)
  await sleep(500)
  check('control: other thrown things do lie on the ground', (await server.helper('ground')).some(l => /COBBLESTONE/.test(l)))
  await ask('kill @e[type=item]')
  await say(b, '/help book')
  check('after throwing it away it can be had again', (await one()).length === 1)

  // ---- full inventory
  await server.helper('clear BotBook')
  await server.helper('fill BotBook')
  await ask('kill @e[type=item]')
  const full = await say(b, '/help book')
  check('a full inventory is refused with a message', /inventory is full/i.test(full), full)
  check('with a full inventory nothing is given or dropped', (await one()).length === 0 && (await groundBooks(server)).length === 0 &&
    (await inv()).filter(i => i.type === 'COBBLESTONE').length === 36)
  await server.helper('clear BotBook')
  await say(b, '/help book')
  check('with room again the book is given', (await one()).length === 1)

  // ---- a stale book is swapped where it is
  const news = text => handbookFile(dir, 'pages/example-news.yml', playerPage('example-news', 'Example news', text))
  await server.helper(`move BotBook ${await slot()} 20`)
  await quit(b)
  news('NEWSTEXT two.')
  await ask('handbook reload', 1500)
  b = await bot('BotBook')
  let now = await one()
  check('join swaps a stale book in its slot', now.length === 1 && now[0].where === 'slot 20' && /NEWSTEXT two/.test(everything(now)), everything(now.map(i => i.where)))
  news('NEWSTEXT three.')
  await ask('handbook reload', 1500)
  let rule = await ask('gamerule keep_inventory true', 1000)
  if (rule.some(l => /Incorrect|Unknown/.test(l))) rule = await ask('gamerule keepInventory true', 1000)
  await ask('kill BotBook', 4000)
  now = await one()
  check('respawn swaps a stale book in its slot', now.length === 1 && now[0].where === 'slot 20' && /NEWSTEXT three/.test(everything(now)),
    rule.join(' ') + everything(now.map(i => i.where)))
  await ask('gamerule keep_inventory false', 800)
  await ask('gamerule keepInventory false', 800)

  // ---- dying: one book afterwards, none on the ground, none in a grave
  for (const where of ['slot', 'cursor', 'grid', 'table']) {
    await server.helper('clear BotBook')
    await say(b, '/help book')
    await ask('xp set BotBook 0 levels', 500)
    if (where === 'table') {
      const from = await slot()
      await server.helper('table BotBook')
      await sleep(500)
      await server.helper(`top BotBook ${from} 1`)
    } else if (where !== 'slot') await server.helper(`move BotBook ${await slot()} ${where}`)
    const mark = server.log.length
    await ask('kill BotBook', 5000)
    now = await one()
    const graves = server.log.slice(mark).filter(l => /Grave .* for BotBook/.test(l))
    check(`dying with only the book (${where}): one book after respawn`, now.length === 1, everything((await inv()).map(i => i.where)))
    check(`dying with only the book (${where}): no grave takes it and none is on the ground`,
      graves.length === 0 && (await groundBooks(server)).length === 0, graves.join('\n'))
  }
  await server.helper('clear BotBook')
  await say(b, '/help book')
  await ask('give BotBook cobblestone 3', 800)
  const mark = server.log.length
  await ask('kill BotBook', 5000)
  const grave = server.log.slice(mark).find(l => /Grave .* for BotBook/.test(l)) ?? ''
  check('control: other things still go to the grave, without the book', /: 3 items/.test(grave) && (await one()).length === 1, grave)

  // ---- a player who loses a page loses it from the book too
  await ask('lp user BotBook permission set example.vip true', 1200)
  handbookFile(dir, 'config.yml', config({ pages: '  example-vip:\n    permission: example.vip\n' }))
  await ask('handbook reload', 1500)
  await say(b, '/help book')
  check('control: the book holds a page this player may see', /VIPTEXT/.test(everything(await one())))
  await ask('lp user BotBook permission unset example.vip', 1200)
  await quit(b)
  b = await bot('BotBook')
  check('rejoin removes a page the player lost', !/VIPTEXT/.test(everything(await one())) && (await one()).length === 1)

  // ---- a world rule follows the book's holder into another world
  handbookFile(dir, 'config.yml', config({ pages: '  example-news:\n    hide-in-worlds: [world_nether]\n' }))
  await ask('handbook reload', 1500)
  await say(b, '/help book')
  check('control: the book holds a page shown in this world', /NEWSTEXT/.test(everything(await one())))
  await ask('gamemode creative BotBook', 800)
  await ask('execute in minecraft:the_nether run tp BotBook 0 100 0', 4000)
  check('changing world brings the book up to date', !/NEWSTEXT/.test(everything(await one())) && (await one()).length === 1,
    everything(await one()).slice(0, 300))
  await ask('execute in minecraft:overworld run tp BotBook 0 -60 0', 4000)
  check('coming back brings the page back', /NEWSTEXT/.test(everything(await one())) && (await one()).length === 1)
  await ask('gamemode survival BotBook', 800)
  await quit(b)
}

// ---------------------------------------------------------------- broken config

async function brokenConfig (server, dir, reload) {
  const ask = (c, ms) => server.ask(c, ms)
  const admin = await bot('BotAdmin')
  const titles = async () => topicButtons(await menu(admin)).map(c => c.label)
  const noAdmin = async () => {
    const lines = await menu(admin)
    const all = await openBook(admin, '/help all')
    return marksIn(everything(lines) + (all ? everything(all) : '')).length === 0 && !(await openBook(admin, '/help example-admin'))
  }

  handbookFile(dir, 'config.yml', config({ pages: '' }))
  await reload()
  check('control: with a good config the admin pages show', (await titles()).includes('[Example admin notes]'), await titles())

  handbookFile(dir, 'config.yml', 'pages:\n  claims:\n    enabled: false\n   broken: [\n')
  await reload()
  let list = await titles()
  check('a config that can\'t be read hides ruled pages and every admin page', await noAdmin() && !list.includes('[Claim your land]'), list)
  check('with a broken config no page at all is shown', list.length === 0, list)
  check('check says the config can\'t be read', (await ask('handbook check', 1500)).some(l => /config\.yml can't/.test(l)))

  handbookFile(dir, 'config.yml', null)
  await reload()
  check('a missing config after a reload also hides everything', await noAdmin() && (await titles()).length === 0)

  handbookFile(dir, 'config.yml', 'pages:\n  claims:\n    enabeld: false\n  example-admin/body:\n    colour: red\n')
  await reload()
  list = await titles()
  check('one bad rule hides the page it is for', !list.includes('[Claim your land]') && list.includes('[Share your land]'), list)
  check('a bad rule on part of an admin page hides that page', !list.includes('[Example admin notes]') && !(await openBook(admin, '/help example-admin')), list)

  handbookFile(dir, 'config.yml', 'never-admin:\n  groups: example_kids\n  surprise: true\n')
  await reload()
  list = await titles()
  check('an unreadable never-admin part hides every admin page and leaves player pages', await noAdmin() && list.includes('[Claim your land]'), list)
  await quit(admin)
}

try {
  if (!process.env.HANDBOOK_TEST_ONLY || process.env.HANDBOOK_TEST_ONLY === 'bare') await bare()
  if (!process.env.HANDBOOK_TEST_ONLY || process.env.HANDBOOK_TEST_ONLY === 'main') await main()
} catch (e) {
  check('the run finished', false, e.stack)
}
summary()
cleanUp()
process.exit(process.exitCode ?? 0)
