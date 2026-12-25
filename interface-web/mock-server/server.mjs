// Serveur SIMULÉ : imite l'API du serveur central Java décrite dans serveur/API.md.
// Il sert à travailler sur l'interface quand le vrai serveur n'est pas disponible.
// Aucune dépendance : `node mock-server/server.mjs`.
import http from 'node:http'
import { randomUUID } from 'node:crypto'

const PORT = Number(process.env.PORT ?? 8080)
const PERIODE = 5000 // rythme des agents
const DELAI_INACTIVITE = 15000
const SEUILS = { temperature: [10, 35], humiditeAir: [40, 85], humiditeSol: [30, 80] }
const CAPTEURS = Object.keys(SEUILS)

const iso = (d = new Date()) => {
  const p = (n) => String(n).padStart(2, '0')
  return `${d.getFullYear()}-${p(d.getMonth() + 1)}-${p(d.getDate())}T${p(d.getHours())}:${p(d.getMinutes())}:${p(d.getSeconds())}`
}
const arrondi = (v) => Math.round(v * 10) / 10

// ---------- État ----------
const EQUIPES = ['EQUIPE_1', 'EQUIPE_2', 'EQUIPE_3']
const comptes = new Map([
  ['admin', { motDePasse: 'admin123', role: 'ADMINISTRATEUR' }],
  ['technicien', { motDePasse: 'tech123', role: 'TECHNICIEN' }],
])
const sessions = new Map() // jeton -> nom
const alertes = []
const evenements = []
const interventions = []
const demarrage = Date.now()

const serres = [
  ['SERRE_01', 'Serre des tomates', 'Agadir', 500, 'normal'],
  ['SERRE_02', 'Serre des fraises', 'Kenitra', 350, 'canicule'],
  ['SERRE_03', 'Serre des poivrons', 'Agadir', 420, 'secheresse'],
  ['SERRE_04', 'Serre des concombres', 'Berkane', 600, 'panneCapteur'],
  ['SERRE_05', 'Serre des melons', 'Berkane', 750, 'coupures'],
  ['SERRE_06', null, null, null, 'horsLigne'],
].map(([id, nom, site, surface, scenario], i) => {
  const mesures = []
  const fin = scenario === 'horsLigne' ? demarrage - 40 * 60000 : demarrage
  for (let t = demarrage - 24 * 3600000; t < fin; t += 60000) {
    const d = new Date(t)
    const jour = Math.sin(((d.getHours() + d.getMinutes() / 60 - 8) / 24) * 2 * Math.PI)
    mesures.push({
      reception: iso(d), date: iso(d), serreId: id,
      temperature: arrondi(24 + jour * 5 + Math.random() * 1.2 + i * 0.2),
      humiditeAir: arrondi(62 - jour * 9 + Math.random() * 3),
      humiditeSol: arrondi(55 + Math.sin(t / 9e6 + i) * 4 + Math.random()),
    })
  }
  const { temperature, humiditeAir, humiditeSol, reception } = mesures.at(-1)
  return {
    id, nom, site, surface, scenario, mesures, statut: 'NORMAL', capteursEnPanne: [],
    valeurs: { temperature, humiditeAir, humiditeSol }, dernierMessage: reception, contact: new Date(reception).getTime(),
  }
})

const evenement = (s, type, capteur = null, valeur = null, message = null) =>
  evenements.push({ reception: iso(), date: iso(), serreId: s.id, type, capteur, valeur, message })

const alerteOuverte = (s, type, capteur) => alertes.find((a) => a.serreId === s.id && a.type === type && a.capteur === capteur && !a.fin)
const ouvrir = (s, type, capteur, message) => {
  if (alerteOuverte(s, type, capteur)) return false
  alertes.push({ numero: alertes.length + 1, serreId: s.id, type, capteur, message, debut: iso(), fin: null })
  return true
}
const fermer = (s, type, capteur) => {
  const a = alerteOuverte(s, type, capteur)
  if (a) a.fin = iso()
  return !!a
}

