import { StrictMode } from 'react'
import { createRoot } from 'react-dom/client'
import { BrowserRouter, Navigate, Route, Routes } from 'react-router-dom'
import '@fontsource-variable/atkinson-hyperlegible-next'
import './styles.css'
import { FournisseurAuth, RouteProtegee } from './auth/Auth'
import { Cadre } from './composants/Cadre'
import { Connexion } from './pages/Connexion'
import { TableauDeBord } from './pages/TableauDeBord'
import { DetailSerre } from './pages/DetailSerre'
import { Alertes } from './pages/Alertes'
import { Interventions } from './pages/Interventions'
import { Historique } from './pages/Historique'
import { Utilisateurs } from './pages/Utilisateurs'

createRoot(document.getElementById('root')!).render(
  <StrictMode>
    <BrowserRouter>
      <FournisseurAuth>
        <Routes>
          <Route path="/connexion" element={<Connexion />} />
          <Route element={<RouteProtegee />}>
            <Route element={<Cadre />}>
              <Route index element={<TableauDeBord />} />
              <Route path="serres/:id" element={<DetailSerre />} />
              <Route path="alertes" element={<Alertes />} />
              <Route path="interventions" element={<Interventions />} />
              <Route path="historique" element={<Historique />} />
              <Route element={<RouteProtegee role="ADMINISTRATEUR" />}>
                <Route path="utilisateurs" element={<Utilisateurs />} />
              </Route>
            </Route>
          </Route>
          <Route path="*" element={<Navigate to="/" replace />} />
        </Routes>
      </FournisseurAuth>
    </BrowserRouter>
  </StrictMode>,
)
