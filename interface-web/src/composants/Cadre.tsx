import { useEffect, useRef, useState } from 'react'
import { Link, NavLink, Outlet, useLocation } from 'react-router-dom'
import { useAuth } from '../auth/Auth'
import { useSupervision, type Notification, type Supervision } from '../hooks/useSupervision'
import { ROLES, fmtDate, ilYA } from '../utils/format'
import { Attente } from './Commun'

/** Chaque compte a sa propre liste de notifications lues */
const cleLues = (nom = '') => `serres.notificationsLues.${nom}`
const lireLues = (nom?: string): Set<string> => {
  try {
    return new Set(JSON.parse(localStorage.getItem(cleLues(nom)) ?? '[]'))
  } catch {
    return new Set()
  }
}
const lien = (n: Notification) =>
  n.type === 'INTERVENTION' ? '/interventions' : `/serres/${encodeURIComponent(n.serreId)}`
const AUCUNE: Notification[] = []

/** Mise en page commune : menu, notifications, état de la connexion au serveur. */
export function Cadre() {
  const { session, estAdmin, deconnexion } = useAuth()
  const { donnees, erreur, recharger } = useSupervision()
  const notifications = donnees?.notifications ?? AUCUNE
  const [lues, setLues] = useState(() => lireLues(session?.nom))
  const [ouvert, setOuvert] = useState(false)
  const [annonces, setAnnonces] = useState<Notification[]>([])
  const connues = useRef<Set<string> | null>(null)
  const { pathname } = useLocation()
  const nonLues = notifications.filter((n) => !lues.has(n.cle)).length

  // Affiche brièvement les notifications arrivées depuis le dernier chargement
  useEffect(() => {
    if (!donnees) return
    const avant = connues.current
    connues.current = new Set(notifications.map((n) => n.cle))
    if (!avant) return
    const nouvelles = notifications.filter((n) => !avant.has(n.cle)).slice(0, 3)
    if (nouvelles.length) setAnnonces(nouvelles)
  }, [donnees, notifications])

  useEffect(() => {
    if (!annonces.length) return
    const m = setTimeout(() => setAnnonces([]), 6000)
    return () => clearTimeout(m)
  }, [annonces])

  useEffect(() => {
    setOuvert(false)
    window.scrollTo(0, 0)
  }, [pathname])

  const basculer = () => {
    if (ouvert) {
      const cles = notifications.map((n) => n.cle)
      setLues(new Set(cles))
      try {
        localStorage.setItem(cleLues(session?.nom), JSON.stringify(cles))
      } catch {
        /* stockage indisponible */
      }
    } else {
      setAnnonces([])
    }
    setOuvert(!ouvert)
  }

  return (
    <div className="cadre">
      <header className="menu">
        <Link to="/" className="marque">
          <img src="/serre.svg" alt="" width="30" height="30" />
          Gestion des serres
        </Link>
        <nav aria-label="Menu principal">
          <NavLink to="/" end>
            Serres
          </NavLink>
          <NavLink to="/alertes">Alertes</NavLink>
          <NavLink to="/interventions">Interventions</NavLink>
          <NavLink to="/historique">Historique</NavLink>
          {estAdmin && <NavLink to="/utilisateurs">Utilisateurs</NavLink>}
        </nav>
        <div className="menu-actions">
          <button
            className="bouton-menu"
            onClick={basculer}
            aria-expanded={ouvert}
            aria-controls="notifications"
          >
            Notifications
            {nonLues > 0 && (
              <span className="pastille">
                {nonLues}
                <span className="lecteur"> non lues</span>
              </span>
            )}
          </button>
          {session && (
            <span className="compte">
              <strong>{session.nom}</strong>
              <small>{ROLES[session.role]}</small>
            </span>
          )}
          <button className="bouton-menu" onClick={deconnexion}>
            Se déconnecter
          </button>
        </div>
      </header>

      {erreur && donnees && (
        <p className="bandeau" role="alert">
          {erreur.message}. Les valeurs affichées peuvent être anciennes, nouvelle tentative automatique.
        </p>
      )}

      {ouvert && (
        <section id="notifications" className="panneau-notifications" aria-label="Notifications">
          {notifications.length === 0 && <p className="vide">Aucune notification pour le moment.</p>}
          <ul>
            {notifications.map((n) => (
              <li key={n.cle} className={lues.has(n.cle) ? '' : 'non-lue'}>
                <Link to={lien(n)} onClick={basculer} className={`notif notif-${n.type}`}>
                  <span>{n.message}</span>
                  <time dateTime={n.date} title={fmtDate(n.date)}>
                    {ilYA(n.date)}
                  </time>
                </Link>
              </li>
            ))}
          </ul>
        </section>
      )}

      <div className="annonces" role="status">
        {annonces.map((n) => (
          <Link key={n.cle} to={lien(n)} className={`notif notif-${n.type}`} onClick={() => setAnnonces([])}>
            {n.message}
          </Link>
        ))}
      </div>

      <main>
        {donnees ? (
          <Outlet context={{ ...donnees, recharger } satisfies Supervision} />
        ) : (
          <Attente erreur={erreur} />
        )}
      </main>
    </div>
  )
}
