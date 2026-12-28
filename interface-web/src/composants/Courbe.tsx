import { CartesianGrid, Line, LineChart, ResponsiveContainer, Tooltip, XAxis, YAxis } from 'recharts'
import type { Capteur, Mesure } from '../api/types'
import { CAPTEURS, fmt, fmtDate } from '../utils/format'

const heure = new Intl.DateTimeFormat('fr-FR', { hour: '2-digit', minute: '2-digit' })
const MAX_POINTS = 400

/** Évolution d'un seul capteur. Une panne (valeur null) laisse un trou dans la courbe. */
export function Courbe({ mesures, capteur }: { mesures: Mesure[]; capteur: Capteur }) {
  const { nom, unite } = CAPTEURS[capteur]
  // Un agent envoie environ 17 000 mesures par jour : on n'en dessine qu'une partie
  const pas = Math.ceil(mesures.length / MAX_POINTS)
  const points = mesures
    .filter((_, i) => (mesures.length - 1 - i) % pas === 0)
    .map((m) => ({ t: new Date(m.date).getTime(), v: m[capteur] }))
  const valeurs = points.flatMap((p) => (p.v == null ? [] : [p.v]))
  const bas = Math.floor((Math.min(...valeurs) - 2) / 10) * 10
  const haut = Math.ceil((Math.max(...valeurs) + 2) / 10) * 10
  const ecart = haut - bas > 60 ? 20 : haut - bas > 20 ? 10 : 5
  const graduations = Array.from({ length: Math.floor((haut - bas) / ecart) + 1 }, (_, i) => bas + i * ecart)

  return (
    <figure className="courbe">
      <figcaption>
        <strong>
          {nom} ({unite})
        </strong>
      </figcaption>
      {valeurs.length === 0 ? (
        <p className="vide">Aucune mesure sur cette période.</p>
      ) : (
        <ResponsiveContainer width="100%" height={210}>
          <LineChart data={points} margin={{ top: 14, right: 12, bottom: 0, left: -18 }} accessibilityLayer>
            <CartesianGrid vertical={false} stroke="var(--trait)" />
            <XAxis
              dataKey="t"
              type="number"
              scale="time"
              domain={['dataMin', 'dataMax']}
              tickFormatter={(t) => heure.format(t)}
              minTickGap={48}
              tick={{ fill: 'var(--encre-2)', fontSize: 13 }}
              stroke="var(--trait-fort)"
            />
            <YAxis
              domain={[bas, haut]}
              ticks={graduations}
              tick={{ fill: 'var(--encre-2)', fontSize: 13 }}
              axisLine={false}
              tickLine={false}
            />
            <Tooltip
              isAnimationActive={false}
              labelFormatter={(t) => fmtDate(new Date(Number(t)).toISOString())}
              formatter={(v) => [`${fmt(Number(v))} ${unite}`, nom]}
              contentStyle={{ border: '1px solid var(--trait-fort)', borderRadius: 4 }}
              itemStyle={{ color: 'var(--encre)' }}
            />
            <Line
              dataKey="v"
              stroke="var(--feuille)"
              strokeWidth={2}
              dot={false}
              activeDot={{ r: 5 }}
              isAnimationActive={false}
            />
          </LineChart>
        </ResponsiveContainer>
      )}
    </figure>
  )
}
