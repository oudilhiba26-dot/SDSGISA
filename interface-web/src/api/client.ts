// Client HTTP : toutes les requêtes vers le serveur passent par ici.
import type { Session } from './types'

const CLE_SESSION = 'serres.session'

export function lireSession(): Session | null {
  try {
    const s = JSON.parse(sessionStorage.getItem(CLE_SESSION) ?? 'null') as Session | null
    return s?.jeton ? s : null
  } catch {
    return null
  }
}
export const enregistrerSession = (s: Session | null) =>
  s ? sessionStorage.setItem(CLE_SESSION, JSON.stringify(s)) : sessionStorage.removeItem(CLE_SESSION)

/** statut 0 = le serveur n'a pas répondu */
export class ErreurApi extends Error {
  constructor(
    public statut: number,
    message: string,
  ) {
    super(message)
  }
}
const INJOIGNABLE = 'Le serveur central ne répond pas'

let surSessionExpiree = () => {}
export const definirSessionExpiree = (action: () => void) => {
  surSessionExpiree = action
}

async function envoyer(
  methode: string,
  chemin: string,
  corps?: unknown,
  signal?: AbortSignal,
): Promise<Response> {
  const jeton = lireSession()?.jeton
  let reponse: Response
  try {
    reponse = await fetch(`/api${chemin}`, {
      method: methode,
      signal,
      headers: {
        ...(corps !== undefined && { 'Content-Type': 'application/json' }),
        ...(jeton && { Authorization: `Bearer ${jeton}` }),
      },
      body: corps === undefined ? undefined : JSON.stringify(corps),
    })
  } catch (e) {
    if (signal?.aborted) throw e
    throw new ErreurApi(0, INJOIGNABLE)
  }
  if (reponse.ok) return reponse

  // Le serveur explique toujours l'erreur : {"erreur": "explication"}
  const explication = await reponse.json().then(
    (d) => d?.erreur as string | undefined,
    () => undefined,
  )
  // On compare les jetons : une réponse en retard ne doit pas fermer une session déjà quittée ou remplacée
  if (reponse.status === 401 && jeton && lireSession()?.jeton === jeton) surSessionExpiree()
  // Sans explication, une erreur 5xx vient du proxy de Vite : le serveur est arrêté
  if (reponse.status >= 500 && !explication) throw new ErreurApi(0, INJOIGNABLE)
  throw new ErreurApi(reponse.status, explication ?? `Erreur ${reponse.status}`)
}

export async function requete<T>(
  methode: string,
  chemin: string,
  corps?: unknown,
  signal?: AbortSignal,
): Promise<T> {
  const texte = await (await envoyer(methode, chemin, corps, signal)).text()
  if (!texte) return undefined as T
  try {
    return JSON.parse(texte) as T
  } catch {
    throw new ErreurApi(502, 'Réponse du serveur illisible')
  }
}

/** Télécharge un fichier. Un simple lien ne suffit pas : il n'enverrait pas le jeton. */
export async function telecharger(chemin: string, nomFichier: string) {
  const contenu = await (await envoyer('GET', chemin)).blob()
  const url = URL.createObjectURL(contenu)
  const lien = document.createElement('a')
  lien.href = url
  lien.download = nomFichier
  lien.click()
  setTimeout(() => URL.revokeObjectURL(url), 1000)
}
