package serveur.acces;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.NoSuchElementException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import serveur.commun.AccesRefuseException;
import serveur.commun.AuthentificationException;
import serveur.commun.Choix;
import serveur.commun.EtatIntervention;
import serveur.commun.Role;
import serveur.commun.ServiceSerres;
import serveur.commun.StatutSerre;
import serveur.commun.TypeExport;
import serveur.json.EcrivainJson;
import serveur.json.Message;

/**
 * L'API REST utilisée par l'interface Web. Elle traduit chaque requête HTTP en un appel
 * au service, puis le résultat en JSON. Les adresses sont décrites dans API.md.
 */
public class ApiRest {
    private static final String CSV = "text/csv";
    private static final String JSON = "application/json";
    /** Sans dates, on renvoie la dernière heure de mesures ou d'événements : assez pour un graphique, sans tout envoyer. */
    private static final int HEURES_PAR_DEFAUT = 1;

    /** Ce qu'il faut faire pour une adresse. Un résultat null donne une réponse vide. */
    private interface Action {
        Object executer(Requete requete) throws IOException;
    }

    private static class Route {
        final String methode;
        final Pattern modele;
        final int statut;
        final String format;
        final Action action;

        Route(String methode, String adresse, int statut, String format, Action action) {
            this.methode = methode;
            this.modele = Pattern.compile(adresse.replace("{}", "([^/]+)"));
            this.statut = statut;
            this.format = format;
            this.action = action;
        }
    }

    private final HttpServer serveur;
    private final ExecutorService groupe;
    private final String origineAutorisee;
    private final List<Route> routes = new ArrayList<>();

    /** origineAutorisee : l'adresse du site Web qui a le droit d'appeler l'API (CORS), ou *. */
    public ApiRest(int port, int nombreThreads, String origineAutorisee, ServiceSerres service)
            throws IOException {
        this.origineAutorisee = origineAutorisee;
        this.serveur = HttpServer.create(new InetSocketAddress(port), 0);
        this.groupe = Executors.newFixedThreadPool(nombreThreads);
        serveur.setExecutor(groupe);
        serveur.createContext("/", this::traiter);
        definirRoutes(service);
    }

    private void definirRoutes(ServiceSerres service) {
        ajouter("POST", "/api/connexion", r -> {
            Message corps = r.corps();
            return service.connecter(corps.texte("nom"), corps.texte("motDePasse"));
        });
        ajouter("POST", "/api/deconnexion", r -> {
            service.deconnecter(r.jeton());
            return null;
        });

        ajouter("GET", "/api/serres", r -> service.listerSerres(r.jeton(), r.parametre("id"), r.parametre("site"),
                r.choix("statut", StatutSerre.class)));
        ajouter("GET", "/api/serres/{}", r -> service.consulterSerre(r.jeton(), r.variable()));
        ajouter("GET", "/api/serres/{}/mesures", r ->
                service.listerMesures(r.jeton(), r.variable(), depuisOuDefaut(r), r.date("jusqua")));
        ajouter("GET", "/api/serres/{}/statistiques", r ->
                service.calculerStatistiques(r.jeton(), r.variable(), r.date("depuis"), r.date("jusqua")));

        ajouter("GET", "/api/alertes", r -> service.listerAlertes(r.jeton(), r.parametre("serre"),
                "true".equals(r.parametre("ouvertes"))));
        ajouter("GET", "/api/evenements", r ->
                service.listerEvenements(r.jeton(), r.parametre("serre"), depuisOuDefaut(r), r.date("jusqua")));

        ajouter("GET", "/api/interventions", r -> service.listerInterventions(r.jeton(), r.parametre("serre"),
                r.choix("etat", EtatIntervention.class)));
        routes.add(new Route("POST", "/api/interventions", 201, JSON, r -> {
            Message corps = r.corps();
            return service.creerIntervention(r.jeton(), corps.texte("serreId"), corps.texte("description"));
        }));
        ajouter("POST", "/api/interventions/{}/affectation", r ->
                service.affecterIntervention(r.jeton(), r.numero(), r.corps().texte("equipe")));
        ajouter("POST", "/api/interventions/{}/prise-en-charge", r ->
                service.prendreEnCharge(r.jeton(), r.numero()));
        ajouter("POST", "/api/interventions/{}/cloture", r -> service.cloturerIntervention(r.jeton(), r.numero()));
        ajouter("GET", "/api/equipes-libres", r -> service.listerEquipesLibres(r.jeton()));

        routes.add(new Route("GET", "/api/export/{}", 200, CSV, r ->
                service.exporterCsv(r.jeton(), Choix.lire(r.variable(), TypeExport.class),
                        r.parametre("serre"), r.date("depuis"), r.date("jusqua"))));

        ajouter("GET", "/api/utilisateurs", r -> service.listerUtilisateurs(r.jeton()));
        ajouter("PUT", "/api/utilisateurs/{}", r -> {
            Message corps = r.corps();
            service.enregistrerUtilisateur(r.jeton(), r.variable(), corps.texte("motDePasse"),
                    Choix.lire(corps.texte("role"), Role.class));
            return null;
        });
    }

