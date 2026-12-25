import { defineConfig, loadEnv } from 'vite'
import react from '@vitejs/plugin-react'

// En développement, le navigateur appelle /api sur le port de Vite, et Vite
// transmet la requête au serveur (simulé ou Java). Cela évite les problèmes CORS.
export default defineConfig(({ mode }) => {
  const env = loadEnv(mode, '.', 'VITE_')
  const cible = env.VITE_SERVEUR || 'http://localhost:8080'
  return {
    plugins: [react()],
    server: { port: 5173, proxy: { '/api': cible } },
    preview: { port: 4173, proxy: { '/api': cible } },
  }
})
