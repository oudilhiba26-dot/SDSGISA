package serveur.commun;

import java.rmi.Remote;
import java.rmi.RemoteException;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/**
 * Tous les services du serveur, appelables à distance par RMI. L'API REST utilise les mêmes.
 *
 * Il faut d'abord appeler connecter, puis donner le jeton obtenu à chaque demande.
 * Pour les filtres et les dates, null veut dire « sans limite ».
 *
 * Erreurs possibles : AuthentificationException (pas connecté), AccesRefuseException (rôle insuffisant),
 * IllegalArgumentException (demande incorrecte), NoSuchElementException (serre ou intervention inconnue),
 * IllegalStateException (équipe occupée, étape déjà passée).
 */
public interface ServiceSerres extends Remote {
    /** Le nom du service dans l'annuaire RMI. */
    String NOM = "ServiceSerres";

    Session connecter(String nom, String motDePasse) throws RemoteException;

    void deconnecter(String jeton) throws RemoteException;

    /** id et site : une partie du texte suffit, sans distinguer les majuscules. */
    List<Serre> listerSerres(String jeton, String id, String site, StatutSerre statut) throws RemoteException;

    Serre consulterSerre(String jeton, String serreId) throws RemoteException;

    List<Mesure> listerMesures(String jeton, String serreId, LocalDateTime depuis, LocalDateTime jusqua)
            throws RemoteException;

    Statistiques calculerStatistiques(String jeton, String serreId, LocalDateTime depuis, LocalDateTime jusqua)
            throws RemoteException;

    List<Alerte> listerAlertes(String jeton, String serreId, boolean ouvertesSeulement) throws RemoteException;

    /** Les événements envoyés par les agents, selon leur date de réception. */
    List<Evenement> listerEvenements(String jeton, String serreId, LocalDateTime depuis, LocalDateTime jusqua)
            throws RemoteException;

    List<Intervention> listerInterventions(String jeton, String serreId, EtatIntervention etat)
            throws RemoteException;

    List<String> listerEquipesLibres(String jeton) throws RemoteException;

    Intervention creerIntervention(String jeton, String serreId, String description) throws RemoteException;

    /** Réservé à l'administrateur. */
    Intervention affecterIntervention(String jeton, int numero, String equipe) throws RemoteException;

    Intervention prendreEnCharge(String jeton, int numero) throws RemoteException;

    Intervention cloturerIntervention(String jeton, int numero) throws RemoteException;

    /** Renvoie le contenu d'un fichier CSV. type : mesures, alertes ou interventions. */
    String exporterCsv(String jeton, String type, String serreId, LocalDateTime depuis, LocalDateTime jusqua)
            throws RemoteException;

    /** Réservé à l'administrateur. */
    Map<String, Role> listerUtilisateurs(String jeton) throws RemoteException;

    /** Réservé à l'administrateur. Crée le compte, ou remplace son mot de passe et son rôle. */
    void enregistrerUtilisateur(String jeton, String nom, String motDePasse, Role role) throws RemoteException;
}
