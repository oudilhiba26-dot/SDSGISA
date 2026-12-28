import { useState } from 'react'
import { Link } from 'react-router-dom'
import { api } from '../api'
import type { EtatIntervention, Intervention } from '../api/types'
import { useAuth } from '../auth/Auth'
import { Modale } from '../composants/Commun'
import { NouvelleIntervention } from '../composants/NouvelleIntervention'
import { useActualisation } from '../hooks/useActualisation'
import { useDonnees } from '../hooks/useSupervision'
import { ETATS, fmtDate, nomDe, nomEquipe } from '../utils/format'

export function Interventions() {
  const { estAdmin } = useAuth()
  const { serres, interventions, recharger } = useDonnees()
  const { donnees: libres, recharger: rechargerEquipes } = useActualisation(api.equipesLibres)
  const [creation, setCreation] = useState(false)
  const [aAffecter, setAAffecter] = useState<Intervention | null>(null)
  const [enEnvoi, setEnEnvoi] = useState<number | null>(null)
  const [message, setMessage] = useState('')

  const toutRecharger = () => {
    recharger()
    rechargerEquipes()
  }
  const agir = async (i: Intervention, action: (numero: number) => Promise<unknown>) => {
    setMessage('')
    setEnEnvoi(i.numero)
    try {
      await action(i.numero)
    } catch (e) {
      setMessage((e as Error).message)
    }
    setEnEnvoi(null)
    toutRecharger()
  }
  const occupees = interventions.filter((i) => i.equipe && (i.etat === 'AFFECTEE' || i.etat === 'EN_COURS'))

  return (
    <>
      <div className="entete">
        <h1>Interventions</h1>
        <button onClick={() => setCreation(true)}>Créer une intervention</button>
      </div>
      <ul className="equipes">
        {(libres ?? []).map((e) => (
          <li key={e}>
            <strong>{nomEquipe(e)}</strong>
            <span>Disponible</span>
          </li>
        ))}
        {occupees
          .filter((i) => !libres?.includes(i.equipe!))
          .map((i) => (
            <li key={i.numero}>
              <strong>{nomEquipe(i.equipe)}</strong>
              <span>Sur l'intervention {i.numero}</span>
            </li>
          ))}
      </ul>
      {message && (
        <p className="erreur" role="alert">
          {message}
        </p>
      )}

      <div className="etapes">
        {(Object.keys(ETATS) as EtatIntervention[]).map((etat) => {
          const liste = interventions
            .filter((i) => i.etat === etat)
            .sort((a, b) => (etat === 'CLOTUREE' ? b.numero - a.numero : a.numero - b.numero))
          return (
            <section key={etat} aria-label={ETATS[etat]}>
              <h2>
                {ETATS[etat]} <span className="discret">{liste.length}</span>
              </h2>
              {liste.length === 0 && <p className="discret">Aucune</p>}
              {liste.slice(0, etat === 'CLOTUREE' ? 10 : undefined).map((i) => (
                <article key={i.numero} className="fiche">
                  <h3>{i.description}</h3>
                  <p>
                    <Link to={`/serres/${encodeURIComponent(i.serreId)}`}>{nomDe(serres, i.serreId)}</Link>
                  </p>
                  {i.equipe && <p>{nomEquipe(i.equipe)}</p>}
                  <p className="discret">
                    Intervention {i.numero}, créée le {fmtDate(i.creation)}
                    {etat !== 'CREEE' &&
                      i.dernierChangement &&
                      `, ${ETATS[etat].toLowerCase()} depuis le ${fmtDate(i.dernierChangement)}`}
                    .
                  </p>
                  {etat === 'CREEE' && estAdmin && (
                    <button
                      onClick={() => {
                        rechargerEquipes()
                        setAAffecter(i)
                      }}
                    >
                      Affecter une équipe
                    </button>
                  )}
                  {etat === 'AFFECTEE' && (
                    <button disabled={enEnvoi === i.numero} onClick={() => agir(i, api.prendreEnCharge)}>
                      Prendre en charge
                    </button>
                  )}
                  {etat === 'EN_COURS' && (
                    <button disabled={enEnvoi === i.numero} onClick={() => agir(i, api.cloturer)}>
                      Clôturer
                    </button>
                  )}
                </article>
              ))}
              {etat === 'CLOTUREE' && liste.length > 10 && (
                <Link to="/historique">Voir tout l'historique</Link>
              )}
            </section>
          )
        })}
      </div>

      {creation && <NouvelleIntervention onFermer={() => setCreation(false)} />}
      {aAffecter && (
        <Modale
          titre="Affecter une équipe"
          action="Affecter l'équipe"
          onFermer={() => setAAffecter(null)}
          onValider={async (f) => {
            const equipe = f.get('equipe')
            if (!equipe) throw new Error('Choisissez une équipe disponible')
            // Le serveur a le dernier mot : si l'équipe vient d'être prise, il répond 409
            try {
              await api.affecter(aAffecter.numero, String(equipe))
            } finally {
              toutRecharger()
            }
          }}
        >
          <p>
            {aAffecter.description} ({nomDe(serres, aAffecter.serreId)})
          </p>
          {libres?.length === 0 && (
            <p>Toutes les équipes sont occupées. Clôturez une intervention pour en libérer une.</p>
          )}
          {!!libres?.length && (
            <fieldset className="choix">
              <legend>Équipes disponibles</legend>
              {libres.map((e) => (
                <label key={e}>
                  <input type="radio" name="equipe" value={e} required />
                  <strong>{nomEquipe(e)}</strong>
                </label>
              ))}
            </fieldset>
          )}
        </Modale>
      )}
    </>
  )
}
