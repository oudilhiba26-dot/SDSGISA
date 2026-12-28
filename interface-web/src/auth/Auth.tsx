import { createContext, useContext, useEffect, useState, type ReactNode } from 'react'
import { Navigate, Outlet } from 'react-router-dom'
import { api } from '../api'
import { definirSessionExpiree, enregistrerSession, lireSession } from '../api/client'
import type { Role, Session } from '../api/types'

interface ContexteAuth {
  session: Session | null
  estAdmin: boolean
  /** true si le serveur a mis fin à la session, false après une déconnexion volontaire */
  expiree: boolean
  connexion: (nom: string, motDePasse: string) => Promise<void>
  deconnexion: () => void
}
const Contexte = createContext<ContexteAuth | null>(null)

export function FournisseurAuth({ children }: { children: ReactNode }) {
  // Après un rechargement de page, la session est relue dans le navigateur.
  // Si le jeton n'est plus valable, la première requête reçoit 401 et ramène à la connexion.
  const [session, setSession] = useState(lireSession)
  const [expiree, setExpiree] = useState(false)

  const oublier = () => {
    enregistrerSession(null)
    setSession(null)
  }
  useEffect(
    () =>
      definirSessionExpiree(() => {
        setExpiree(true)
        oublier()
      }),
    [],
  )

  const connexion = async (nom: string, motDePasse: string) => {
    const s = await api.connexion(nom, motDePasse)
    enregistrerSession(s)
    setExpiree(false)
    setSession(s)
  }
  const deconnexion = () => {
    api.deconnexion().catch(() => {})
    oublier()
  }

  return (
    <Contexte
      value={{ session, estAdmin: session?.role === 'ADMINISTRATEUR', expiree, connexion, deconnexion }}
    >
      {children}
    </Contexte>
  )
}

export function useAuth() {
  const c = useContext(Contexte)
  if (!c) throw new Error('useAuth doit être utilisé dans FournisseurAuth')
  return c
}

/** Protège des pages : connexion obligatoire, et rôle précis si demandé. */
export function RouteProtegee({ role }: { role?: Role }) {
  const { session } = useAuth()
  if (!session) return <Navigate to="/connexion" replace />
  if (role && session.role !== role) return <Navigate to="/" replace />
  return <Outlet />
}