    private void ajouter(String methode, String adresse, Action action) {
        routes.add(new Route(methode, adresse, 200, JSON, action));
    }

    private static LocalDateTime depuisOuDefaut(Requete r) {
        if (r.date("depuis") != null) {
            return r.date("depuis");
        }
        LocalDateTime fin = r.date("jusqua") == null ? LocalDateTime.now() : r.date("jusqua");
        return fin.minusHours(HEURES_PAR_DEFAUT);
    }

    public void demarrer() {
        serveur.start();
    }

    public int getPort() {
        return serveur.getAddress().getPort();
    }

    /** Laisse une seconde aux requêtes en cours pour se terminer. */
    public void arreter() {
        serveur.stop(1);
        groupe.shutdown();
    }

    // ---------- Traitement d'une requête ----------

    private void traiter(HttpExchange echange) {
        try {
            echange.getResponseHeaders().set("Access-Control-Allow-Origin", origineAutorisee);
            if (echange.getRequestMethod().equals("OPTIONS")) {
                // Question posée par le navigateur avant d'appeler l'API depuis un autre site
                echange.getResponseHeaders().set("Access-Control-Allow-Methods", "GET, POST, PUT");
                echange.getResponseHeaders().set("Access-Control-Allow-Headers", "Authorization, Content-Type");
                envoyer(echange, 204, JSON, null);
                return;
            }
            try {
                executer(echange);
            } catch (RuntimeException e) {
                int statut = statutErreur(e);
                if (statut == 500) {
                    System.out.println("[REST] erreur imprevue : " + e);
                }
                String message = statut == 500 ? "erreur interne du serveur" : e.getMessage();
                envoyer(echange, statut, JSON, EcrivainJson.ecrire(Map.of("erreur", message)));
            }
        } catch (IOException e) {
            System.out.println("[REST] connexion interrompue : " + e.getMessage());
        } finally {
            echange.close();
        }
    }

    private void executer(HttpExchange echange) throws IOException {
        boolean adresseConnue = false;
        for (Route route : routes) {
            Matcher chemin = route.modele.matcher(echange.getRequestURI().getRawPath());
            if (chemin.matches()) {
                adresseConnue = true;
                if (route.methode.equals(echange.getRequestMethod())) {
                    Object resultat = route.action.executer(new Requete(echange, chemin));
                    if (resultat == null) {
                        envoyer(echange, 204, JSON, null);
                    } else if (route.format.equals(CSV)) {
                        envoyer(echange, route.statut, CSV, "\uFEFF" + resultat); // pour les accents dans Excel
                    } else {
                        envoyer(echange, route.statut, JSON, EcrivainJson.ecrire(resultat));
                    }
                    return;
                }
            }
        }
        if (adresseConnue) {
            envoyer(echange, 405, JSON, EcrivainJson.ecrire(Map.of("erreur", "methode HTTP non autorisee")));
        } else {
            throw new NoSuchElementException("adresse inconnue");
        }
    }

    private static int statutErreur(RuntimeException e) {
        if (e instanceof AuthentificationException) {
            return 401;
        }
        if (e instanceof AccesRefuseException) {
            return 403;
        }
        if (e instanceof NoSuchElementException) {
            return 404;
        }
        if (e instanceof IllegalStateException) {
            return 409;
        }
        return e instanceof IllegalArgumentException ? 400 : 500;
    }

    private static void envoyer(HttpExchange echange, int statut, String format, String corps) throws IOException {
        if (corps == null) {
            echange.sendResponseHeaders(statut, -1);
            return;
        }
        byte[] octets = corps.getBytes(StandardCharsets.UTF_8);
        echange.getResponseHeaders().set("Content-Type", format + "; charset=utf-8");
        echange.sendResponseHeaders(statut, octets.length);
        echange.getResponseBody().write(octets);
    }
}
