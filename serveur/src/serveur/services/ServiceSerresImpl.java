package serveur.services;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.DoubleSummaryStatistics;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.NoSuchElementException;
import java.util.concurrent.atomic.AtomicLong;
import java.util.stream.Collectors;
import serveur.commun.Alerte;
import serveur.commun.EtatIntervention;
import serveur.commun.Evenement;
import serveur.commun.FicheSerre;
import serveur.commun.Heure;
import serveur.commun.Intervention;
import serveur.commun.Mesure;
import serveur.commun.Role;
import serveur.commun.ServiceSerres;
import serveur.commun.Session;
import serveur.commun.Statistiques;
import serveur.commun.StatutSerre;
import serveur.commun.TypeExport;
import serveur.stockage.Historique;
import serveur.traitement.EtatSerre;
import serveur.traitement.GestionnaireAlertes;
import serveur.traitement.GestionnaireInterventions;
import serveur.traitement.GestionnaireUtilisateurs;
import serveur.traitement.RegistreSerres;

/**
 * Le code des services, écrit une seule fois pour RMI et pour REST : les deux accès
 * ont donc les mêmes règles et les mêmes droits. Chaque méthode vérifie d'abord le jeton.
 */
public class ServiceSerresImpl implements ServiceSerres {
    private final RegistreSerres registre;
    private final GestionnaireAlertes alertes;
    private final GestionnaireInterventions interventions;
    private final GestionnaireUtilisateurs utilisateurs;
    private final Historique historique;

    public ServiceSerresImpl(RegistreSerres registre, GestionnaireAlertes alertes,
                             GestionnaireInterventions interventions, GestionnaireUtilisateurs utilisateurs,
                             Historique historique) {
        this.registre = registre;
        this.alertes = alertes;
        this.interventions = interventions;
        this.utilisateurs = utilisateurs;
        this.historique = historique;
    }

    @Override
    public Session connecter(String nom, String motDePasse) {
        return utilisateurs.connecter(nom, motDePasse);
    }

    @Override
    public void deconnecter(String jeton) {
        utilisateurs.deconnecter(jeton);
    }

    // ---------- Serres ----------

    @Override
    public List<FicheSerre> listerSerres(String jeton, String id, String site, StatutSerre statut) {
        utilisateurs.verifier(jeton);
        return registre.lister().stream()
                .map(this::fiche)
                .filter(f -> contient(f.getId(), id) && contient(f.getSite(), site)
                        && (statut == null || f.getStatut() == statut))
                .collect(Collectors.toList());
    }

    @Override
    public FicheSerre consulterSerre(String jeton, String serreId) {
        utilisateurs.verifier(jeton);
        return fiche(trouver(serreId));
    }

    @Override
    public List<Mesure> listerMesures(String jeton, String serreId, LocalDateTime depuis, LocalDateTime jusqua) {
        utilisateurs.verifier(jeton);
        trouver(serreId);
        return mesures(serreId, depuis, jusqua);
    }

    @Override
    public Statistiques calculerStatistiques(String jeton, String serreId, LocalDateTime depuis,
                                             LocalDateTime jusqua) {
        utilisateurs.verifier(jeton);
        trouver(serreId);
        Map<String, DoubleSummaryStatistics> calculs = new LinkedHashMap<>();
        Mesure.CAPTEURS.forEach(capteur -> calculs.put(capteur, new DoubleSummaryStatistics()));
        AtomicLong nombreMesures = new AtomicLong();
        lire(() -> historique.parcourirMesures(serreId, depuis, jusqua, m -> {
            nombreMesures.incrementAndGet();
            calculs.forEach((capteur, calcul) -> {
                if (m.valeur(capteur) != null) {
                    calcul.accept(m.valeur(capteur));
                }
            });
        }));
        Map<String, Statistiques.Capteur> capteurs = new LinkedHashMap<>();
        calculs.forEach((capteur, calcul) -> {
            if (calcul.getCount() > 0) {
                double moyenne = Math.round(calcul.getAverage() * 10) / 10.0;
                capteurs.put(capteur, new Statistiques.Capteur(calcul.getMin(), calcul.getMax(), moyenne));
            }
        });
        return new Statistiques(serreId, nombreMesures.get(), capteurs,
                alertesDebutees(serreId, depuis, jusqua).size(), interventionsCreees(serreId, depuis, jusqua).size());
    }

    // ---------- Alertes, événements et interventions ----------

