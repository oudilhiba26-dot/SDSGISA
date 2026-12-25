package serveur;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.concurrent.ConcurrentHashMap;

/**
 * La liste des serres connues, partagée entre tous les threads,
 * et le traitement des messages reçus des agents.
 */
public class RegistreSerres {
    private final ConcurrentHashMap<String, EtatSerre> serres = new ConcurrentHashMap<>();
    private final GestionnaireAlertes alertes;

    public RegistreSerres(GestionnaireAlertes alertes) {
        this.alertes = alertes;
    }

    /** Traite une mesure reçue par UDP. */
    public void traiterMesure(Message message) {
        // On lit et on vérifie tous les champs AVANT de modifier l'état
        Double temperature = message.nombreOuNull("temperature");
        Double humiditeAir = message.nombreOuNull("humiditeAir");
        Double humiditeSol = message.nombreOuNull("humiditeSol");
        LocalDateTime date = message.date("timestamp");

        EtatSerre serre = trouverOuCreer(message.serreId());
        serre.noterMessageRecu();
        serre.recevoirMesures(temperature, humiditeAir, humiditeSol);

        alertes.verifierMesure(serre.getId(), "temperature", temperature, date);
        alertes.verifierMesure(serre.getId(), "humiditeAir", humiditeAir, date);
        alertes.verifierMesure(serre.getId(), "humiditeSol", humiditeSol, date);
    }

    /** Traite un événement reçu par TCP. Renvoie false si c'est un doublon, qui est alors ignoré. */
    public boolean traiterEvenement(Message message) {
        TypeEvenement type = TypeEvenement.lire(message.texte("type"));
        LocalDateTime date = message.date("timestamp");

        if (type == TypeEvenement.IDENTIFICATION) {
            String nom = message.texte("nom");
            String site = message.texte("site");
            double surface = message.nombre("surface");
            EtatSerre serre = trouverOuCreer(message.serreId());
            serre.noterMessageRecu();
            serre.identifier(nom, site, surface); // répéter une identification est sans effet
            return serre.estNouveau(message.brut());
        }

        // Un événement configuré concerne la serre entière : il n'a pas de capteur
        String capteur = type == TypeEvenement.EVENEMENT_CONFIGURE ? null : lireCapteur(message);
        Double valeur = message.nombreOuNull("valeur");
        EtatSerre serre = trouverOuCreer(message.serreId());
        serre.noterMessageRecu();
        boolean nouveau = serre.estNouveau(message.brut());
        if (nouveau) {
            alertes.traiterEvenement(serre.getId(), type, capteur, valeur, date);
        }
        return nouveau;
    }

    private static String lireCapteur(Message message) {
        String capteur = message.texte("capteur");
        if (!Seuils.CAPTEURS.contains(capteur)) {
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
