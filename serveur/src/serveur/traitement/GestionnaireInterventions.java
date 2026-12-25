package serveur.traitement;

import java.io.IOException;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.NoSuchElementException;
import java.util.TreeMap;
import serveur.commun.EtatIntervention;
import serveur.commun.Intervention;
import serveur.stockage.Historique;

/**
 * Crée les interventions et les fait avancer : création, affectation, prise en charge, clôture.
 * Règle : une équipe n'a qu'une seule intervention à la fois, jusqu'à sa clôture.
 *
 * Deux responsables peuvent choisir la même équipe au même instant. Les méthodes sont
 * synchronized pour que « vérifier que l'équipe est libre » et « l'affecter » forment
 * une seule opération : le deuxième responsable reçoit un refus.
 *
 * Une demande impossible lance IllegalArgumentException (champ vide, équipe inconnue), NoSuchElementException
 * (serre ou intervention inconnue) ou IllegalStateException (équipe occupée, étape déjà passée).
 */
public class GestionnaireInterventions {
    private final List<String> equipes;
    private final RegistreSerres registre;
    private final Historique historique;

    /** Toutes les interventions, par numéro, dans leur état actuel. */
    private final Map<Integer, Intervention> interventions = new TreeMap<>();
    private int dernierNumero = 0;

    public GestionnaireInterventions(List<String> equipes, RegistreSerres registre, Historique historique) {
        this.equipes = equipes;
        this.registre = registre;
        this.historique = historique;
    }

    /** Retrouve les interventions d'avant l'arrêt du serveur : une équipe occupée le reste. */
    public synchronized void charger() throws IOException {
        for (Intervention i : historique.relireInterventions()) {
            interventions.put(i.getNumero(), i);
            dernierNumero = Math.max(dernierNumero, i.getNumero());
        }
    }

    public synchronized Intervention creer(String serreId, String description) {
        if (serreId == null || description == null || description.trim().isEmpty()) {
            throw new IllegalArgumentException("la serre et la description sont obligatoires");
        }
        if (registre.trouver(serreId) == null) {
            throw new NoSuchElementException("serre inconnue : " + serreId);
        }
        LocalDateTime date = LocalDateTime.now();
        return enregistrer(new Intervention(++dernierNumero, serreId, description.trim(),
                EtatIntervention.CREEE, null, date, date));
    }

    public synchronized Intervention affecter(int numero, String equipe) {
        if (!equipes.contains(equipe)) {
            throw new IllegalArgumentException("equipe inconnue : " + equipe);
        }
        Intervention demande = trouver(numero, EtatIntervention.CREEE);
        if (!equipesLibres().contains(equipe)) {
            throw new IllegalStateException(equipe + " est deja occupee par une autre intervention");
        }
        return enregistrer(demande.passerA(EtatIntervention.AFFECTEE, equipe, LocalDateTime.now()));
    }

    public synchronized Intervention prendreEnCharge(int numero) {
        Intervention i = trouver(numero, EtatIntervention.AFFECTEE);
        return enregistrer(i.passerA(EtatIntervention.EN_COURS, i.getEquipe(), LocalDateTime.now()));
    }

    /** L'équipe redevient libre. */
    public synchronized Intervention cloturer(int numero) {
        Intervention i = trouver(numero, EtatIntervention.EN_COURS);
        return enregistrer(i.passerA(EtatIntervention.CLOTUREE, i.getEquipe(), LocalDateTime.now()));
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

    /** Renvoie une copie, comme GestionnaireAlertes.lister(). */
    public synchronized List<Intervention> lister() {
        return new ArrayList<>(interventions.values());
    }
}
