import { useCallback, useEffect, useRef, useState } from 'react'

export const PERIODE = Number(import.meta.env.VITE_PERIODE_MS) || 5000

/**
 * CONTRÔLEUR : charge des données puis les recharge périodiquement.
 * - `cle` identifie la requête : quand elle change, on repart de zéro.
 * - la requête suivante ne part qu'une fois la précédente terminée.
 * - en cas d'échec, les dernières données connues restent affichées.
 */
export function useActualisation<T>(
  charger: (signal: AbortSignal) => Promise<T>,
  cle = '',
  periode = PERIODE,
) {
  const [etat, setEtat] = useState<{ cle: string; donnees?: T; erreur?: Error }>({ cle })
  const [relance, setRelance] = useState(0)
  const chargerRef = useRef(charger)
  useEffect(() => {
    chargerRef.current = charger
  })

  useEffect(() => {
    const annulation = new AbortController()
    let minuterie: number | undefined
    const executer = async () => {
      try {
        const donnees = await chargerRef.current(annulation.signal)
        if (!annulation.signal.aborted) setEtat({ cle, donnees })
      } catch (e) {
        if (!annulation.signal.aborted) {
          setEtat((p) => ({ cle, donnees: p.cle === cle ? p.donnees : undefined, erreur: e as Error }))
        }
      }
      if (!annulation.signal.aborted) minuterie = window.setTimeout(executer, periode)
    }
    executer()
    return () => {
      annulation.abort()
      clearTimeout(minuterie)
    }
  }, [cle, periode, relance])

  const recharger = useCallback(() => setRelance((n) => n + 1), [])
  const actuel = etat.cle === cle
  return { donnees: actuel ? etat.donnees : undefined, erreur: actuel ? etat.erreur : undefined, recharger }
}
