package test;

import static test.OutilsTest.date;
import static test.OutilsTest.evenementConfigure;
import static test.OutilsTest.identification;
import static test.OutilsTest.mesure;
import static test.OutilsTest.terminer;
import static test.OutilsTest.verifier;

import java.io.IOException;
import java.net.ServerSocket;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Files;
import java.nio.file.Path;
import java.rmi.Naming;
import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.List;
import java.util.NoSuchElementException;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import serveur.acces.ApiRest;
import serveur.acces.ServeurRmi;
import serveur.commun.AccesRefuseException;
import serveur.commun.AuthentificationException;
import serveur.commun.Evenement;
import serveur.commun.Role;
import serveur.commun.ServiceSerres;
import serveur.commun.Session;
import serveur.commun.Statistiques;
import serveur.commun.StatutSerre;
import serveur.commun.TypeExport;
import serveur.json.LecteurJson;
import serveur.services.ServiceSerresImpl;
import serveur.stockage.Historique;
import serveur.traitement.GestionnaireUtilisateurs;

/** Teste les services par le réseau : un vrai client RMI et de vraies requêtes HTTP. */
public class TestServices {
    private static final HttpClient HTTP = HttpClient.newHttpClient();
    private static final List<String> COMPTES =
            Arrays.asList("admin:ADMINISTRATEUR:admin123", "tech:TECHNICIEN:tech123");

    private static Path dossier;
    private static Historique historique;
    private static ApiRest rest;
    /** Le service vu par un client RMI. */
    private static ServiceSerres distant;
    private static String admin;
    private static String technicien;

    public static void main(String[] args) throws Exception {
        dossier = ServeurDeTest.nouveauDossier();
        ServeurDeTest serveur = new ServeurDeTest(dossier, "E1", "E2");
        historique = serveur.historique;
        GestionnaireUtilisateurs utilisateurs = new GestionnaireUtilisateurs(60, historique);
        utilisateurs.charger(COMPTES);
        ServiceSerresImpl service = new ServiceSerresImpl(serveur.registre, serveur.alertes, serveur.interventions,
                utilisateurs, historique);
        preparerSerres(serveur);

        int portRmi = portLibre();
        ServeurRmi rmi = new ServeurRmi(portRmi, "localhost");
        rmi.demarrer(service);
        rest = new ApiRest(0, 4, "*", service);
        rest.demarrer();
        try {
            distant = (ServiceSerres) Naming.lookup("rmi://localhost:" + portRmi + "/" + ServiceSerres.NOM);
            connexionEtRoles();
            rechercheRmi();
            statistiquesEtExport();
            evenements();
            demandesIncorrectesRmi();
            memeEquipeParRmi();
            connexionRest();
            lectureRest();
            interventionsRest();
            erreursRest();
            comptes();
            connexionPendantChangement();
            comptesInitiaux();
        } finally {
            rest.arreter();
            rmi.arreter();
        }
        terminer();
    }

    /** S1 est normale, S2 a une température trop élevée puis une panne. */
    private static void preparerSerres(ServeurDeTest serveur) {
        serveur.evenement(identification("S1", "Serre \\\"A\\\" é"));
        serveur.mesure("S1", "20.0", 0);
        serveur.mesure("S1", "25.0", 5);
        serveur.mesure("S1", "30.5", 10);
        serveur.mesure("S2", "36.0", 0);
        serveur.mesure("S2", "null", 5);
        serveur.evenement(evenementConfigure("S2", "Porte ouverte", 20));
    }

