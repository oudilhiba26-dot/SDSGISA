import { useState } from 'react'
import { Link, useParams } from 'react-router-dom'
import { api } from '../api'
import { Attente, Statut } from '../composants/Commun'
import { Courbe } from '../composants/Courbe'
import { NouvelleIntervention } from '../composants/NouvelleIntervention'
import { useActualisation } from '../hooks/useActualisation'
import { useDonnees } from '../hooks/useSupervision'
import {
  CAPTEURS,
  CLES,
  ETATS,
  NIVEAUX,
  decrireAlerte,
  fmt,
  fmtDate,
  ilYA,
  ilYaHeures,
  niveau,
  nomEquipe,
  nomSerre,
} from '../utils/format'

const DUREES = [1, 6, 24]

export function DetailSerre() {
  const { id = '' } = useParams()
  const { serres, alertes, interventions } = useDonnees()
  const [heures, setHeures] = useState(1)
  const [creation, setCreation] = useState(false)
  // Plus la période est longue, plus la réponse est lourde : on la redemande moins souvent
  const { donnees: mesures, erreur } = useActualisation(
    async (s) => (await api.mesures(id, ilYaHeures(heures), s)).sort((a, b) => a.date.localeCompare(b.date)),
    `${id}/${heures}`,
    heures === 1 ? 10000 : 60000,
  )

  const serre = serres.find((s) => s.id === id)
  if (!serre)
    return (
      <>
        <h1>Serre inconnue</h1>
        <p>
          Aucune serre ne porte l'identifiant {id}. <Link to="/">Voir toutes les serres</Link>
        </p>
      </>
    )
  const actives = alertes.filter((a) => a.serreId === id)
  const siennes = interventions.filter((i) => i.serreId === id).sort((a, b) => b.numero - a.numero)

  return (
    <>
      <Link to="/">Toutes les serres</Link>
      <div className="entete">
        <div>
          <h1>
            {nomSerre(serre)} <Statut statut={serre.statut} />
          </h1>
          <p className="discret">
            {[
              serre.id,
              serre.site && `site : ${serre.site}`,
              serre.surface != null && `${serre.surface.toLocaleString('fr-FR')} m²`,
            ]
              .filter(Boolean)
              .join(', ')}
            . Dernier message {ilYA(serre.dernierMessage)}.
          </p>
        </div>
        <button onClick={() => setCreation(true)}>Créer une intervention</button>
      </div>

      {actives.length > 0 && (
        <ul className="alertes-actives">
          {actives.map((a) => (
            <li key={a.numero}>
              <strong>{decrireAlerte(a)}</strong>
              <span>depuis {fmtDate(a.debut)}</span>
            </li>
          ))}
        </ul>
      )}

      <table className="releves">
        <caption>
          {serre.statut === 'INACTIF' ? 'Dernières valeurs reçues avant la coupure' : 'Valeurs actuelles'}
        </caption>
        <thead>
          <tr>
            <th>Capteur</th>
            <th>Dernière valeur</th>
            <th>État</th>
          </tr>
        </thead>
        <tbody>
          {CLES.map((c) => {
            const v = serre.valeurs?.[c]
            const n = niveau(serre, c, alertes)
            return (
              <tr key={c}>
                <th scope="row">{CAPTEURS[c].nom}</th>
                <td className="valeur">
                  {fmt(v)} {v != null && CAPTEURS[c].unite}
                </td>
                <td className={`niveau-${n}`}>{NIVEAUX[n]}</td>
              </tr>
            )
          })}
        </tbody>
      </table>

      <div className="entete">
        <h2>Évolution</h2>
        <div className="segments" role="group" aria-label="Période">
          {DUREES.map((h) => (
            <button key={h} aria-pressed={h === heures} onClick={() => setHeures(h)}>
              {h} h
            </button>
          ))}
        </div>
      </div>
      {!mesures ? (
        <Attente erreur={erreur} />
      ) : (
        <div className="courbes">
          {CLES.map((c) => (
            <Courbe key={c} mesures={mesures} capteur={c} />
          ))}
        </div>
      )}

      <h2>Interventions sur cette serre</h2>
      {siennes.length === 0 ? (
        <p className="discret">Aucune intervention enregistrée.</p>
      ) : (
        <ul className="liste">
          {siennes.map((i) => (
            <li key={i.numero}>
              <span>
                <strong>{i.description}</strong>
                {i.equipe && <span className="discret"> {nomEquipe(i.equipe)}</span>}
              </span>
              <Link to="/interventions">{ETATS[i.etat]}</Link>
            </li>
          ))}
        </ul>
      )}
      {creation && (
        <NouvelleIntervention
          serreId={id}
          description={actives.map(decrireAlerte).join(', ')}
          onFermer={() => setCreation(false)}
        />
      )}
    </>
  )
}
