import type { Alerte, Capteur, EtatIntervention, Evenement, Role, Serre, StatutSerre } from '../api/types'

export const CAPTEURS: Record<Capteur, { nom: string; unite: string }> = {
  temperature: { nom: 'Température', unite: '°C' },
  humiditeAir: { nom: "Humidité de l'air", unite: '%' },
  humiditeSol: { nom: 'Humidité du sol', unite: '%' },
}
export const CLES = Object.keys(CAPTEURS) as Capteur[]
const infoCapteur = (c: string | null) => CAPTEURS[c as Capteur] ?? { nom: c ?? 'Capteur', unite: '' }

export const STATUTS: Record<StatutSerre, string> = {
  NORMAL: 'Normale',
  ALERTE: 'En alerte',
  INACTIF: 'Inactive',
}
export const ETATS: Record<EtatIntervention, string> = {
  CREEE: 'À affecter',
  AFFECTEE: 'Affectée',
  EN_COURS: 'En cours',
  CLOTUREE: 'Clôturée',
}
export const ROLES: Record<Role, string> = { ADMINISTRATEUR: 'Administrateur', TECHNICIEN: 'Technicien' }

/** EQUIPE_1 devient « Équipe 1 » */
export const nomEquipe = (e: string | null) =>
  e ? e.replace(/^EQUIPE_/, 'Équipe ').replaceAll('_', ' ') : '–'
export const nomSerre = (s: Pick<Serre, 'id' | 'nom'>) => s.nom ?? s.id
export const nomDe = (serres: Serre[], id: string) => serres.find((s) => s.id === id)?.nom ?? id

const nombre = new Intl.NumberFormat('fr-FR', { minimumFractionDigits: 1, maximumFractionDigits: 1 })
export const fmt = (v: number | null | undefined) => (v == null ? '–' : nombre.format(v))

const date = new Intl.DateTimeFormat('fr-FR', {
  day: '2-digit',
  month: '2-digit',
  hour: '2-digit',
  minute: '2-digit',
  second: '2-digit',
})
export const fmtDate = (iso: string | null) => (iso ? date.format(new Date(iso)) : '–')

export function ilYA(iso: string | null) {
  if (!iso) return 'jamais'
  const s = Math.max(0, Math.round((Date.now() - new Date(iso).getTime()) / 1000))
  if (s < 60) return `il y a ${s} s`
  if (s < 3600) return `il y a ${Math.floor(s / 60)} min`
  if (s < 86400) return `il y a ${Math.floor(s / 3600)} h`
  return `il y a ${Math.floor(s / 86400)} j`
}

/** Date locale au format du serveur, sans fuseau : 2026-12-13T10:30:00 */
export function isoLocal(d: Date) {
  const p = (n: number) => String(n).padStart(2, '0')
  return `${d.getFullYear()}-${p(d.getMonth() + 1)}-${p(d.getDate())}T${p(d.getHours())}:${p(d.getMinutes())}:${p(d.getSeconds())}`
}
export const ilYaHeures = (h: number) => isoLocal(new Date(Date.now() - h * 3600000))

/**
 * Le serveur donne la valeur et les seuils dans une phrase :
 * « valeur 35.3, seuils 10.0 a 35.0 ». Si la phrase change, on renvoie null
 * et l'interface affiche simplement le message d'origine.
 */
function lireSeuils(message: string | null) {
  const n = '(-?\\d+(?:[.,]\\d+)?)'
  const r = message?.match(new RegExp(`valeur\\s+${n},?\\s+seuils\\s+${n}\\s+[aà]\\s+${n}`, 'i'))
  if (!r) return null
  const [valeur, min, max] = r.slice(1).map((x) => Number(x.replace(',', '.')))
  return { valeur, min, max }
}

export function decrireAlerte(a: Alerte): string {
  const { nom, unite } = infoCapteur(a.capteur)
  if (a.type === 'AGENT_INACTIF') return 'Agent inactif, plus aucun message reçu'
  if (a.type === 'CAPTEUR_DEFAILLANT') return `Capteur en panne : ${nom.toLowerCase()}`
  const s = lireSeuils(a.message)
  if (!s) return `${nom} hors seuil${a.message ? ` : ${a.message}` : ''}`
  return `${nom} ${s.valeur > s.max ? 'trop élevée' : 'trop basse'}, ${fmt(s.valeur)} ${unite} (plage normale : ${fmt(s.min)} à ${fmt(s.max)})`
}

const EVENEMENTS: Record<string, string> = {
  IDENTIFICATION: 'Agent connecté',
  DEPASSEMENT_SEUIL: 'Seuil dépassé',
  RETOUR_NORMAL: 'Retour à la normale',
  CAPTEUR_DEFAILLANT: 'Capteur en panne',
  CAPTEUR_REPARE: 'Capteur réparé',
  EVENEMENT_CONFIGURE: 'Événement',
}
export function decrireEvenement(e: Evenement): string {
  if (e.type === 'EVENEMENT_CONFIGURE' && e.message) return e.message
  const titre = EVENEMENTS[e.type] ?? e.type
  return e.capteur ? `${titre} : ${infoCapteur(e.capteur).nom.toLowerCase()}` : titre
}

export type Niveau = 'ok' | 'haut' | 'bas' | 'seuil' | 'panne' | 'absent'
export const NIVEAUX: Record<Niveau, string> = {
  ok: 'Normal',
  haut: 'Trop élevé',
  bas: 'Trop bas',
  seuil: 'Hors seuil',
  panne: 'Capteur en panne',
  absent: 'Aucune mesure',
}
/** L'état d'un capteur vient du serveur (pannes et alertes ouvertes), jamais d'un calcul de l'interface. */
export function niveau(serre: Serre, capteur: Capteur, alertesOuvertes: Alerte[]): Niveau {
  if (serre.capteursEnPanne?.includes(capteur)) return 'panne'
  if (serre.valeurs?.[capteur] == null) return 'absent'
  const a = alertesOuvertes.find(
    (x) => x.serreId === serre.id && x.type === 'SEUIL_DEPASSE' && x.capteur === capteur,
  )
  if (!a) return 'ok'
  const s = lireSeuils(a.message)
  return !s ? 'seuil' : s.valeur > s.max ? 'haut' : 'bas'
}