    private static void connexionEtRoles() throws Exception {
        verifier("RMI : mauvais mot de passe, compte inconnu et faux jeton refuses",
                lance(AuthentificationException.class, () -> distant.connecter("admin", "faux"))
                        && lance(AuthentificationException.class, () -> distant.connecter("inconnu", "admin123"))
                        && lance(AuthentificationException.class, () -> distant.listerSerres("faux", null, null, null)));
        admin = distant.connecter("admin", "admin123").getJeton();
        technicien = distant.connecter("tech", "tech123").getJeton();
        int n = distant.creerIntervention(technicien, "S1", "Verifier").getNumero();
        verifier("RMI : le technicien ne peut pas affecter, l'administrateur oui",
                lance(AccesRefuseException.class, () -> distant.affecterIntervention(technicien, n, "E1"))
                        && "E1".equals(distant.affecterIntervention(admin, n, "E1").getEquipe()));
        distant.prendreEnCharge(technicien, n);
        distant.cloturerIntervention(technicien, n);
        verifier("les mots de passe ne sont pas ecrits dans le fichier",
                !new String(Files.readAllBytes(dossier.resolve("utilisateurs.csv"))).contains("admin123"));
    }

    private static void rechercheRmi() throws Exception {
        verifier("RMI : recherche par identifiant, site et statut",
                distant.listerSerres(admin, null, null, null).size() == 2
                        && distant.listerSerres(admin, "s1", null, null).size() == 1
                        && distant.listerSerres(admin, null, "agad", null).size() == 1
                        && distant.listerSerres(admin, null, "Rabat", null).isEmpty()
                        && distant.listerSerres(admin, null, null, StatutSerre.ALERTE).get(0).getId().equals("S2"));
    }

    private static void statistiquesEtExport() throws Exception {
        Statistiques stats = distant.calculerStatistiques(admin, "S1", null, null);
        Statistiques.Capteur temperature = stats.getCapteurs().get("temperature");
        verifier("statistiques : minimum, maximum, moyenne", stats.getNombreMesures() == 3
                && temperature.getMin() == 20.0 && temperature.getMax() == 30.5 && temperature.getMoyenne() == 25.2);
        verifier("statistiques d'une periode, et capteur en panne non compte",
                distant.calculerStatistiques(admin, "S1", date(5), date(10)).getNombreMesures() == 2
                        && distant.calculerStatistiques(admin, "S2", null, null).getCapteurs().get("temperature").getMin() == 36.0);
        verifier("export CSV : une ligne par element, et l'en-tete",
                distant.exporterCsv(admin, TypeExport.MESURES, null, null, null).split("\n").length == 6
                        && distant.exporterCsv(admin, TypeExport.MESURES, "S1", date(5), null).split("\n").length == 3
                        && distant.exporterCsv(admin, TypeExport.ALERTES, "S2", null, null).split("\n").length == 3
                        && distant.exporterCsv(admin, TypeExport.INTERVENTIONS, null, null, null).contains("CLOTUREE"));
    }

    private static void evenements() throws Exception {
        List<Evenement> tous = distant.listerEvenements(technicien, null, null, null);
        verifier("RMI : evenements des agents, avec leur date et leur date de reception", tous.size() == 2
                && tous.get(1).getMessage().equals("Porte ouverte") && tous.get(1).getDate().equals(date(20))
                && distant.listerEvenements(admin, "S2", null, null).size() == 1
                && distant.listerEvenements(admin, null, LocalDateTime.now().plusMinutes(1), null).isEmpty());
        verifier("REST : evenements recents d'une serre", appeler("GET", "/api/evenements?serre=S2", technicien, null).body()
                .endsWith(",\"date\":\"2026-12-25T10:30:20\",\"serreId\":\"S2\",\"type\":\"EVENEMENT_CONFIGURE\","
                        + "\"capteur\":null,\"valeur\":null,\"message\":\"Porte ouverte\"}]"));
        verifier("REST : 401 sans connexion", statut("GET", "/api/evenements", null) == 401);
    }