// ---------- Simulation des agents ----------
const cycle = () => {
  const t = Date.now() - demarrage
  for (const s of serres) {
    const emet = s.scenario !== 'horsLigne' && !(s.scenario === 'coupures' && Math.floor(t / 60000) % 2 === 1)
    if (emet) {
      const chaud = s.scenario === 'canicule' && Math.floor(t / 90000) % 2 === 0
      const cible = { temperature: chaud ? 40 : 26, humiditeAir: chaud ? 46 : 61, humiditeSol: s.scenario === 'secheresse' ? 20 : 54 }
      for (const c of CAPTEURS) s.valeurs[c] = arrondi(s.valeurs[c] + (cible[c] - s.valeurs[c]) * 0.25 + Math.random() - 0.5)
      if (s.scenario === 'panneCapteur' && !s.capteursEnPanne.length) {
        s.capteursEnPanne = ['humiditeAir']
        evenement(s, 'CAPTEUR_DEFAILLANT', 'humiditeAir')
        ouvrir(s, 'CAPTEUR_DEFAILLANT', 'humiditeAir', 'capteur en panne')
      }
      const m = { reception: iso(), date: iso(), serreId: s.id }
      for (const c of CAPTEURS) {
        const v = s.capteursEnPanne.includes(c) ? null : s.valeurs[c]
        m[c] = v
        if (v === null) continue
        const [min, max] = SEUILS[c]
        if (v < min || v > max) {
          if (ouvrir(s, 'SEUIL_DEPASSE', c, `valeur ${v.toFixed(1)}, seuils ${min.toFixed(1)} a ${max.toFixed(1)}`)) evenement(s, 'DEPASSEMENT_SEUIL', c, v)
        } else if (fermer(s, 'SEUIL_DEPASSE', c)) evenement(s, 'RETOUR_NORMAL', c, v)
      }
      s.mesures.push(m)
      s.dernierMessage = iso()
      s.contact = Date.now()
      if (fermer(s, 'AGENT_INACTIF', null)) evenement(s, 'IDENTIFICATION')
      if (s.id === 'SERRE_01' && Math.random() < 0.04) evenement(s, 'EVENEMENT_CONFIGURE', null, null, 'Ouverture de la porte principale')
    } else if (Date.now() - s.contact > DELAI_INACTIVITE) {
      ouvrir(s, 'AGENT_INACTIF', null, 'aucun message recu')
    }
    s.statut = alerteOuverte(s, 'AGENT_INACTIF', null) ? 'INACTIF' : alertes.some((a) => a.serreId === s.id && !a.fin) ? 'ALERTE' : 'NORMAL'
  }
}
for (const s of serres) if (s.nom) evenement(s, 'IDENTIFICATION')
cycle()
setInterval(cycle, PERIODE)

const creer = (serreId, description) => {
  const i = { numero: interventions.length + 1, serreId, description, etat: 'CREEE', equipe: null, creation: iso(), dernierChangement: iso() }
  interventions.push(i)
  return i
}
creer('SERRE_03', "Vérifier la pompe d'irrigation")
Object.assign(creer('SERRE_04', "Remplacer le capteur d'humidité"), { etat: 'AFFECTEE', equipe: 'EQUIPE_3' })

