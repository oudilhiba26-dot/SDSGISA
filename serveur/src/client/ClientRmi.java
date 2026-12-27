package client;

import java.rmi.Naming;
import java.rmi.RemoteException;
import java.util.List;
import serveur.commun.Alerte;
import serveur.commun.EtatIntervention;
import serveur.commun.Intervention;
import serveur.commun.Serre;
import serveur.commun.ServiceSerres;
import serveur.commun.Session;
import serveur.commun.Statistiques;

/**
 * Démonstration des services RMI : consulter les serres, puis deux responsables
 * demandent la même équipe au même moment. Le serveur en refuse un.
 */
public class ClientRmi {

    public static void main(String[] args) {
        if (args.length != 4) {
            System.out.println("Utilisation : java -cp out client.ClientRmi localhost 1099 admin admin123");
            return;
        }
        try {
            // Le service s'utilise comme un objet local, mais ses méthodes s'exécutent sur le serveur
            ServiceSerres service = (ServiceSerres) Naming.lookup(
                    "rmi://" + args[0] + ":" + args[1] + "/" + ServiceSerres.NOM);
            Session session = service.connecter(args[2], args[3]);
            System.out.println("Connecte : " + session.getNom() + " (" + session.getRole() + ")");

            List<Serre> serres = service.listerSerres(session.getJeton(), null, null, null);
            if (serres.isEmpty()) {
                System.out.println("Aucune serre : lancer d'abord un agent.");
                return;
            }
            consulter(service, session.getJeton(), serres);
            demanderMemeEquipe(service, session.getJeton(), serres.get(0).getId());
            service.deconnecter(session.getJeton());
        } catch (Exception e) {
            System.out.println("Erreur : " + e.getMessage());
        }
    }

    private static void consulter(ServiceSerres service, String jeton, List<Serre> serres) throws RemoteException {
        System.out.println("\n--- Serres ---");
        for (Serre serre : serres) {
            System.out.println(serre);
        }
        System.out.println("\n--- Alertes ouvertes ---");
        for (Alerte alerte : service.listerAlertes(jeton, null, true)) {
            System.out.println(alerte);
        }
        String serreId = serres.get(0).getId();
        Statistiques stats = service.calculerStatistiques(jeton, serreId, null, null);
        System.out.println("\n--- Statistiques de " + serreId + " : " + stats.getNombreMesures() + " mesures ---");
        for (String capteur : stats.getCapteurs().keySet()) {
            System.out.println(capteur + " : " + stats.getCapteurs().get(capteur));
        }
    }

    private static void demanderMemeEquipe(ServiceSerres service, String jeton, String serreId) throws Exception {
        System.out.println("\n--- Deux responsables, une seule equipe ---");
        List<String> equipes = service.listerEquipesLibres(jeton);
        if (equipes.isEmpty()) {
            System.out.println("Aucune equipe libre.");
            return;
        }
        int n1 = service.creerIntervention(jeton, serreId, "Demonstration RMI 1").getNumero();
        int n2 = service.creerIntervention(jeton, serreId, "Demonstration RMI 2").getNumero();
        Thread a = new Thread(new Responsable(service, jeton, n1, equipes.get(0)), "responsable A");
        Thread b = new Thread(new Responsable(service, jeton, n2, equipes.get(0)), "responsable B");
        a.start();
        b.start();
        a.join();
        b.join();

        System.out.println("\n--- L'equipe termine son travail et redevient libre ---");
        for (Intervention i : service.listerInterventions(jeton, serreId, EtatIntervention.AFFECTEE)) {
            if (i.getNumero() == n1 || i.getNumero() == n2) {
                service.prendreEnCharge(jeton, i.getNumero());
                System.out.println(service.cloturerIntervention(jeton, i.getNumero()));
            }
        }
        System.out.println("Equipes libres : " + service.listerEquipesLibres(jeton));
    }
}