    private static void demandesIncorrectesRmi() throws Exception {
        verifier("RMI : intervention sans serre ou sans description refusee avec une explication",
                lance(IllegalArgumentException.class, () -> distant.creerIntervention(admin, null, "x"))
                        && lance(IllegalArgumentException.class, () -> distant.creerIntervention(admin, "S1", null)));
        verifier("RMI : serre inconnue, la meme erreur pour tous les services",
                lance(NoSuchElementException.class, () -> distant.creerIntervention(admin, "XX", "x"))
                        && lance(NoSuchElementException.class, () -> distant.listerAlertes(admin, "XX", false))
                        && lance(NoSuchElementException.class, () -> distant.listerInterventions(admin, "XX", null))
                        && lance(NoSuchElementException.class, () -> distant.listerEvenements(admin, "XX", null, null))
                        && lance(NoSuchElementException.class,
                                () -> distant.exporterCsv(admin, TypeExport.MESURES, "XX", null, null)));
    }

    private static void memeEquipeParRmi() throws Exception {
        AtomicInteger reussites = new AtomicInteger();
        Thread[] clients = new Thread[10];
        for (int i = 0; i < clients.length; i++) {
            int n = distant.creerIntervention(admin, "S1", "Test " + i).getNumero();
            clients[i] = new Thread(() -> {
                try {
                    distant.affecterIntervention(admin, n, "E1");
                    reussites.incrementAndGet();
                } catch (IOException | IllegalStateException e) {
                    // refus attendu : l'équipe est déjà prise
                }
            });
        }
        for (Thread client : clients) {
            client.start();
        }
        for (Thread client : clients) {
            client.join();
        }
        verifier("RMI : 10 clients veulent la meme equipe, un seul l'obtient", reussites.get() == 1
                && distant.listerEquipesLibres(admin).equals(Arrays.asList("E2")));
    }

    private static void connexionRest() throws Exception {
        HttpResponse<String> reponse = appeler("POST", "/api/connexion", null,
                "{\"nom\":\"admin\",\"motDePasse\":\"admin123\"}");
        String jeton = (String) LecteurJson.lire(reponse.body()).get("jeton");
        verifier("REST : connexion, le jeton fonctionne puis plus apres la deconnexion", reponse.statusCode() == 200
                && statut("GET", "/api/serres", jeton) == 200
                && statut("POST", "/api/deconnexion", jeton) == 204
                && statut("GET", "/api/serres", jeton) == 401);
        verifier("REST : 401 sans connexion ou avec un mauvais mot de passe", statut("GET", "/api/serres", null) == 401
                && appeler("POST", "/api/connexion", null, "{\"nom\":\"admin\",\"motDePasse\":\"x\"}").statusCode() == 401);
    }

    private static void lectureRest() throws Exception {
        String serres = appeler("GET", "/api/serres?site=agadir", admin, null).body();
        verifier("REST : recherche, guillemets et accents corrects", serres.startsWith("[{\"id\":\"S1\"")
                && serres.contains("\"nom\":\"Serre \\\"A\\\" é\"") && !serres.contains("\"S2\""));
        String s2 = appeler("GET", "/api/serres/S2", admin, null).body();
        verifier("REST : detail d'une serre avec un capteur en panne", s2.contains("\"statut\":\"ALERTE\"")
                && s2.contains("\"capteursEnPanne\":[\"temperature\"]") && s2.contains("\"nom\":null"));
        String mesures = appeler("GET", "/api/serres/S2/mesures?depuis=2026-12-25T10:30:05", admin, null).body();
        verifier("REST : mesures d'une periode", mesures.endsWith(
                "\"date\":\"2026-12-25T10:30:05\",\"serreId\":\"S2\",\"temperature\":null,\"humiditeAir\":60.0,"
                        + "\"humiditeSol\":50.0}]") && mesures.split("reception").length == 2);
        verifier("REST : alertes ouvertes d'une serre",
                appeler("GET", "/api/alertes?serre=S2&ouvertes=true", admin, null).body().split("numero").length == 3);
        HttpResponse<String> csv = appeler("GET", "/api/export/mesures?serre=S1", admin, null);
        verifier("REST : export CSV", csv.body().startsWith("\uFEFFreception;") && csv.body().split("\n").length == 4
                && csv.headers().firstValue("Content-Type").orElse("").startsWith("text/csv"));
    }

