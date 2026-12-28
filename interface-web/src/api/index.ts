// Une fonction par adresse du serveur. Si l'API change, c'est ici qu'on l'adapte.
import { requete, telecharger } from './client'
import type {
  Alerte,
  Evenement,
  Intervention,
  Mesure,
  Role,
  Serre,
  Session,
  Statistiques,
  TypeExport,
} from './types'

const parametres = (p: Record<string, string | boolean | undefined>) => {
  const q = new URLSearchParams()
  for (const [cle, valeur] of Object.entries(p)) if (valeur) q.set(cle, String(valeur))
  return q.size ? `?${q}` : ''
}
const e = encodeURIComponent
type Signal = AbortSignal | undefined

export const api = {
  connexion: (nom: string, motDePasse: string) => requete<Session>('POST', '/connexion', { nom, motDePasse }),
  deconnexion: () => requete<void>('POST', '/deconnexion'),

  serres: (signal?: Signal) => requete<Serre[]>('GET', '/serres', undefined, signal),
  mesures: (serreId: string, depuis: string, signal?: Signal) =>
    requete<Mesure[]>('GET', `/serres/${e(serreId)}/mesures${parametres({ depuis })}`, undefined, signal),
  statistiques: (serreId: string, depuis: string, signal?: Signal) =>
    requete<Statistiques>(
      'GET',
      `/serres/${e(serreId)}/statistiques${parametres({ depuis })}`,
      undefined,
      signal,
    ),

  alertes: (o: { serre?: string; ouvertes?: boolean }, signal?: Signal) =>
    requete<Alerte[]>('GET', `/alertes${parametres(o)}`, undefined, signal),
  evenements: (o: { serre?: string; depuis?: string }, signal?: Signal) =>
    requete<Evenement[]>('GET', `/evenements${parametres(o)}`, undefined, signal),

  interventions: (o: { serre?: string }, signal?: Signal) =>
    requete<Intervention[]>('GET', `/interventions${parametres(o)}`, undefined, signal),
  creerIntervention: (serreId: string, description: string) =>
    requete<unknown>('POST', '/interventions', { serreId, description }),
  affecter: (numero: number, equipe: string) =>
    requete<unknown>('POST', `/interventions/${numero}/affectation`, { equipe }),
  prendreEnCharge: (numero: number) => requete<unknown>('POST', `/interventions/${numero}/prise-en-charge`),
  cloturer: (numero: number) => requete<unknown>('POST', `/interventions/${numero}/cloture`),
  equipesLibres: (signal?: Signal) => requete<string[]>('GET', '/equipes-libres', undefined, signal),

  exporter: (type: TypeExport, o: { serre?: string; depuis?: string }) =>
    telecharger(`/export/${type}${parametres(o)}`, `${type}${o.serre ? `_${o.serre}` : ''}.csv`),

  /** Le serveur renvoie un objet {nom: rôle} */
  utilisateurs: (signal?: Signal) => requete<Record<string, Role>>('GET', '/utilisateurs', undefined, signal),
  enregistrerUtilisateur: (nom: string, motDePasse: string, role: Role) =>
    requete<unknown>('PUT', `/utilisateurs/${e(nom)}`, { motDePasse, role }),
}
