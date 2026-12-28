import { useCallback, useRef } from 'react'
import { useOutletContext } from 'react-router-dom'
import { api } from '../api'
import type { Alerte, Intervention, Serre } from '../api/types'
import { ETATS, decrireAlerte, decrireEvenement, ilYaHeures, nomDe, nomEquipe } from '../utils/format'
import { useActualisation } from './useActualisation'

export interface Notification {
  cle: string
  type: 'ALERTE' | 'INACTIVITE' | 'RETOUR' | 'INFO' | 'INTERVENTION'
  serreId: string
  message: string
  date: string
}

export interface Supervision {
  serres: Serre[]
  /** alertes ouvertes seulement */
  alertes: Alerte[]
  interventions: Intervention[]
  recharger: () => void
}

/**
 * CONTRÔLEUR principal : interroge le serveur toutes les 5 s pour toutes les pages.
 * L'API n'a pas d'adresse « notifications » : on les construit ici à partir des
 * alertes récentes, des événements des agents et des changements d'interventions.
 * Chaque notification a une clé unique, donc un élément reçu deux fois ne s'affiche qu'une fois.
 * La clé contient la date : si le serveur repart de zéro, les numéros recommencent à 1.
 */
export function useSupervision() {
  const memoire = useRef({
    notifications: new Map<string, Notification>(),
    derniereReception: undefined as string | undefined,
  })

  const charger = useCallback(async (signal: AbortSignal) => {
    const m = memoire.current
    const [serres, toutesAlertes, evenements, interventions] = await Promise.all([
      api.serres(signal),
      api.alertes({}, signal),
      api.evenements({ depuis: m.derniereReception }, signal),
      api.interventions({}, signal),
    ])
    const ajouter = (n: Notification) => {
      if (!m.notifications.has(n.cle))
        m.notifications.set(n.cle, { ...n, message: `${nomDe(serres, n.serreId)} : ${n.message}` })
    }

    const recent = ilYaHeures(1)
    // Aussi les alertes terminées depuis moins d'une heure, pour ne pas manquer une coupure courte
    for (const a of toutesAlertes) {
      if (a.fin && a.fin < recent) continue
      ajouter({
        cle: `alerte-${a.numero}-${a.debut}`,
        type: a.type === 'AGENT_INACTIF' ? 'INACTIVITE' : 'ALERTE',
        serreId: a.serreId,
        message: decrireAlerte(a),
        date: a.debut,
      })
      // Une alerte d'inactivité terminée : l'agent répond de nouveau
      if (a.type === 'AGENT_INACTIF' && a.fin) {
        ajouter({
          cle: `reprise-${a.numero}-${a.debut}`,
          type: 'RETOUR',
          serreId: a.serreId,
          message: "l'agent répond de nouveau",
          date: a.fin,
        })
      }
    }

    for (const e of evenements) {
      if (!m.derniereReception || e.reception > m.derniereReception) m.derniereReception = e.reception
      // Ces deux types ouvrent déjà une alerte sur le serveur : pas de doublon
      if (e.type === 'DEPASSEMENT_SEUIL' || e.type === 'CAPTEUR_DEFAILLANT') continue
      ajouter({
        cle: `evt-${e.reception}-${e.serreId}-${e.type}-${e.capteur}-${e.message}`,
        serreId: e.serreId,
        date: e.reception,
        type: e.type === 'RETOUR_NORMAL' || e.type === 'CAPTEUR_REPARE' ? 'RETOUR' : 'INFO',
        message: decrireEvenement(e),
      })
    }

    for (const i of interventions) {
      const quand = i.dernierChangement ?? i.creation
      if (quand < recent) continue
      ajouter({
        cle: `int-${i.numero}-${i.etat}-${quand}`,
        type: 'INTERVENTION',
        serreId: i.serreId,
        date: quand,
        message: `intervention ${i.numero} ${i.etat === 'CREEE' ? 'créée' : ETATS[i.etat].toLowerCase()}${i.etat === 'AFFECTEE' ? ` (${nomEquipe(i.equipe)})` : ''}`,
      })
    }

    // On ne garde que les 100 plus récentes à l'affichage
    const notifications = [...m.notifications.values()]
      .sort((a, b) => b.date.localeCompare(a.date))
      .slice(0, 100)
    return { serres, alertes: toutesAlertes.filter((a) => !a.fin), interventions, notifications }
  }, [])

  return useActualisation(charger)
}

/** À utiliser dans les pages pour lire les données partagées par le Cadre. */
export const useDonnees = () => useOutletContext<Supervision>()
