package serveur.traitement;

import java.rmi.RemoteException;
import java.rmi.server.UnicastRemoteObject;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.NoSuchElementException;
import serveur.commun.Alerte;
import serveur.commun.Csv;
import serveur.commun.EtatIntervention;
import serveur.commun.Evenement;
import serveur.commun.Filtre;
import serveur.commun.Intervention;
import serveur.commun.Mesure;
import serveur.commun.Role;
import serveur.commun.Serre;
import serveur.commun.ServiceSerres;
import serveur.commun.Session;
import serveur.commun.StatistiqueCapteur;
import serveur.commun.Statistiques;
import serveur.commun.StatutSerre;
import serveur.stockage.Historique;

/**
 * L'objet distant RMI. L'API REST appelle les mêmes méthodes : les règles et les droits
 * sont donc écrits une seule fois. Chaque méthode vérifie d'abord le jeton.
 */
public class ServiceSerresImpl extends UnicastRemoteObject implements ServiceSerres {
    private final RegistreSerres registre;
    private final GestionnaireAlertes alertes;
    private final GestionnaireInterventions interventions;
    private final GestionnaireUtilisateurs utilisateurs;
    private final Historique historique;

    public ServiceSerresImpl(RegistreSerres registre, GestionnaireAlertes alertes,
                             GestionnaireInterventions interventions, GestionnaireUtilisateurs utilisateurs,
                             Historique historique) throws RemoteException {
        this.registre = registre;
        this.alertes = alertes;
        this.interventions = interventions;
        this.utilisateurs = utilisateurs;
        this.historique = historique;
    }

    // ---------- Connexion et comptes ----------

    @Override
    public Session connecter(String nom, String motDePasse) {
        return utilisateurs.connecter(nom, motDePasse);
    }

    @Override
    public void deconnecter(String jeton) {
        utilisateurs.deconnecter(jeton);
    }

    @Override
    public Map<String, Role> listerUtilisateurs(String jeton) {
        utilisateurs.verifierAdministrateur(jeton);
        return utilisateurs.listerRoles();
    }

    @Override
    public void enregistrerUtilisateur(String jeton, String nom, String motDePasse, Role role) {
        Session session = utilisateurs.verifierAdministrateur(jeton);
        if (session.getNom().equals(nom) && role != Role.ADMINISTRATEUR) {
            throw new IllegalArgumentException("un administrateur ne peut pas retirer son propre role");
        }
        utilisateurs.enregistrer(nom, motDePasse, role);
    }

    // ---------- Serres et mesures ----------

    @Override
    public List<Serre> listerSerres(String jeton, String id, String site, StatutSerre statut) {
        utilisateurs.verifier(jeton);
        List<Serre> resultat = new ArrayList<>();
        for (Serre s : registre.lister()) {
            if (contient(s.getId(), id) && contient(s.getSite(), site)
                    && (statut == null || s.getStatut() == statut)) {
                resultat.add(s);
            }
        }
        return resultat;
    }

    @Override
    public Serre consulterSerre(String jeton, String serreId) {
        utilisateurs.verifier(jeton);
        for (Serre s : registre.lister()) {
            if (s.getId().equals(serreId)) {
                return s;
            }
        }
        throw new NoSuchElementException("serre inconnue : " + serreId);
    }

    @Override
    public List<Mesure> listerMesures(String jeton, String serreId, LocalDateTime depuis, LocalDateTime jusqua) {
        utilisateurs.verifier(jeton);
        verifierSerre(serreId);
        return historique.lireMesures(serreId, depuis, jusqua);
    }

    @Override
    public Statistiques calculerStatistiques(String jeton, String serreId, LocalDateTime depuis,
                                             LocalDateTime jusqua) {
        utilisateurs.verifier(jeton);
        verifierSerre(serreId);
        List<Mesure> mesures = historique.lireMesures(serreId, depuis, jusqua);
        Map<String, StatistiqueCapteur> capteurs = new LinkedHashMap<>();
        for (String capteur : Mesure.CAPTEURS) {
            StatistiqueCapteur stat = new StatistiqueCapteur();
            for (Mesure m : mesures) {
                if (m.getValeur(capteur) != null) {
                    stat.ajouter(m.getValeur(capteur));
                }
            }
            if (stat.getNombre() > 0) {
                capteurs.put(capteur, stat);
            }
        }
        return new Statistiques(serreId, mesures.size(), capteurs,
                chercherAlertes(serreId, depuis, jusqua).size(),
                chercherInterventions(serreId, depuis, jusqua).size());
    }