// ---------- HTTP ----------
class Erreur extends Error { constructor(code, message) { super(message); this.code = code } }
const exiger = (ok, code, message) => { if (!ok) throw new Erreur(code, message) }
const trouverSerre = (id) => { const s = serres.find((x) => x.id === id); exiger(s, 404, `Serre inconnue : ${id}`); return s }
const trouverIntervention = (n) => { const i = interventions.find((x) => String(x.numero) === n); exiger(i, 404, `Intervention inconnue : ${n}`); return i }
const vue = ({ id, nom, site, surface, statut, valeurs, capteursEnPanne, dernierMessage }) => ({ id, nom, site, surface, statut, valeurs, capteursEnPanne, dernierMessage })
const contient = (texte, q) => !q || (texte ?? '').toLowerCase().includes(q.toLowerCase())
const uneHeure = () => iso(new Date(Date.now() - 3600000))
const periode = (liste, champ, q, defaut = '') => {
  const depuis = q.get('depuis') ?? defaut, jusqua = q.get('jusqua') ?? '9999'
  return liste.filter((x) => x[champ] >= depuis && x[champ] <= jusqua)
}
const deSerre = (liste, q) => { const s = q.get('serre'); if (s) trouverSerre(s); return s ? liste.filter((x) => x.serreId === s) : liste }
const occupee = (equipe) => interventions.some((i) => i.equipe === equipe && ['AFFECTEE', 'EN_COURS'].includes(i.etat))
const avancer = (i, attendu, nouveau, plus = {}) => {
  exiger(i.etat === attendu, 409, `Intervention ${i.numero} : étape impossible, elle est à l'état ${i.etat}`)
  Object.assign(i, { etat: nouveau, dernierChangement: iso() }, plus)
  return i
}

const routes = [
  ['POST', '/connexion', ({ corps }) => {
    const c = comptes.get(corps.nom)
    exiger(c && c.motDePasse === corps.motDePasse, 401, 'Nom ou mot de passe incorrect')
    const jeton = randomUUID()
    sessions.set(jeton, corps.nom)
    return { jeton, nom: corps.nom, role: c.role, expiration: iso(new Date(Date.now() + 8 * 3600000)) }
  }],
  ['POST', '/deconnexion', ({ jeton }) => { sessions.delete(jeton) }],
  ['GET', '/serres', ({ q }) => serres.filter((s) => contient(s.id, q.get('id')) && contient(s.site, q.get('site')) && (!q.get('statut') || s.statut === q.get('statut'))).map(vue)],
  ['GET', '/serres/:x', ({ x }) => vue(trouverSerre(x))],
  ['GET', '/serres/:x/mesures', ({ x, q }) => periode(trouverSerre(x).mesures, 'reception', q, uneHeure())],
  ['GET', '/serres/:x/statistiques', ({ x, q }) => {
    const l = periode(trouverSerre(x).mesures, 'reception', q)
    const capteurs = {}
    for (const c of CAPTEURS) {
      const v = l.map((m) => m[c]).filter((n) => n !== null)
      if (v.length) capteurs[c] = { min: Math.min(...v), max: Math.max(...v), moyenne: arrondi(v.reduce((a, b) => a + b, 0) / v.length) }
    }
    return { serreId: x, nombreMesures: l.length, capteurs, nombreAlertes: alertes.filter((a) => a.serreId === x).length, nombreInterventions: interventions.filter((i) => i.serreId === x).length }
  }],
  ['GET', '/alertes', ({ q }) => deSerre(alertes, q).filter((a) => q.get('ouvertes') !== 'true' || !a.fin)],
  ['GET', '/evenements', ({ q }) => periode(deSerre(evenements, q), 'reception', q, uneHeure())],
  ['GET', '/interventions', ({ q }) => deSerre(interventions, q).filter((i) => !q.get('etat') || i.etat === q.get('etat'))],
  ['POST', '/interventions', ({ corps }) => {
    exiger(corps.serreId && corps.description?.trim(), 400, 'Champs obligatoires : serreId, description')
    trouverSerre(corps.serreId)
    return creer(corps.serreId, corps.description.trim())
  }],
  ['POST', '/interventions/:x/affectation', ({ x, corps }) => {
    const i = trouverIntervention(x)
    exiger(EQUIPES.includes(corps.equipe), 400, `Équipe inconnue : ${corps.equipe}`)
    exiger(i.etat !== 'CREEE' || !occupee(corps.equipe), 409, `${corps.equipe} est déjà occupée`)
    return avancer(i, 'CREEE', 'AFFECTEE', { equipe: corps.equipe })
  }, true],
  ['POST', '/interventions/:x/prise-en-charge', ({ x }) => avancer(trouverIntervention(x), 'AFFECTEE', 'EN_COURS')],
  ['POST', '/interventions/:x/cloture', ({ x }) => avancer(trouverIntervention(x), 'EN_COURS', 'CLOTUREE')],
  ['GET', '/equipes-libres', () => EQUIPES.filter((e) => !occupee(e))],
  ['GET', '/export/:x', ({ x, q }) => {
    const sources = { mesures: [serres.flatMap((s) => s.mesures), 'reception'], alertes: [alertes, 'debut'], interventions: [interventions, 'creation'] }
    exiger(sources[x], 404, `Export inconnu : ${x}`)
    const l = periode(deSerre(sources[x][0], q), sources[x][1], q)
    return { csv: [Object.keys(l[0] ?? {}).join(';'), ...l.map((o) => Object.values(o).map((v) => (v === null ? '' : `"${String(v).replaceAll('"', '""')}"`)).join(';'))].join('\r\n') }
  }],
  ['GET', '/utilisateurs', () => Object.fromEntries([...comptes].map(([n, c]) => [n, c.role])), true],
  ['PUT', '/utilisateurs/:x', ({ x, corps }) => {
    exiger(corps.motDePasse && ['ADMINISTRATEUR', 'TECHNICIEN'].includes(corps.role), 400, 'Champs obligatoires : motDePasse, role')
    comptes.set(x, { motDePasse: corps.motDePasse, role: corps.role })
  }, true],
].map(([methode, chemin, action, admin]) => ({ methode, action, admin, chemin, motif: new RegExp(`^/api${chemin.replace(':x', '([^/]+)')}$`) }))

