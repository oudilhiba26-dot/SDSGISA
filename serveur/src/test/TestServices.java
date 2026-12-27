package test;

import static test.OutilsTest.verifier;

import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.rmi.Naming;
import java.rmi.registry.LocateRegistry;
import java.util.List;
import serveur.acces.ApiRest;
import serveur.commun.AccesRefuseException;
import serveur.commun.AuthentificationException;
import serveur.commun.Message;
import serveur.commun.ServiceSerres;
import serveur.commun.StatistiqueCapteur;
import serveur.commun.StatutSerre;
import serveur.traitement.GestionnaireUtilisateurs;
import serveur.traitement.ServiceSerresImpl;

/** Teste les services par le réseau : un vrai client RMI et de vraies requêtes HTTP. */
public class TestServices {
    private static final int PORT_RMI = 11099;
    private static final int PORT_REST = 18080;

    /** Le service vu par un client RMI. */
    private static ServiceSerres service;
    private static String admin;
    private static String technicien;
    /** Le corps de la dernière réponse HTTP. */
    private static String reponse;

    public static void main(String[] args) throws Exception {
        ServeurDeTest serveur = new ServeurDeTest(OutilsTest.nouveauDossier());
        serveur.evenement(OutilsTest.identification("S1"));
        serveur.mesure("S1", "20.0", 10);
        serveur.mesure("S1", "30.0", 15);
        serveur.mesure("S2", "36.0", 10);

        GestionnaireUtilisateurs utilisateurs = new GestionnaireUtilisateurs(
                List.of("admin:ADMINISTRATEUR:admin123", "tech:TECHNICIEN:tech123"), 60, serveur.historique);
        ServiceSerres local = new ServiceSerresImpl(serveur.registre, serveur.alertes, serveur.interventions,
                utilisateurs, serveur.historique);
        LocateRegistry.createRegistry(PORT_RMI);
        Naming.rebind("rmi://localhost:" + PORT_RMI + "/" + ServiceSerres.NOM, local);
        new ApiRest(PORT_REST, local).demarrer();

        service = (ServiceSerres) Naming.lookup("rmi://localhost:" + PORT_RMI + "/" + ServiceSerres.NOM);
        connexionEtRoles();
        rechercheEtStatistiques();
        rest();
        OutilsTest.terminer();
    }

    private static void connexionEtRoles() throws Exception {
        try {
            service.connecter("admin", "faux");
            verifier("RMI : mauvais mot de passe refuse", false);
        } catch (AuthentificationException e) {
            verifier("RMI : mauvais mot de passe refuse", true);
        }
        admin = service.connecter("admin", "admin123").getJeton();
        technicien = service.connecter("tech", "tech123").getJeton();
        int numero = service.creerIntervention(technicien, "S1", "Verifier").getNumero();
        try {
            service.affecterIntervention(technicien, numero, "EQUIPE_1");
            verifier("RMI : le technicien ne peut pas affecter", false);
        } catch (AccesRefuseException e) {
            verifier("RMI : le technicien ne peut pas affecter", true);
        }
        verifier("RMI : l'administrateur peut affecter",
                service.affecterIntervention(admin, numero, "EQUIPE_1").getEquipe().equals("EQUIPE_1"));
    }

    private static void rechercheEtStatistiques() throws Exception {
        verifier("RMI : recherche par identifiant, site et statut",
                service.listerSerres(admin, "s1", null, null).size() == 1
                        && service.listerSerres(admin, null, "agadir", null).size() == 1
                        && service.listerSerres(admin, null, null, StatutSerre.ALERTE).get(0).getId().equals("S2"));
        StatistiqueCapteur stat = service.calculerStatistiques(admin, "S1", null, null).getCapteurs().get("temperature");
        verifier("RMI : statistiques", stat.getMin() == 20.0 && stat.getMax() == 30.0 && stat.getMoyenne() == 25.0);
        verifier("RMI : export CSV, 3 mesures et les noms de colonnes",
                service.exporterCsv(admin, "mesures", null, null, null).split("\n").length == 4);
    }

    private static void rest() throws Exception {
        verifier("REST : 401 sans connexion", appeler("GET", "/api/serres", null, null) == 401);
        appeler("POST", "/api/connexion", null, "{\"nom\":\"admin\",\"motDePasse\":\"admin123\"}");
        String jeton = new Message(reponse).texte("jeton");
        verifier("REST : liste des serres", appeler("GET", "/api/serres", jeton, null) == 200
                && reponse.contains("\"id\":\"S1\"") && reponse.contains("\"id\":\"S2\""));
        verifier("REST : 404 pour une serre inconnue", appeler("GET", "/api/serres/S9", jeton, null) == 404);
        verifier("REST : 400 pour une date invalide",
                appeler("GET", "/api/serres/S1/mesures?depuis=hier", jeton, null) == 400);

        appeler("POST", "/api/interventions", technicien, "{\"serreId\":\"S2\",\"description\":\"Aerer\"}");
        String adresse = "/api/interventions/" + new Message(reponse).texte("numero");
        verifier("REST : 403, le technicien ne peut pas affecter",
                appeler("POST", adresse + "/affectation", technicien, "{\"equipe\":\"EQUIPE_2\"}") == 403);
        verifier("REST : 409, l'equipe est deja occupee",
                appeler("POST", adresse + "/affectation", jeton, "{\"equipe\":\"EQUIPE_1\"}") == 409);
        verifier("REST : affectation, prise en charge et cloture",
                appeler("POST", adresse + "/affectation", jeton, "{\"equipe\":\"EQUIPE_2\"}") == 200
                        && appeler("POST", adresse + "/prise-en-charge", technicien, null) == 200
                        && appeler("POST", adresse + "/cloture", technicien, null) == 200
                        && reponse.contains("CLOTUREE"));

        String compte = "{\"motDePasse\":\"nouveau1\",\"role\":\"TECHNICIEN\"}";
        verifier("REST : creation d'un compte", appeler("PUT", "/api/utilisateurs/sara", jeton, compte) == 204
                && service.connecter("sara", "nouveau1").getNom().equals("sara"));
        verifier("REST : apres la deconnexion, le jeton ne marche plus",
                appeler("POST", "/api/deconnexion", jeton, null) == 204
                        && appeler("GET", "/api/serres", jeton, null) == 401);
    }

    /** Envoie une requête HTTP. Renvoie le code de la réponse et garde son contenu dans reponse. */
    private static int appeler(String methode, String adresse, String jeton, String corps) throws Exception {
        URL url = new URL("http://localhost:" + PORT_REST + adresse);
        HttpURLConnection connexion = (HttpURLConnection) url.openConnection();
        connexion.setRequestMethod(methode);
        if (jeton != null) {
            connexion.setRequestProperty("Authorization", "Bearer " + jeton);
        }
        if (corps != null) {
            connexion.setDoOutput(true);
            connexion.getOutputStream().write(corps.getBytes(StandardCharsets.UTF_8));
        }
        int code = connexion.getResponseCode();
        if (code < 400) {
            reponse = new String(connexion.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
        }
        return code;
    }
}
