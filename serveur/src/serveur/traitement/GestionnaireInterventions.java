package serveur.traitement;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.NoSuchElementException;
import java.util.TreeMap;
import serveur.commun.EtatIntervention;
import serveur.commun.Heure;
import serveur.commun.Intervention;
import serveur.stockage.Historique;

/**
 * Crée les interventions et les fait avancer : création, affectation, prise en charge, clôture.
 * Règle : une équipe n'a qu'une seule intervention à la fois, jusqu'à sa clôture.
 *
 * Deux responsables peuvent choisir la même équipe au même instant. Les méthodes sont
 * synchronized pour que « vérifier que l'équipe est libre » et « l'affecter » forment
 * une seule opération : le deuxième responsable reçoit un refus.
 */
public class GestionnaireInterventions {
    private final List<String> equipes;
    private final RegistreSerres registre;
    private final Historique historique;
    private final Map<Integer, Intervention> interventions = new TreeMap<>(); // par numéro
    private int dernierNumero = 0;

    /** Relit l'historique : une équipe occupée avant l'arrêt du serveur le reste. */
    public GestionnaireInterventions(List<String> equipes, RegistreSerres registre, Historique historique) {
        this.equipes = equipes;
        this.registre = registre;
        this.historique = historique;
        for (Intervention i : historique.lireInterventions()) {
            interventions.put(i.getNumero(), i);
            dernierNumero = Math.max(dernierNumero, i.getNumero());
        }
    }

    public synchronized Intervention creer(String serreId, String description) {
        if (serreId == null || description == null || description.trim().isEmpty()) {
            throw new IllegalArgumentException("la serre et la description sont obligatoires");
        }
        if (!registre.existe(serreId)) {
            throw new NoSuchElementException("serre inconnue : " + serreId);
        }
        dernierNumero++;
        LocalDateTime date = Heure.maintenant();
        return enregistrer(new Intervention(dernierNumero, serreId, description.trim(),
                EtatIntervention.CREEE, null, date, date));
    }

    public synchronized Intervention affecter(int numero, String equipe) {
        if (!equipes.contains(equipe)) {
            throw new IllegalArgumentException("equipe inconnue : " + equipe);
        }
        Intervention i = trouver(numero, EtatIntervention.CREEE);
        if (!equipesLibres().contains(equipe)) {
            throw new IllegalStateException(equipe + " est deja occupee par une autre intervention");
        }
        return enregistrer(i.passerA(EtatIntervention.AFFECTEE, equipe));
    }

    public synchronized Intervention prendreEnCharge(int numero) {
        Intervention i = trouver(numero, EtatIntervention.AFFECTEE);
        return enregistrer(i.passerA(EtatIntervention.EN_COURS, i.getEquipe()));
    }

    /** L'équipe redevient libre. */
    public synchronized Intervention cloturer(int numero) {
        Intervention i = trouver(numero, EtatIntervention.EN_COURS);
        return enregistrer(i.passerA(EtatIntervention.CLOTUREE, i.getEquipe()));
    }

    /** Renvoie l'intervention, à condition qu'elle soit à l'étape attendue. */
    private Intervention trouver(int numero, EtatIntervention etatAttendu) {
        Intervention i = interventions.get(numero);
        if (i == null) {
            throw new NoSuchElementException("intervention inconnue : n" + numero);
        }
        if (i.getEtat() != etatAttendu) {
            throw new IllegalStateException("l'intervention n" + numero + " est " + i.getEtat()
                    + ", il faut qu'elle soit " + etatAttendu);
        }
        return i;
    }

    private Intervention enregistrer(Intervention i) {
        interventions.put(i.getNumero(), i);
        historique.enregistrerIntervention(i);
        System.out.println("[INTERVENTION] " + i);
        return i;
    }

    public synchronized List<String> equipesLibres() {
        List<String> libres = new ArrayList<>(equipes);
        for (Intervention i : interventions.values()) {
            if (i.occupeEquipe()) {
                libres.remove(i.getEquipe());
            }
        }
        return libres;
    }

    /** Renvoie une copie de la liste, comme GestionnaireAlertes. */
    public synchronized List<Intervention> lister() {
        return new ArrayList<>(interventions.values());
    }
}