    private static void interventionsRest() throws Exception {
        HttpResponse<String> creation = appeler("POST", "/api/interventions", technicien,
                "{\"serreId\":\"S2\",\"description\":\"Changer le capteur\"}");
        String numero = creation.body().replaceAll(".*\"numero\":(\\d+).*", "$1");
        String adresse = "/api/interventions/" + numero;
        verifier("REST : creation par un technicien (201)", creation.statusCode() == 201);
        verifier("REST : affectation refusee au technicien (403), equipe occupee (409), puis acceptee",
                appeler("POST", adresse + "/affectation", technicien, "{\"equipe\":\"E2\"}").statusCode() == 403
                        && appeler("POST", adresse + "/affectation", admin, "{\"equipe\":\"E1\"}").statusCode() == 409
                        && appeler("POST", adresse + "/affectation", admin, "{\"equipe\":\"E2\"}").statusCode() == 200);
        verifier("REST : prise en charge puis cloture", statut("POST", adresse + "/prise-en-charge", technicien) == 200
                && statut("POST", adresse + "/cloture", technicien) == 200
                && appeler("GET", "/api/interventions?serre=S2&etat=CLOTUREE", admin, null).body().contains(":" + numero + ","));
    }

    private static void erreursRest() throws Exception {
        verifier("REST : 404 adresse, serre et intervention inconnues", statut("GET", "/api/rien", admin) == 404
                && statut("GET", "/api/serres/INCONNUE", admin) == 404
                && statut("POST", "/api/interventions/999/cloture", admin) == 404
                && statut("GET", "/api/alertes?serre=INCONNUE", admin) == 404
                && appeler("POST", "/api/interventions", admin,
                        "{\"serreId\":\"INCONNUE\",\"description\":\"x\"}").statusCode() == 404);
        verifier("REST : 400 demande incorrecte, 405 mauvaise methode",
                appeler("POST", "/api/interventions", admin, "{oups").statusCode() == 400
                        && statut("GET", "/api/serres/S1/mesures?depuis=hier", admin) == 400
                        && statut("GET", "/api/serres?statut=BIZARRE", admin) == 400
                        && statut("PUT", "/api/serres", admin) == 405);
        HttpResponse<String> options = appeler("OPTIONS", "/api/serres", null, null);
        verifier("REST : le site Web a le droit d'appeler l'API (CORS)", options.statusCode() == 204
                && options.headers().firstValue("Access-Control-Allow-Origin").orElse("").equals("*"));
    }

    private static void comptes() throws Exception {
        String compte = "{\"motDePasse\":\"nouveau1\",\"role\":\"TECHNICIEN\"}";
        verifier("comptes : reserves a l'administrateur", statut("GET", "/api/utilisateurs", technicien) == 403
                && appeler("PUT", "/api/utilisateurs/sara", technicien, compte).statusCode() == 403);
        verifier("comptes : creation, puis connexion", appeler("PUT", "/api/utilisateurs/sara", admin, compte).statusCode() == 204
                && distant.connecter("sara", "nouveau1").getRole() == Role.TECHNICIEN
                && distant.listerUtilisateurs(admin).size() == 3);
        verifier("comptes : nom invalide, mot de passe court et perte du dernier role refuses",
                lance(IllegalArgumentException.class, () -> distant.enregistrerUtilisateur(admin, "a;b", "secret1", Role.TECHNICIEN))
                        && lance(IllegalArgumentException.class, () -> distant.enregistrerUtilisateur(admin, "ali", "abc", Role.TECHNICIEN))
                        && lance(IllegalArgumentException.class, () -> distant.enregistrerUtilisateur(admin, "admin", "secret1", Role.TECHNICIEN)));
        distant.enregistrerUtilisateur(admin, "tech", "change99", Role.TECHNICIEN);
        verifier("nouveau mot de passe : l'ancienne session est fermee", statut("GET", "/api/serres", technicien) == 401);
        GestionnaireUtilisateurs apresRedemarrage = new GestionnaireUtilisateurs(60, historique);
        apresRedemarrage.charger(COMPTES);
        verifier("apres un redemarrage : le nouveau mot de passe est garde",
                apresRedemarrage.connecter("tech", "change99") != null
                        && lance(AuthentificationException.class, () -> apresRedemarrage.connecter("tech", "tech123")));
    }

