import { api } from '../api'
import { useDonnees } from '../hooks/useSupervision'
import { nomSerre } from '../utils/format'
import { Modale } from './Commun'

export function NouvelleIntervention({
  serreId,
  description,
  onFermer,
}: {
  serreId?: string
  description?: string
  onFermer: () => void
}) {
  const { serres, recharger } = useDonnees()
  return (
    <Modale
      titre="Nouvelle intervention"
      action="Créer l'intervention"
      onFermer={onFermer}
      onValider={async (f) => {
        const texte = String(f.get('description')).trim()
        if (!texte) throw new Error('Décrivez le travail à faire')
        await api.creerIntervention(String(f.get('serreId')), texte)
        recharger()
      }}
    >
      <label>
        Serre
        <select name="serreId" defaultValue={serreId ?? ''} required>
          <option value="" disabled>
            Choisir une serre
          </option>
          {serres.map((s) => (
            <option key={s.id} value={s.id}>
              {nomSerre(s)} ({s.id})
            </option>
          ))}
        </select>
      </label>
      <label>
        Travail à faire
        <textarea
          name="description"
          rows={4}
          required
          maxLength={300}
          defaultValue={description}
          placeholder="Ex. : vérifier la ventilation"
        />
      </label>
    </Modale>
  )
}
