import { useState, type FormEvent } from 'react'
import { Navigate } from 'react-router-dom'
import { useAuth } from '../auth/Auth'

export function Connexion() {
  const { session, expiree, connexion } = useAuth()
  const [erreur, setErreur] = useState('')
  const [envoi, setEnvoi] = useState(false)
  if (session) return <Navigate to="/" replace />

  const valider = async (e: FormEvent<HTMLFormElement>) => {
    e.preventDefault()
    const f = new FormData(e.currentTarget)
    setEnvoi(true)
    setErreur('')
    try {
      await connexion(String(f.get('nom')).trim(), String(f.get('motDePasse')))
    } catch (err) {
      setErreur((err as Error).message)
      setEnvoi(false)
    }
  }

  return (
    <main className="connexion">
      <form onSubmit={valider}>
        <img src="/serre.svg" alt="" width="56" height="56" />
        <h1>Gestion des serres</h1>
        {expiree && !erreur && <p role="status">Votre session est terminée, reconnectez-vous.</p>}
        <label>
          Nom d'utilisateur
          <input name="nom" autoComplete="username" required autoFocus />
        </label>
        <label>
          Mot de passe
          <input name="motDePasse" type="password" autoComplete="current-password" required />
        </label>
        {erreur && (
          <p className="erreur" role="alert">
            {erreur}
          </p>
        )}
        <button type="submit" disabled={envoi}>
          Se connecter
        </button>
      </form>
    </main>
  )
}
