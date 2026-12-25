package serveur.traitement;

import java.io.IOException;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import serveur.commun.Choix;
import serveur.commun.Evenement;
import serveur.commun.Mesure;
import serveur.commun.TypeEvenement;
import serveur.json.Message;
import serveur.stockage.Historique;

/**
 * La liste des serres connues, partagée entre tous les threads,
 * et le traitement des messages reçus des agents.
 */
public class RegistreSerres {
    private final ConcurrentHashMap<String, EtatSerre> serres = new ConcurrentHashMap<>();
    private final GestionnaireAlertes alertes;
    private final Historique historique;

    public RegistreSerres(GestionnaireAlertes alertes, Historique historique) {
        this.alertes = alertes;
        this.historique = historique;
    }

    /** Retrouve les serres connues avant l'arrêt du serveur. À appeler avant de démarrer les threads. */
    public void charger() throws IOException {
        historique.relireSerres(c -> trouverOuCreer(c[0]).identifier(c[1], c[2], Double.parseDouble(c[3])));
        historique.relireMesures(m -> {
            EtatSerre serre = trouverOuCreer(m.getSerreId());
            serre.recevoirMesure(m);
            serre.restaurerDernierMessage(m.getReception());
        });
        // Les agents peuvent renvoyer un événement déjà enregistré avant l'arrêt
        historique.parcourirEvenements(null, null, null, e -> trouverOuCreer(e.getSerreId()).estNouveau(e));
    }

    /** Traite une mesure reçue par UDP. */
    public void traiterMesure(Message message) {
        // On lit et on vérifie tous les champs AVANT de modifier l'état
        Map<String, Double> valeurs = new HashMap<>();
        for (String capteur : Mesure.CAPTEURS) {
            valeurs.put(capteur, message.nombreOuNull(capteur));
        }
        Mesure m = new Mesure(LocalDateTime.now(), message.date("timestamp"), message.serreId(),
                valeurs);

        EtatSerre serre = trouverOuCreer(m.getSerreId());
        serre.noterMessageRecu(m.getReception());
        serre.recevoirMesure(m);
        historique.enregistrerMesure(m);

        alertes.verifierMesure(m);
    }

    /** Traite un événement reçu par TCP. Renvoie false si c'est un doublon, qui est alors ignoré. */
    public boolean traiterEvenement(Message message) {
        LocalDateTime reception = LocalDateTime.now();
        LocalDateTime date = message.date("timestamp");
        String serreId = message.serreId();
        TypeEvenement type = Choix.lire(message.texte("type"), TypeEvenement.class);

        if (type == TypeEvenement.IDENTIFICATION) {
            String nom = message.texte("nom");
            String site = message.texte("site");
            double surface = message.nombre("surface");
            EtatSerre serre = trouverOuCreer(serreId);
            serre.noterMessageRecu(reception);
            if (serre.identifier(nom, site, surface)) {
                historique.enregistrerSerre(serreId, nom, site, surface);
            }
            return enregistrerSiNouveau(serre,
                    new Evenement(reception, date, serreId, type, null, null, "agent demarre"));
        }

        // Un événement configuré concerne la serre entière : il n'a pas de capteur
        String capteur = type == TypeEvenement.EVENEMENT_CONFIGURE ? null : lireCapteur(message);
        Evenement evenement = new Evenement(reception, date, serreId, type, capteur,
                message.nombreOuNull("valeur"), message.texte("message"));
        EtatSerre serre = trouverOuCreer(serreId);
        serre.noterMessageRecu(reception);
        boolean nouveau = enregistrerSiNouveau(serre, evenement);
        if (nouveau) {
            alertes.traiterEvenement(evenement);
        }
        return nouveau;
    }

    private boolean enregistrerSiNouveau(EtatSerre serre, Evenement evenement) {
        boolean nouveau = serre.estNouveau(evenement);
        if (nouveau) {
            historique.enregistrerEvenement(evenement);
        }
        return nouveau;
    }

    private static String lireCapteur(Message message) {
        String capteur = message.texte("capteur");
        if (!Mesure.CAPTEURS.contains(capteur)) {
            throw new IllegalArgumentException("capteur inconnu : " + capteur);
        }
        return capteur;
    }

    /**
     * Une mesure peut arriver avant l'identification : on crée alors une fiche provisoire.
     * computeIfAbsent est atomique : deux threads ne peuvent pas créer deux fiches pour la même serre.
     */
    private EtatSerre trouverOuCreer(String id) {
        return serres.computeIfAbsent(id, EtatSerre::new);
    }

    /** Renvoie la serre, ou null si elle est inconnue. */
    public EtatSerre trouver(String id) {
        return serres.get(id);
    }

    public List<EtatSerre> lister() {
        List<EtatSerre> liste = new ArrayList<>(serres.values());
        liste.sort(Comparator.comparing(EtatSerre::getId));
        return liste;
    }
}
