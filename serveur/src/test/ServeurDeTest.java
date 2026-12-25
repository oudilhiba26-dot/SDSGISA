package test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import serveur.ConfigServeur;
import serveur.json.Message;
import serveur.stockage.Historique;
import serveur.traitement.GestionnaireAlertes;
import serveur.traitement.GestionnaireInterventions;
import serveur.traitement.RegistreSerres;
import serveur.traitement.Seuils;

/** Les objets d'un serveur complet, sans réseau, avec un historique déjà relu. */
class ServeurDeTest {
    final Historique historique;
    final GestionnaireAlertes alertes;
    final RegistreSerres registre;
    final GestionnaireInterventions interventions;

    /** Donner le dossier d'un autre serveur de test revient à redémarrer celui-ci. */
    ServeurDeTest(Path dossier, Seuils seuils, String... equipes) throws IOException {
        historique = new Historique(dossier);
        alertes = new GestionnaireAlertes(seuils, historique);
        registre = new RegistreSerres(alertes, historique);
        interventions = new GestionnaireInterventions(Arrays.asList(equipes), registre, historique);
        historique.ouvrir();
        registre.charger();
        alertes.charger();
        interventions.charger();
    }

    /** Avec les seuils du vrai fichier de configuration. */
    ServeurDeTest(Path dossier, String... equipes) throws IOException {
        this(dossier, new ConfigServeur("config/serveur.properties").seuils(), equipes);
    }

    static Path nouveauDossier() throws IOException {
        return Files.createTempDirectory("test-serveur");
    }

    void mesure(String id, String temperature, int seconde) {
        registre.traiterMesure(new Message(OutilsTest.mesure(id, temperature, seconde)));
    }

    /** json : un message de OutilsTest. Renvoie false si c'est un doublon. */
    boolean evenement(String json) {
        return registre.traiterEvenement(new Message(json));
    }
}
