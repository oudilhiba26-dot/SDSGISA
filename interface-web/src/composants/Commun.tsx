import { useEffect, useRef, useState, type FormEvent, type ReactNode } from 'react'
import type { StatutSerre } from '../api/types'
import { STATUTS } from '../utils/format'

export const Statut = ({ statut }: { statut: StatutSerre }) => (
  <span className={`etat etat-${statut}`}>{STATUTS[statut]}</span>
)

/** Affiche « chargement » ou l'erreur tant qu'aucune donnée n'est disponible. */
export function Attente({ erreur }: { erreur?: Error }) {
  return (
    <p className="vide" role={erreur ? 'alert' : 'status'}>
      {erreur ? erreur.message : 'Chargement…'}
    </p>
  )
}

interface PropsModale {
  titre: string
  action: string
  onFermer: () => void
  /** Lève une erreur pour la montrer dans la fenêtre */
  onValider: (formulaire: FormData) => Promise<unknown>
  children: ReactNode
}

/** Fenêtre de formulaire : gère l'envoi, le blocage du bouton et l'affichage des erreurs. */
export function Modale({ titre, action, onFermer, onValider, children }: PropsModale) {
  const ref = useRef<HTMLDialogElement>(null)
  const [erreur, setErreur] = useState('')
  const [envoi, setEnvoi] = useState(false)

  useEffect(() => {
    const d = ref.current!
    d.showModal()
    return () => d.close()
  }, [])

  const valider = async (e: FormEvent<HTMLFormElement>) => {
    e.preventDefault()
    const donnees = new FormData(e.currentTarget)
    setEnvoi(true)
    setErreur('')
    try {
      await onValider(donnees)
      onFermer()
    } catch (err) {
      setErreur((err as Error).message)
      setEnvoi(false)
    }
  }

  return (
    <dialog
      ref={ref}
      onCancel={(e) => {
        e.preventDefault()
        onFermer()
      }}
      aria-labelledby="titre-modale"
    >
      <form onSubmit={valider}>
        <h2 id="titre-modale">{titre}</h2>
        {children}
        {erreur && (
          <p className="erreur" role="alert">
            {erreur}
          </p>
        )}
        <div className="actions">
          <button type="button" className="secondaire" onClick={onFermer}>
            Annuler
          </button>
          <button type="submit" disabled={envoi}>
            {action}
          </button>
        </div>
      </form>
    </dialog>
  )
}
