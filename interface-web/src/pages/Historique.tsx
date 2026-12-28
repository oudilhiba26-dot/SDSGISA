import { useState } from 'react'
import { api } from '../api'
import type { Statistiques } from '../api/types'
import { Attente } from '../composants/Commun'
import { useActualisation } from '../hooks/useActualisation'
import { useDonnees } from '../hooks/useSupervision'
import {
  CAPTEURS,
  CLES,
  ETATS,
  decrireAlerte,
  decrireEvenement,
  fmt,
  fmtDate,
  ilYaHeures,
  nomDe,
  nomEquipe,
  nomSerre,
} from '../utils/format'

type Onglet = 'mesures' | 'alertes' | 'evenements' | 'interventions'
const ONGLETS: Record<Onglet, string> = {
  mesures: 'Mesures',
  alertes: 'Alertes',
  evenements: 'Événements',
  interventions: 'Interventions',
}
const ENTETES: Record<Onglet, string[]> = {
  mesures: ['Date', ...CLES.map((c) => `${CAPTEURS[c].nom} (${CAPTEURS[c].unite})`)],
  alertes: ['Début', 'Fin', 'Serre', 'Alerte'],
  evenements: ['Reçu le', "Date de l'agent", 'Serre', 'Événement'],
  interventions: ['Création', 'Dernier changement', 'Serre', 'Travail', 'Équipe', 'État'],
}
const DUREES: Record<number, string> = {
  1: 'Dernière heure',
  6: '6 dernières heures',
  24: '24 dernières heures',
  168: '7 derniers jours',
}
const TAILLE = 25

