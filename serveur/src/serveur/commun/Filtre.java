package serveur.commun;

import java.time.LocalDateTime;

/** Choisit les mesures, événements, alertes et interventions d'une serre pendant une période. */
public class Filtre {
    private final String serreId;
    private final LocalDateTime depuis;
    private final LocalDateTime jusqua;

    /** null veut dire « toutes les serres » ou « sans limite ». */
    public Filtre(String serreId, LocalDateTime depuis, LocalDateTime jusqua) {
        this.serreId = serreId;
        this.depuis = depuis;
        this.jusqua = jusqua;
    }

    public boolean accepte(String serre, LocalDateTime date) {
        return (serreId == null || serreId.equals(serre))
                && (depuis == null || !date.isBefore(depuis))
                && (jusqua == null || !date.isAfter(jusqua));
    }
}