    /** Le compte change pendant que quelqu'un se connecte : la session de l'ancien rôle ne doit pas rester. */
    private static void connexionPendantChangement() throws Exception {
        int anciennesSessions = 0;
        for (int i = 0; i < 20; i++) {
            distant.enregistrerUtilisateur(admin, "croise", "ancien99", Role.ADMINISTRATEUR);
            AtomicReference<Session> ancienne = new AtomicReference<>();
            int attenteMs = 2 * i; // pour croiser les deux actions à des moments différents
            Thread connexion = new Thread(() -> {
                try {
                    Thread.sleep(attenteMs);
                    ancienne.set(distant.connecter("croise", "ancien99"));
                } catch (Exception e) {
                    // refus normal : le mot de passe a déjà changé
                }
            });
            connexion.start();
            distant.enregistrerUtilisateur(admin, "croise", "nouveau99", Role.TECHNICIEN);
            connexion.join();
            if (ancienne.get() != null && !lance(AuthentificationException.class,
                    () -> distant.listerUtilisateurs(ancienne.get().getJeton()))) {
                anciennesSessions++;
            }
        }
        verifier("comptes : aucune ancienne session apres une connexion pendant le changement", anciennesSessions == 0);
    }

    private static void comptesInitiaux() throws Exception {
        ServeurDeTest serveur = new ServeurDeTest(ServeurDeTest.nouveauDossier());
        GestionnaireUtilisateurs utilisateurs = new GestionnaireUtilisateurs(60, serveur.historique);
        verifier("comptes initiaux : une erreur dans le deuxieme, aucun n'est cree",
                lance(IllegalArgumentException.class, () -> utilisateurs.charger(
                        Arrays.asList("admin:ADMINISTRATEUR:admin123", "tech:TECHNICIEN:abc")))
                        && utilisateurs.roles().isEmpty());
        utilisateurs.charger(COMPTES);
        verifier("comptes initiaux : apres la correction, tous sont crees", utilisateurs.roles().size() == 2);
    }

    // ---------- Outils ----------

    private interface Demande {
        void executer() throws Exception;
    }

    private static boolean lance(Class<? extends Exception> attendue, Demande demande) {
        try {
            demande.executer();
            return false;
        } catch (Exception e) {
            return attendue.isInstance(e);
        }
    }

    private static HttpResponse<String> appeler(String methode, String adresse, String jeton, String corps)
            throws Exception {
        HttpRequest.Builder requete = HttpRequest.newBuilder(URI.create("http://localhost:" + rest.getPort() + adresse))
                .method(methode, corps == null ? HttpRequest.BodyPublishers.noBody()
                        : HttpRequest.BodyPublishers.ofString(corps));
        if (jeton != null) {
            requete.header("Authorization", "Bearer " + jeton);
        }
        return HTTP.send(requete.build(), HttpResponse.BodyHandlers.ofString());
    }

    private static int statut(String methode, String adresse, String jeton) throws Exception {
        return appeler(methode, adresse, jeton, null).statusCode();
    }

    private static int portLibre() throws IOException {
        try (ServerSocket socket = new ServerSocket(0)) {
            return socket.getLocalPort();
        }
    }
}
