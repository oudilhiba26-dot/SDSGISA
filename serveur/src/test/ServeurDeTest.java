package test;

import java.io.IOException;
import java.util.List;
import serveur.ConfigServeur;
import serveur.commun.Message;
import serveur.stockage.Historique;
import serveur.traitement.GestionnaireAlertes;
import serveur.traitement.GestionnaireInterventions;
import serveur.traitement.RegistreSerres;

/** Les objets du serveur, sans le réseau. Recréer un serveur avec le même dossier revient à le redémarrer. */
public class ServeurDeTest {
    public final Historique historique;
    public final GestionnaireAlertes alertes;
    public final RegistreSerres registre;
    public final GestionnaireInterventions interventions;

    public ServeurDeTest(String dossier) throws IOException {
        historique = new Historique(dossier);
        alertes = new GestionnaireAlertes(new ConfigServeur("config/serveur.properties"), historique);
        registre = new RegistreSerres(alertes, historique);
        interventions = new GestionnaireInterventions(List.of("EQUIPE_1", "EQUIPE_2"), registre, historique);
    }

    public void mesure(String serreId, String temperature, int seconde) {
        registre.traiterMesure(new Message(OutilsTest.mesure(serreId, temperature, seconde)));
    }

    /** Renvoie false si l'événement a déjà été reçu. */
    public boolean evenement(String json) {
        return registre.traiterEvenement(new Message(json));
    }
}
