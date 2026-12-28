// MODÈLE : les objets renvoyés par le serveur central (voir serveur/API.md)

export type Role = 'ADMINISTRATEUR' | 'TECHNICIEN'
export type StatutSerre = 'NORMAL' | 'ALERTE' | 'INACTIF'
export type Capteur = 'temperature' | 'humiditeAir' | 'humiditeSol'
export type Valeurs = Record<Capteur, number | null>

export interface Session {
  jeton: string
  nom: string
  role: Role
  expiration: string
}

export interface Serre {
  id: string
  /** null tant que l'agent ne s'est pas identifié */
  nom: string | null
  site: string | null
  surface: number | null
  statut: StatutSerre
  /** Dernières valeurs connues, même si le capteur est maintenant en panne */
  valeurs: Partial<Valeurs> | null
  capteursEnPanne: string[]
  dernierMessage: string | null
}

export interface Mesure extends Valeurs {
  /** heure du serveur */
  reception: string
  /** heure de l'agent */
  date: string
  serreId: string
}

export interface Statistiques {
  serreId: string
  nombreMesures: number
  capteurs: Partial<Record<Capteur, { min: number | null; max: number | null; moyenne: number | null }>>
  nombreAlertes: number
  nombreInterventions: number
}

export interface Alerte {
  numero: number
  serreId: string
  type: 'SEUIL_DEPASSE' | 'CAPTEUR_DEFAILLANT' | 'AGENT_INACTIF'
  capteur: string | null
  message: string | null
  debut: string
  /** null = alerte en cours */
  fin: string | null
}

export type TypeEvenement =
  | 'IDENTIFICATION'
  | 'DEPASSEMENT_SEUIL'
  | 'RETOUR_NORMAL'
  | 'CAPTEUR_DEFAILLANT'
  | 'CAPTEUR_REPARE'
  | 'EVENEMENT_CONFIGURE'

export interface Evenement {
  reception: string
  date: string
  serreId: string
  type: TypeEvenement
  capteur: string | null
  valeur: number | null
  message: string | null
}

export type EtatIntervention = 'CREEE' | 'AFFECTEE' | 'EN_COURS' | 'CLOTUREE'

export interface Intervention {
  numero: number
  serreId: string
  description: string
  etat: EtatIntervention
  equipe: string | null
  creation: string
  dernierChangement: string | null
}

export type TypeExport = 'mesures' | 'alertes' | 'interventions'
