import { useState } from 'react'
import { Link } from 'react-router-dom'
import { api } from '../api'
import type { Alerte } from '../api/types'
import { Attente } from '../composants/Commun'
import { NouvelleIntervention } from '../composants/NouvelleIntervention'
import { useActualisation } from '../hooks/useActualisation'
import { useDonnees } from '../hooks/useSupervision'
import { decrireAlerte, fmtDate, nomDe } from '../utils/format'

function TableAlertes({ alertes, onIntervenir }: { alertes: Alerte[]; onIntervenir: (a: Alerte) => void }) {
  const { serres } = useDonnees()
  return (
    <div className="defilement">
      <table>
        <thead>
          <tr>
            <th>Serre</th>
            <th>Alerte</th>
            <th>Début</th>
            <th>Fin</th>
            <th>
              <span className="lecteur">Action</span>
            </th>
          </tr>
        </thead>
        <tbody>
          {[...alertes]
            .sort((a, b) => b.debut.localeCompare(a.debut))
            .slice(0, 100)
            .map((a) => (
              <tr key={a.numero}>
                <td>
                  <Link to={`/serres/${encodeURIComponent(a.serreId)}`}>{nomDe(serres, a.serreId)}</Link>
                </td>
                <td>{decrireAlerte(a)}</td>
                <td>{fmtDate(a.debut)}</td>
                <td>{a.fin ? fmtDate(a.fin) : 'En cours'}</td>
                <td>
                  {!a.fin && (
                    <button className="lien" onClick={() => onIntervenir(a)}>
                      Créer une intervention
                    </button>
                  )}
                </td>
              </tr>
            ))}
        </tbody>
      </table>
      {alertes.length > 100 && (
        <p className="vide">
          Les 100 plus récentes sont affichées. Le reste est dans <Link to="/historique">l'historique</Link>.
        </p>
      )}
    </div>
  )
}

function ToutesLesAlertes({ onIntervenir }: { onIntervenir: (a: Alerte) => void }) {
  const { donnees, erreur } = useActualisation((s) => api.alertes({}, s), '', 10000)
  if (!donnees) return <Attente erreur={erreur} />
  if (!donnees.length) return <p className="vide">Aucune alerte enregistrée.</p>
  return <TableAlertes alertes={donnees} onIntervenir={onIntervenir} />
}

export function Alertes() {
  const { alertes: ouvertes } = useDonnees()
  const [toutes, setToutes] = useState(false)
  const [choisie, setChoisie] = useState<Alerte | null>(null)

  return (
    <>
      <h1>Alertes</h1>
      <div className="filtres">
        <div className="segments" role="group" aria-label="Filtrer les alertes">
          <button aria-pressed={!toutes} onClick={() => setToutes(false)}>
            En cours {ouvertes.length}
          </button>
          <button aria-pressed={toutes} onClick={() => setToutes(true)}>
            Toutes
          </button>
        </div>
      </div>
      {toutes ? (
        <ToutesLesAlertes onIntervenir={setChoisie} />
      ) : ouvertes.length ? (
        <TableAlertes alertes={ouvertes} onIntervenir={setChoisie} />
      ) : (
        <p className="vide">Aucune alerte en cours. Les mesures sont dans les seuils.</p>
      )}
      {choisie && (
        <NouvelleIntervention
          serreId={choisie.serreId}
          description={decrireAlerte(choisie)}
          onFermer={() => setChoisie(null)}
        />
      )}
    </>
  )
}