    // ---------- Alertes et événements ----------

    @Override
    public List<Alerte> listerAlertes(String jeton, String serreId, boolean ouvertesSeulement) {
        utilisateurs.verifier(jeton);
        verifierSerre(serreId);
        List<Alerte> resultat = new ArrayList<>();
        for (Alerte a : chercherAlertes(serreId, null, null)) {
            if (a.estOuverte() || !ouvertesSeulement) {
                resultat.add(a);
            }
        }
        return resultat;
    }

    @Override
    public List<Evenement> listerEvenements(String jeton, String serreId, LocalDateTime depuis,
                                            LocalDateTime jusqua) {
        utilisateurs.verifier(jeton);
        verifierSerre(serreId);
        return historique.lireEvenements(serreId, depuis, jusqua);
    }

    // ---------- Interventions ----------

    @Override
    public List<Intervention> listerInterventions(String jeton, String serreId, EtatIntervention etat) {
        utilisateurs.verifier(jeton);
        verifierSerre(serreId);
        List<Intervention> resultat = new ArrayList<>();
        for (Intervention i : chercherInterventions(serreId, null, null)) {
            if (etat == null || i.getEtat() == etat) {
                resultat.add(i);
            }
        }
        return resultat;
    }

    @Override
    public List<String> listerEquipesLibres(String jeton) {
        utilisateurs.verifier(jeton);
        return interventions.equipesLibres();
    }

    @Override
    public Intervention creerIntervention(String jeton, String serreId, String description) {
        utilisateurs.verifier(jeton);
        return interventions.creer(serreId, description);
    }

    @Override
    public Intervention affecterIntervention(String jeton, int numero, String equipe) {
        utilisateurs.verifierAdministrateur(jeton);
        return interventions.affecter(numero, equipe);
    }

    @Override
    public Intervention prendreEnCharge(String jeton, int numero) {
        utilisateurs.verifier(jeton);
        return interventions.prendreEnCharge(numero);
    }

    @Override
    public Intervention cloturerIntervention(String jeton, int numero) {
        utilisateurs.verifier(jeton);
        return interventions.cloturer(numero);
    }

    // ---------- Export ----------

    @Override
    public String exporterCsv(String jeton, String type, String serreId, LocalDateTime depuis,
                              LocalDateTime jusqua) {
        utilisateurs.verifier(jeton);
        verifierSerre(serreId);
        switch (type) {
            case "mesures":
                return Csv.fichier(Mesure.COLONNES, historique.lireMesures(serreId, depuis, jusqua));
            case "alertes":
                return Csv.fichier(Alerte.COLONNES, chercherAlertes(serreId, depuis, jusqua));
            case "interventions":
                return Csv.fichier(Intervention.COLONNES, chercherInterventions(serreId, depuis, jusqua));
            default:
                throw new IllegalArgumentException("export inconnu : " + type);
        }
    }

    // ---------- Méthodes communes ----------

    /** null veut dire « toutes les serres ». */
    private void verifierSerre(String serreId) {
        if (serreId != null && !registre.existe(serreId)) {
            throw new NoSuchElementException("serre inconnue : " + serreId);
        }
    }

    /** Les alertes d'une serre (null : toutes) qui ont commencé pendant la période. */
    private List<Alerte> chercherAlertes(String serreId, LocalDateTime depuis, LocalDateTime jusqua) {
        Filtre filtre = new Filtre(serreId, depuis, jusqua);
        List<Alerte> resultat = new ArrayList<>();
        for (Alerte a : alertes.lister()) {
            if (filtre.accepte(a.getSerreId(), a.getDebut())) {
                resultat.add(a);
            }
        }
        return resultat;
    }

    /** Les interventions d'une serre (null : toutes) créées pendant la période. */
    private List<Intervention> chercherInterventions(String serreId, LocalDateTime depuis, LocalDateTime jusqua) {
        Filtre filtre = new Filtre(serreId, depuis, jusqua);
        List<Intervention> resultat = new ArrayList<>();
        for (Intervention i : interventions.lister()) {
            if (filtre.accepte(i.getSerreId(), i.getCreation())) {
                resultat.add(i);
            }
        }
        return resultat;
    }

    /** Une partie du texte suffit, sans distinguer les majuscules. */
    private static boolean contient(String texte, String recherche) {
        if (recherche == null) {
            return true;
        }
        return texte != null && texte.toLowerCase().contains(recherche.trim().toLowerCase());
    }
}
