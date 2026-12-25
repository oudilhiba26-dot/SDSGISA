package serveur;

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

    /** Traite une mesure reçue par UDP. */
    public void traiterMesure(Message message) {
        // On lit et on vérifie tous les champs AVANT de modifier l'état
        Double temperature = message.nombreOuNull("temperature");
        Double humiditeAir = message.nombreOuNull("humiditeAir");
        Double humiditeSol = message.nombreOuNull("humiditeSol");
        message.date("timestamp");

        EtatSerre serre = trouverOuCreer(message.serreId());
        serre.noterMessageRecu();
        serre.recevoirMesures(temperature, humiditeAir, humiditeSol);
    }

    /** Traite un événement reçu par TCP. Renvoie false si c'est un doublon, qui est alors ignoré. */
    public boolean traiterEvenement(Message message) {
        TypeEvenement type = TypeEvenement.lire(message.texte("type"));
        message.date("timestamp");

        if (type == TypeEvenement.IDENTIFICATION) {
            String nom = message.texte("nom");
            String site = message.texte("site");
            double surface = message.nombre("surface");
            EtatSerre serre = trouverOuCreer(message.serreId());
            serre.noterMessageRecu();
            serre.identifier(nom, site, surface); // répéter une identification est sans effet
            return serre.estNouveau(message.brut());
        }

        EtatSerre serre = trouverOuCreer(message.serreId());
        serre.noterMessageRecu();
        return serre.estNouveau(message.brut());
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