    @Override
    public List<Alerte> listerAlertes(String jeton, String serreId, boolean ouvertesSeulement) {
        utilisateurs.verifier(jeton);
        verifierFiltre(serreId);
        return alertesDebutees(serreId, null, null).stream()
                .filter(a -> a.estOuverte() || !ouvertesSeulement)
                .collect(Collectors.toList());
    }

    @Override
    public List<Evenement> listerEvenements(String jeton, String serreId, LocalDateTime depuis,
                                            LocalDateTime jusqua) {
        utilisateurs.verifier(jeton);
        verifierFiltre(serreId);
        List<Evenement> evenements = new ArrayList<>();
        lire(() -> historique.parcourirEvenements(serreId, depuis, jusqua, evenements::add));
        return evenements;
    }

    @Override
    public List<Intervention> listerInterventions(String jeton, String serreId, EtatIntervention etat) {
        utilisateurs.verifier(jeton);
        verifierFiltre(serreId);
        return interventionsCreees(serreId, null, null).stream()
                .filter(i -> etat == null || i.getEtat() == etat)
                .collect(Collectors.toList());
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

    // ---------- Export et comptes ----------

    @Override
    public String exporterCsv(String jeton, TypeExport type, String serreId, LocalDateTime depuis,
                              LocalDateTime jusqua) {
        utilisateurs.verifier(jeton);
        if (type == null) {
            throw new IllegalArgumentException("type d'export obligatoire");
        }
        verifierFiltre(serreId);
        switch (type) {
            case ALERTES:
                return historique.exporter(type, alertesDebutees(serreId, depuis, jusqua));
            case INTERVENTIONS:
                return historique.exporter(type, interventionsCreees(serreId, depuis, jusqua));
            default:
                return historique.exporter(type, mesures(serreId, depuis, jusqua));
        }
    }

    @Override
    public Map<String, Role> listerUtilisateurs(String jeton) {
        utilisateurs.verifierAdministrateur(jeton);
        return utilisateurs.roles();
    }

    @Override
    public void enregistrerUtilisateur(String jeton, String nom, String motDePasse, Role role) {
        Session session = utilisateurs.verifierAdministrateur(jeton);
        if (session.getNom().equals(nom) && role != Role.ADMINISTRATEUR) {
            throw new IllegalArgumentException("un administrateur ne peut pas retirer son propre role");
        }
        utilisateurs.enregistrer(nom, motDePasse, role);
    }

    // ---------- Outils ----------

    private EtatSerre trouver(String serreId) {
        EtatSerre serre = serreId == null ? null : registre.trouver(serreId);
        if (serre == null) {
            throw new NoSuchElementException("serre inconnue : " + serreId);
        }
        return serre;
    }

    /** Un filtre null veut dire « toutes les serres », mais une serre inconnue est une erreur. */
    private void verifierFiltre(String serreId) {
        if (serreId != null) {
            trouver(serreId);
        }
    }

    private FicheSerre fiche(EtatSerre serre) {
        return serre.fiche(alertes.statut(serre.getId()));
    }

    private interface Lecture {
        void lire() throws IOException;
    }

    /** Une erreur du disque devient une erreur interne : l'utilisateur ne peut pas la corriger. */
    private static void lire(Lecture lecture) {
        try {
            lecture.lire();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private List<Mesure> mesures(String serreId, LocalDateTime depuis, LocalDateTime jusqua) {
        List<Mesure> mesures = new ArrayList<>();
        lire(() -> historique.parcourirMesures(serreId, depuis, jusqua, mesures::add));
        return mesures;
    }

    private List<Alerte> alertesDebutees(String serreId, LocalDateTime depuis, LocalDateTime jusqua) {
        return alertes.lister().stream()
                .filter(a -> serreId == null || a.getSerreId().equals(serreId))
                .filter(a -> Heure.estEntre(a.getDebut(), depuis, jusqua))
                .collect(Collectors.toList());
    }

    private List<Intervention> interventionsCreees(String serreId, LocalDateTime depuis, LocalDateTime jusqua) {
        return interventions.lister().stream()
                .filter(i -> serreId == null || i.getSerreId().equals(serreId))
                .filter(i -> Heure.estEntre(i.getCreation(), depuis, jusqua))
                .collect(Collectors.toList());
    }

    private static boolean contient(String texte, String recherche) {
        return recherche == null
                || (texte != null && texte.toLowerCase().contains(recherche.trim().toLowerCase()));
    }
}
