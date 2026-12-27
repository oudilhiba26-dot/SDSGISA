package serveur.acces;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.Map;
import java.util.NoSuchElementException;
import serveur.commun.AccesRefuseException;
import serveur.commun.AuthentificationException;
import serveur.commun.EtatIntervention;
import serveur.commun.Heure;
import serveur.commun.Json;
import serveur.commun.Message;
import serveur.commun.Role;
import serveur.commun.ServiceSerres;
import serveur.commun.StatutSerre;

/**
 * L'API REST utilisée par l'interface Web : elle traduit chaque requête HTTP en un appel
 * au service, puis le résultat en JSON. Les adresses sont décrites dans API.md.
 */
public class ApiRest implements HttpHandler {
    private final HttpServer serveur;
    private final ServiceSerres service;

    public ApiRest(int port, ServiceSerres service) throws IOException {
        this.service = service;
        this.serveur = HttpServer.create(new InetSocketAddress(port), 0);
        serveur.createContext("/", this);
        serveur.setExecutor(tache -> new Thread(tache, "rest").start()); // un thread par requête, comme pour TCP
    }

    public void demarrer() {
        serveur.start();
    }

    /** Appelée par Java pour chaque requête. Une exception du service devient un code d'erreur HTTP. */
    @Override
    public void handle(HttpExchange echange) throws IOException {
        try {
            Object resultat = executer(echange);
            if (resultat == null) {
                echange.sendResponseHeaders(204, -1); // réussi, sans contenu
            } else if (echange.getRequestURI().getPath().startsWith("/api/export/")) {
                envoyer(echange, 200, "text/csv", "\uFEFF" + resultat); // \uFEFF : pour les accents dans Excel
            } else {
                envoyer(echange, 200, "application/json", Json.ecrire(resultat));
            }
        } catch (AuthentificationException e) {
            envoyerErreur(echange, 401, e.getMessage());
        } catch (AccesRefuseException e) {
            envoyerErreur(echange, 403, e.getMessage());
        } catch (NoSuchElementException e) {
            envoyerErreur(echange, 404, e.getMessage());
        } catch (IllegalStateException e) {
            envoyerErreur(echange, 409, e.getMessage());
        } catch (IllegalArgumentException e) {
            envoyerErreur(echange, 400, e.getMessage());
        } catch (RuntimeException e) {
            System.out.println("[REST] erreur imprevue : " + e);
            envoyerErreur(echange, 500, "erreur interne du serveur");
        } finally {
            echange.close();
        }
    }

    /** Un « case » par adresse. L'étoile remplace la partie variable : GET /api/serres/SERRE_01 donne GET serres/*. */
    private Object executer(HttpExchange echange) throws IOException {
        String[] morceaux = echange.getRequestURI().getPath().split("/"); // "", "api", "serres", "SERRE_01"
        String route = echange.getRequestMethod() + " " + (morceaux.length > 2 ? morceaux[2] : "");
        String variable = "";
        if (morceaux.length > 3) {
            variable = morceaux[3];
            route += "/*";
        }
        if (morceaux.length > 4) {
            route += "/" + morceaux[4];
        }

        String jeton = lireJeton(echange);
        Map<String, String> parametres = lireParametres(echange);
        String serre = parametres.get("serre");
        LocalDateTime depuis = lireDate(parametres.get("depuis"));
        LocalDateTime jusqua = lireDate(parametres.get("jusqua"));
        LocalDateTime depuisOuUneHeure = depuis != null ? depuis : Heure.maintenant().minusHours(1);
        Message corps = new Message(new String(echange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));

        switch (route) {
            case "POST connexion":
                return service.connecter(corps.texte("nom"), corps.texte("motDePasse"));
            case "POST deconnexion":
                service.deconnecter(jeton);
                return null;

            case "GET serres":
                String statut = parametres.get("statut");
                return service.listerSerres(jeton, parametres.get("id"), parametres.get("site"),
                        statut == null ? null : StatutSerre.valueOf(statut));
            case "GET serres/*":
                return service.consulterSerre(jeton, variable);
            case "GET serres/*/mesures":
                return service.listerMesures(jeton, variable, depuisOuUneHeure, jusqua);
            case "GET serres/*/statistiques":
                return service.calculerStatistiques(jeton, variable, depuis, jusqua);

            case "GET alertes":
                return service.listerAlertes(jeton, serre, "true".equals(parametres.get("ouvertes")));
            case "GET evenements":
                return service.listerEvenements(jeton, serre, depuisOuUneHeure, jusqua);

            case "GET interventions":
                String etat = parametres.get("etat");
                return service.listerInterventions(jeton, serre,
                        etat == null ? null : EtatIntervention.valueOf(etat));
            case "POST interventions":
                return service.creerIntervention(jeton, corps.texte("serreId"), corps.texte("description"));
            case "POST interventions/*/affectation":
                return service.affecterIntervention(jeton, Integer.parseInt(variable), corps.texte("equipe"));
            case "POST interventions/*/prise-en-charge":
                return service.prendreEnCharge(jeton, Integer.parseInt(variable));
            case "POST interventions/*/cloture":
                return service.cloturerIntervention(jeton, Integer.parseInt(variable));
            case "GET equipes-libres":
                return service.listerEquipesLibres(jeton);

            case "GET export/*":
                return service.exporterCsv(jeton, variable, serre, depuis, jusqua);

            case "GET utilisateurs":
                return service.listerUtilisateurs(jeton);
            case "PUT utilisateurs/*":
                service.enregistrerUtilisateur(jeton, variable, corps.texte("motDePasse"),
                        Role.valueOf(corps.texte("role")));
                return null;

            default:
                throw new NoSuchElementException("adresse inconnue");
        }
    }

    // ---------- Lecture de la requête ----------

    /** Le jeton est dans l'en-tête « Authorization: Bearer ... ». */
    private static String lireJeton(HttpExchange echange) {
        String entete = echange.getRequestHeaders().getFirst("Authorization");
        return entete == null ? null : entete.replace("Bearer ", "");
    }

    /** Les paramètres après le ? de l'adresse : id=SERRE_01&statut=ALERTE. */
    private static Map<String, String> lireParametres(HttpExchange echange) {
        Map<String, String> parametres = new HashMap<>();
        String texte = echange.getRequestURI().getRawQuery();
        if (texte != null) {
            for (String parametre : texte.split("&")) {
                String[] morceaux = parametre.split("=");
                if (morceaux.length == 2) {
                    parametres.put(morceaux[0], URLDecoder.decode(morceaux[1], StandardCharsets.UTF_8));
                }
            }
        }
        return parametres;
    }

    private static LocalDateTime lireDate(String texte) {
        return texte == null ? null : Heure.lire(texte);
    }

    // ---------- Envoi de la réponse ----------

    private static void envoyerErreur(HttpExchange echange, int code, String message) throws IOException {
        envoyer(echange, code, "application/json", Json.objet("erreur", message));
    }

    private static void envoyer(HttpExchange echange, int code, String format, String corps) throws IOException {
        byte[] octets = corps.getBytes(StandardCharsets.UTF_8);
        echange.getResponseHeaders().set("Content-Type", format + "; charset=utf-8");
        echange.sendResponseHeaders(code, octets.length);
        echange.getResponseBody().write(octets);
    }
}
