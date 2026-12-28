import { useState } from 'react'
import { api } from '../api'
import type { Role } from '../api/types'
import { useAuth } from '../auth/Auth'
import { Attente, Modale } from '../composants/Commun'
import { useActualisation } from '../hooks/useActualisation'
import { ROLES } from '../utils/format'

export function Utilisateurs() {
  const { session } = useAuth()
  const { donnees, erreur, recharger } = useActualisation(api.utilisateurs, '', 15000)
  /** '' = nouveau compte, sinon nom du compte à modifier */
  const [fenetre, setFenetre] = useState<string | null>(null)
  if (!donnees) return <Attente erreur={erreur} />
  const comptes = Object.entries(donnees).sort(([a], [b]) => a.localeCompare(b))

  return (
    <>
      <div className="entete">
        <h1>Utilisateurs</h1>
        <button onClick={() => setFenetre('')}>Ajouter un utilisateur</button>
      </div>
      <div className="defilement">
        <table>
          <thead>
            <tr>
              <th>Nom</th>
              <th>Rôle</th>
              <th>
                <span className="lecteur">Action</span>
              </th>
            </tr>
          </thead>
          <tbody>
            {comptes.map(([nom, role]) => (
              <tr key={nom}>
                <td>
                  {nom}
                  {nom === session?.nom && ' (vous)'}
                </td>
                <td>{ROLES[role] ?? role}</td>
                <td>
                  <button className="lien" onClick={() => setFenetre(nom)}>
                    Modifier
                  </button>
                </td>
              </tr>
            ))}
          </tbody>
        </table>
      </div>

      {fenetre !== null && (
        <Modale
          titre={fenetre ? `Modifier ${fenetre}` : 'Ajouter un utilisateur'}
          action={fenetre ? 'Enregistrer' : 'Ajouter'}
          onFermer={() => setFenetre(null)}
          onValider={async (f) => {
            const nom = fenetre || String(f.get('nom')).trim()
            if (!nom) throw new Error('Le nom est obligatoire')
            // La même adresse crée ou modifie : sans ce contrôle, on écraserait un compte existant
            if (!fenetre && nom in (await api.utilisateurs())) throw new Error(`Le compte ${nom} existe déjà`)
            // Le serveur ne propose pas de supprimer un compte : on évite de perdre son propre accès
            const role = fenetre === session?.nom ? session.role : (f.get('role') as Role)
            await api.enregistrerUtilisateur(nom, String(f.get('motDePasse')), role)
            recharger()
          }}
        >
          {!fenetre && (
            <label>
              Nom
              <input name="nom" required maxLength={30} autoComplete="off" />
            </label>
          )}
          <label>
            {fenetre ? 'Nouveau mot de passe' : 'Mot de passe'}
            <input name="motDePasse" type="password" required minLength={6} autoComplete="new-password" />
          </label>
          {fenetre !== session?.nom && (
            <label>
              Rôle
              <select name="role" defaultValue={(fenetre && donnees[fenetre]) || 'TECHNICIEN'}>
                {Object.entries(ROLES).map(([v, l]) => (
                  <option key={v} value={v}>
                    {l}
                  </option>
                ))}
              </select>
            </label>
          )}
        </Modale>
      )}
    </>
  )
}
