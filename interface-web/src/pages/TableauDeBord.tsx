import { useState } from 'react'
import { Link } from 'react-router-dom'
import type { StatutSerre } from '../api/types'
import { Statut } from '../composants/Commun'
import { CoupeSerre } from '../composants/CoupeSerre'
import { useDonnees } from '../hooks/useSupervision'
import { STATUTS, ilYA, nomSerre } from '../utils/format'

const ORDRE: Record<StatutSerre, number> = { ALERTE: 0, INACTIF: 1, NORMAL: 2 }
const sansAccent = (s: string) => s.normalize('NFD').replace(/\p{M}/gu, '').toLowerCase()

export function TableauDeBord() {
  const { serres, alertes } = useDonnees()
  const [recherche, setRecherche] = useState('')
  const [site, setSite] = useState('')
  const [statut, setStatut] = useState<StatutSerre | ''>('')

  const sites = [...new Set(serres.flatMap((s) => s.site ?? []))].sort()
  const nb = (e: StatutSerre) => serres.filter((s) => s.statut === e).length
  const aVoir = nb('ALERTE') + nb('INACTIF')
  const mots = sansAccent(recherche.trim())
  const visibles = serres
    .filter(
      (s) =>
        (!site || s.site === site) &&
        (!statut || s.statut === statut) &&
        sansAccent(`${s.id} ${s.nom ?? ''} ${s.site ?? ''}`).includes(mots),
    )
    .sort((a, b) => ORDRE[a.statut] - ORDRE[b.statut] || a.id.localeCompare(b.id))

  if (serres.length === 0) {
    return (
      <>
        <h1>Aucune serre connue</h1>
        <p>Démarrez un agent : sa serre apparaîtra ici dès son premier message.</p>
      </>
    )
  }
  return (
    <>
      <h1>
        {aVoir === 0
          ? 'Toutes les serres fonctionnent normalement'
          : aVoir === 1
            ? '1 serre demande votre attention'
            : `${aVoir} serres demandent votre attention`}
      </h1>

      <div className="filtres">
        <div className="segments" role="group" aria-label="Filtrer par état">
          <button aria-pressed={statut === ''} onClick={() => setStatut('')}>
            Toutes {serres.length}
          </button>
          {(Object.keys(ORDRE) as StatutSerre[]).map((e) => (
            <button key={e} aria-pressed={statut === e} onClick={() => setStatut(e)}>
              {STATUTS[e]} {nb(e)}
            </button>
          ))}
        </div>
        <input
          type="search"
          value={recherche}
          onChange={(e) => setRecherche(e.target.value)}
          placeholder="Identifiant ou nom"
          aria-label="Rechercher une serre"
        />
        <select value={site} onChange={(e) => setSite(e.target.value)} aria-label="Filtrer par site">
          <option value="">Tous les sites</option>
          {sites.map((s) => (
            <option key={s}>{s}</option>
          ))}
        </select>
      </div>

      {visibles.length === 0 && (
        <p className="vide">
          Aucune serre ne correspond à ces filtres.{' '}
          <button
            className="lien"
            onClick={() => {
              setRecherche('')
              setSite('')
              setStatut('')
            }}
          >
            Effacer les filtres
          </button>
        </p>
      )}
      <ul className="grille">
        {visibles.map((s) => (
          <li key={s.id}>
            <Link to={`/serres/${encodeURIComponent(s.id)}`} className="serre">
              <CoupeSerre serre={s} alertes={alertes} />
              <span className="serre-ligne">
                <strong>{nomSerre(s)}</strong>
                <Statut statut={s.statut} />
              </span>
              <span className="serre-ligne discret">
                <span>
                  {s.id}
                  {s.site && `, ${s.site}`}
                </span>
                <span>{ilYA(s.dernierMessage)}</span>
              </span>
            </Link>
          </li>
        ))}
      </ul>
    </>
  )
}