export function Historique() {
  const { serres } = useDonnees()
  const [onglet, setOnglet] = useState<Onglet>('mesures')
  const [choix, setChoix] = useState('')
  const [duree, setDuree] = useState(1)
  const [page, setPage] = useState(0)
  const [erreurExport, setErreurExport] = useState('')

  const mesures = onglet === 'mesures'
  // Les mesures concernent toujours une serre précise, sur 24 h au plus (plus de 17 000 lignes par jour)
  const serre = choix || (mesures ? (serres[0]?.id ?? '') : '')
  const heures = mesures ? Math.min(duree, 24) : duree

  const { donnees, erreur } = useActualisation<{ lignes: string[][]; stats?: Statistiques }>(
    async (signal) => {
      const depuis = ilYaHeures(heures)
      // Du plus récent au plus ancien, selon la première colonne
      const trier = <T,>(l: T[], date: (x: T) => string) => l.sort((a, b) => date(b).localeCompare(date(a)))
      switch (onglet) {
        case 'mesures': {
          if (!serre) return { lignes: [] }
          const [l, stats] = await Promise.all([
            api.mesures(serre, depuis, signal),
            api.statistiques(serre, depuis, signal),
          ])
          return {
            stats,
            lignes: trier(l, (m) => m.date).map((m) => [
              fmtDate(m.date),
              ...CLES.map((c) => (m[c] == null ? 'Panne' : fmt(m[c]))),
            ]),
          }
        }
        case 'alertes':
          return {
            lignes: trier(
              (await api.alertes({ serre }, signal)).filter((a) => a.debut >= depuis),
              (a) => a.debut,
            ).map((a) => [
              fmtDate(a.debut),
              a.fin ? fmtDate(a.fin) : 'En cours',
              nomDe(serres, a.serreId),
              decrireAlerte(a),
            ]),
          }
        case 'evenements':
          return {
            lignes: trier(await api.evenements({ serre, depuis }, signal), (e) => e.reception).map((e) => [
              fmtDate(e.reception),
              fmtDate(e.date),
              nomDe(serres, e.serreId),
              decrireEvenement(e),
            ]),
          }
        case 'interventions':
          return {
            lignes: trier(
              (await api.interventions({ serre }, signal)).filter((i) => i.creation >= depuis),
              (i) => i.creation,
            ).map((i) => [
              fmtDate(i.creation),
              fmtDate(i.dernierChangement),
              nomDe(serres, i.serreId),
              i.description,
              nomEquipe(i.equipe),
              ETATS[i.etat],
            ]),
          }
      }
    },
    `${onglet}/${serre}/${heures}`,
    heures === 1 ? 15000 : 60000,
  )

  const lignes = donnees?.lignes ?? []
  const pages = Math.max(1, Math.ceil(lignes.length / TAILLE))
  const courante = Math.min(page, pages - 1)

  const exporter = async () => {
    if (onglet === 'evenements') return
    setErreurExport('')
    try {
      await api.exporter(onglet, { serre, depuis: ilYaHeures(heures) })
    } catch (e) {
      setErreurExport((e as Error).message)
    }
  }

  return (
    <>
      <div className="entete">
        <h1>Historique</h1>
        {onglet !== 'evenements' && (
          <button onClick={exporter} disabled={!lignes.length}>
            Exporter en CSV
          </button>
        )}
      </div>
      {erreurExport && (
        <p className="erreur" role="alert">
          {erreurExport}
        </p>
      )}
      <div className="filtres">
        <div className="segments" role="group" aria-label="Type d'historique">
          {(Object.keys(ONGLETS) as Onglet[]).map((o) => (
            <button
              key={o}
              aria-pressed={o === onglet}
              onClick={() => {
                setOnglet(o)
                setPage(0)
              }}
            >
              {ONGLETS[o]}
            </button>
          ))}
        </div>
        <select
          value={serre}
          onChange={(e) => {
            setChoix(e.target.value)
            setPage(0)
          }}
          aria-label="Serre"
        >
          {!mesures && <option value="">Toutes les serres</option>}
          {serres.map((s) => (
            <option key={s.id} value={s.id}>
              {nomSerre(s)} ({s.id})
            </option>
          ))}
        </select>
        <select
          value={heures}
          onChange={(e) => {
            setDuree(Number(e.target.value))
            setPage(0)
          }}
          aria-label="Période"
        >
          {Object.entries(DUREES)
            .filter(([h]) => !mesures || Number(h) <= 24)
            .map(([h, l]) => (
              <option key={h} value={h}>
                {l}
              </option>
            ))}
        </select>
      </div>

      {!donnees ? (
        <Attente erreur={erreur} />
      ) : (
        <>
          {donnees.stats && donnees.stats.nombreMesures > 0 && (
            <div className="defilement">
              <table className="releves">
                <caption>
                  Statistiques sur {donnees.stats.nombreMesures.toLocaleString('fr-FR')} mesures
                </caption>
                <thead>
                  <tr>
                    <th>Capteur</th>
                    <th>Minimum</th>
                    <th>Moyenne</th>
                    <th>Maximum</th>
                  </tr>
                </thead>
                <tbody>
                  {CLES.map((c) => {
                    const s = donnees.stats?.capteurs[c]
                    return (
                      <tr key={c}>
                        <th scope="row">
                          {CAPTEURS[c].nom} ({CAPTEURS[c].unite})
                        </th>
                        <td>{fmt(s?.min)}</td>
                        <td>{fmt(s?.moyenne)}</td>
                        <td>{fmt(s?.max)}</td>
                      </tr>
                    )
                  })}
                </tbody>
              </table>
            </div>
          )}
          {lignes.length === 0 ? (
            <p className="vide">Rien d'enregistré sur cette période. Essayez une période plus longue.</p>
          ) : (
            <>
              <div className="defilement">
                <table>
                  <thead>
                    <tr>
                      {ENTETES[onglet].map((e) => (
                        <th key={e}>{e}</th>
                      ))}
                    </tr>
                  </thead>
                  <tbody>
                    {lignes.slice(courante * TAILLE, (courante + 1) * TAILLE).map((l, n) => (
                      <tr key={n}>
                        {l.map((c, i) => (
                          <td key={i}>{c}</td>
                        ))}
                      </tr>
                    ))}
                  </tbody>
                </table>
              </div>
              {pages > 1 && (
                <div className="pagination">
                  <button
                    className="secondaire"
                    disabled={courante === 0}
                    onClick={() => setPage(courante - 1)}
                  >
                    Précédent
                  </button>
                  <span>
                    Page {courante + 1} sur {pages}
                  </span>
                  <button
                    className="secondaire"
                    disabled={courante === pages - 1}
                    onClick={() => setPage(courante + 1)}
                  >
                    Suivant
                  </button>
                </div>
              )}
            </>
          )}
        </>
      )}
    </>
  )
}
