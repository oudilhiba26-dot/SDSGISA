import type { Alerte, Capteur, Serre } from '../api/types'
import { fmt, niveau } from '../utils/format'

/**
 * La serre vue en coupe : l'air sous la voûte, le sol en dessous.
 * La partie foncée du sol représente son humidité.
 */
export function CoupeSerre({ serre, alertes }: { serre: Serre; alertes: Alerte[] }) {
  const v = serre.valeurs
  const etat = (c: Capteur) => niveau(serre, c, alertes)
  const fleche = (c: Capteur) =>
    (({ haut: '▲ ', bas: '▼ ', seuil: '! ' }) as Record<string, string>)[etat(c)] ?? ''
  const texte = (c: Capteur, normal: string) =>
    etat(c) === 'panne' ? 'Panne' : etat(c) === 'absent' ? '–' : normal
  const sol = etat('humiditeSol') === 'panne' ? 0 : Math.min(100, Math.max(0, v?.humiditeSol ?? 0))

  return (
    <svg
      className={`coupe coupe-${serre.statut}`}
      viewBox="0 0 280 168"
      role="img"
      aria-label={`Température ${texte('temperature', `${fmt(v?.temperature)} °C`)}, humidité de l'air ${texte('humiditeAir', `${fmt(v?.humiditeAir)} %`)}, humidité du sol ${texte('humiditeSol', `${fmt(v?.humiditeSol)} %`)}`}
    >
      <path className="voute" d="M8 126V72C8 28 68 6 140 6s132 22 132 66v54z" />
      <path className="armature" d="M74 126V17M140 126V6M206 126V17M8 72h264" />
      <g className={`mesure niveau-${etat('temperature')}`}>
        <rect x="40" y="40" width="112" height="70" rx="4" className="etiquette" />
        <text x="50" y="59" className="legende">
          {fleche('temperature')}Température
        </text>
        <text x="50" y="95" className="grand">
          {texte('temperature', `${fmt(v?.temperature)}°`)}
        </text>
      </g>
      <g className={`mesure niveau-${etat('humiditeAir')}`}>
        <rect x="160" y="40" width="80" height="70" rx="4" className="etiquette" />
        <text x="170" y="59" className="legende">
          {fleche('humiditeAir')}Air
        </text>
        <text x="170" y="93" className="moyen">
          {texte('humiditeAir', `${Math.round(v?.humiditeAir ?? 0)} %`)}
        </text>
      </g>
      <rect x="8" y="126" width="264" height="38" className="sol-sec" />
      <rect x="8" y="126" width={sol * 2.64} height="38" className="sol-humide" />
      <text x="264" y="151" textAnchor="end" className="texte-sol">
        {fleche('humiditeSol')}Sol{' '}
        {texte('humiditeSol', `${Math.round(v?.humiditeSol ?? 0)} %`).toLowerCase()}
      </text>
    </svg>
  )
}
