package serveur.traitement;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import serveur.commun.Evenement;
import serveur.commun.Heure;
import serveur.commun.Mesure;
import serveur.commun.Message;
import serveur.commun.Serre;
import serveur.commun.TypeEvenement;
import serveur.stockage.Historique;

/**
 * La liste des serres connues, et le traitement des messages reçus des agents.
 * Le thread UDP, les threads TCP et les interfaces utilisent la même liste : les méthodes sont synchronized.
 */
public class RegistreSerres {
    private final Map<String, Serre> serres = new TreeMap<>(); // TreeMap : triée par identifiant
    private final Set<String> evenementsRecus = new HashSet<>();
    private final GestionnaireAlertes alertes;
    private final Historique historique;

    /** Relit l'historique, pour retrouver les serres connues avant l'arrêt du serveur. */
    public RegistreSerres(GestionnaireAlertes alertes, Historique historique) {
        this.alertes = alertes;
        this.historique = historique;
        for (Serre serre : historique.lireSerres()) {
            serres.put(serre.getId(), serre);
        }
        for (Mesure m : historique.lireMesures(null, null, null)) {
            Serre serre = trouverOuCreer(m.getSerreId());
            serre.recevoirMesure(m);
            serre.setDernierMessage(m.getReception());
        }
        for (Evenement e : historique.lireEvenements(null, null, null)) {
            evenementsRecus.add(e.getCle());
        }
    }

    /** Traite une mesure reçue par UDP. */
    public synchronized void traiterMesure(Message message) {
        Map<String, Double> valeurs = new HashMap<>();
        for (String capteur : Mesure.CAPTEURS) {
            valeurs.put(capteur, message.nombreOuNull(capteur));
        }
        Mesure m = new Mesure(Heure.maintenant(), message.date("timestamp"), message.texte("serreId"), valeurs);

        Serre serre = trouverOuCreer(m.getSerreId());
        noterMessageRecu(serre, m.getReception());
        serre.recevoirMesure(m);
        historique.enregistrerMesure(m);
        alertes.verifierMesure(m);
    }

    /** Traite un événement reçu par TCP. Renvoie false si on l'a déjà reçu : il est alors ignoré. */
    public synchronized boolean traiterEvenement(Message message) {
        TypeEvenement type = TypeEvenement.valueOf(message.texte("type"));
        if (type == TypeEvenement.IDENTIFICATION) {
            return identifier(message);
        }
        String capteur = message.texteOuNull("capteur");
        if (capteur != null && !Mesure.CAPTEURS.contains(capteur)) {
            throw new IllegalArgumentException("capteur inconnu : " + capteur);
        }
        Evenement e = new Evenement(Heure.maintenant(), message.date("timestamp"), message.texte("serreId"), type,
                capteur, message.nombreOuNull("valeur"), message.texte("message"));
        noterMessageRecu(trouverOuCreer(e.getSerreId()), Heure.maintenant());
        if (!enregistrerSiNouveau(e)) {
            return false;
        }
        if (capteur != null) {
            alertes.verifierValeur(e.getSerreId(), capteur, e.getValeur(), e.getDate());
        }
        return true;
    }

    /** Le premier message d'un agent : il donne le nom, le site et la surface de sa serre. */
    private boolean identifier(Message message) {
        String nom = message.texte("nom");
        String site = message.texte("site");
        double surface = Double.parseDouble(message.texte("surface"));
        Evenement e = new Evenement(Heure.maintenant(), message.date("timestamp"), message.texte("serreId"),
                TypeEvenement.IDENTIFICATION, null, null, "agent demarre");

        Serre serre = trouverOuCreer(e.getSerreId());
        noterMessageRecu(serre, Heure.maintenant());
        serre.identifier(nom, site, surface);
        historique.enregistrerSerre(serre);
        return enregistrerSiNouveau(e);
    }

    /** L'agent renvoie un événement quand notre réponse OK s'est perdue. add renvoie false s'il est déjà connu. */
    private boolean enregistrerSiNouveau(Evenement e) {
        if (!evenementsRecus.add(e.getCle())) {
            return false;
        }
        historique.enregistrerEvenement(e);
        return true;
    }

    /** L'agent vient de donner signe de vie : il n'est plus inactif. */
    private void noterMessageRecu(Serre serre, LocalDateTime reception) {
        serre.setDernierMessage(reception);
        alertes.signalerActif(serre.getId(), reception);
    }

    /** Une mesure peut arriver avant l'identification : on crée alors une serre sans nom. */
    private Serre trouverOuCreer(String id) {
        if (!serres.containsKey(id)) {
            serres.put(id, new Serre(id));
        }
        return serres.get(id);
    }

    public synchronized boolean existe(String id) {
        return serres.containsKey(id);
    }

    /** Renvoie des copies : l'appelant peut les lire pendant que d'autres threads modifient les vraies serres. */
    public synchronized List<Serre> lister() {
        List<Serre> copies = new ArrayList<>();
        for (Serre serre : serres.values()) {
            Serre copie = new Serre(serre);
            copie.setStatut(alertes.calculerStatut(serre.getId()));
            copies.add(copie);
        }
        return copies;
    }
}