http.createServer(async (req, res) => {
  const repondre = (code, texte = '', type = 'application/json') => {
    res.writeHead(code, {
      'Content-Type': `${type}; charset=utf-8`, 'Access-Control-Allow-Origin': '*',
      'Access-Control-Allow-Headers': 'Content-Type, Authorization', 'Access-Control-Allow-Methods': 'GET, POST, PUT, OPTIONS',
    })
    res.end(texte)
  }
  try {
    if (req.method === 'OPTIONS') return repondre(204)
    const url = new URL(req.url, 'http://localhost')
    const possibles = routes.filter((r) => r.motif.test(url.pathname))
    exiger(possibles.length, 404, 'Adresse inconnue')
    const route = possibles.find((r) => r.methode === req.method)
    exiger(route, 405, 'Méthode HTTP non autorisée')
    const jeton = req.headers.authorization?.replace('Bearer ', '')
    const compte = comptes.get(sessions.get(jeton))
    exiger(route.chemin === '/connexion' || compte, 401, 'Session absente ou expirée')
    exiger(!route.admin || compte.role === 'ADMINISTRATEUR', 403, 'Réservé aux administrateurs')
    let texte = ''
    for await (const morceau of req) texte += morceau
    let corps = {}
    try { corps = texte ? JSON.parse(texte) ?? {} : {} } catch { throw new Erreur(400, 'JSON incorrect') }
    const r = route.action({ corps, jeton, q: url.searchParams, x: decodeURIComponent(url.pathname.match(route.motif)[1] ?? '') })
    if (r === undefined) repondre(204)
    else if (r.csv !== undefined) repondre(200, r.csv, 'text/csv')
    else repondre(route.chemin === '/interventions' && req.method === 'POST' ? 201 : 200, JSON.stringify(r))
  } catch (e) {
    if (!(e instanceof Erreur)) console.error(e)
    repondre(e.code ?? 500, JSON.stringify({ erreur: e instanceof Erreur ? e.message : 'Erreur interne' }))
  }
}).listen(PORT, () => console.log(`Serveur simulé : http://localhost:${PORT}/api`))
