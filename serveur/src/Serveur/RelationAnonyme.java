package Serveur;

/**
 * Une relation anonyme (V2) entre deux utilisateurs qui ont tapé le même code secret.
 * Le serveur ne connaît pas le code, seulement son empreinte (idcode).
 * Les messages arrivent déjà chiffrés : le serveur les range tels quels, sans les lire.
 *
 * Le seul message d'erreur est "refusé", quelle que soit la raison :
 * le serveur ne dit jamais pourquoi, pour ne rien apprendre à un pirate.
 *
 * Les méthodes qui peuvent être refusées renvoient null si l'action a réussi,
 * ou "refusé" (lireEtEffacer : voir sa description).
 */
class RelationAnonyme {
    static final long DELAI_MS = 60000;    // le second doit taper le code dans les 60 secondes

    private final String idcode;           // empreinte du code commun
    private final Utilisateur premier;     // celui qui a tapé le code en premier
    private Utilisateur second;            // celui qui l'a tapé en second, null tant qu'il n'est pas venu
    private final long creation;           // heure à laquelle le premier a tapé le code
    private String pourPremier;            // message chiffré qui attend le premier, null s'il n'y en a pas
    private String pourSecond;             // pareil pour le second

    // Crée la relation en attente et note l'heure
    RelationAnonyme (String idcode, Utilisateur premier) {
        this.idcode = idcode;
        this.premier = premier;
        this.creation = System.currentTimeMillis();
    }

    String getIdcode () {
        return idcode;
    }

    // Vrai si le second est venu
    boolean estAssociee () {
        return second != null;
    }

    // Vrai si personne n'est venu en second et que plus de 60 secondes se sont écoulées
    // (une relation associée n'expire jamais)
    boolean estExpiree () {
        long ecoule = System.currentTimeMillis() - creation;
        return estAssociee() == false && ecoule > DELAI_MS;
    }

    // Vrai si "u" est le premier ou le second
    boolean estMembre (Utilisateur u) {
        return u == premier || u == second;
    }

    // "u" tape le code d'une relation en attente : il devient le second.
    // Refusé si la relation est expirée, déjà associée (3e utilisateur),
    // ou si "u" est celui qui a tapé le code en premier.
    String associer (Utilisateur u) {
        if (estExpiree()) return "refusé";
        if (estAssociee()) return "refusé";
        if (u == premier) return "refusé";
        second = u;
        return null;
    }

    // "auteur" écrit : le message chiffré est rangé chez L'AUTRE, jamais chez l'auteur.
    // Un seul message en attente par personne : un nouveau remplace l'ancien s'il n'a pas été lu.
    // Refusé si la relation n'est pas associée ou si "auteur" n'en fait pas partie.
    String deposer (Utilisateur auteur, String chiffre) {
        if (estAssociee() == false || estMembre(auteur) == false) return "refusé";
        if (auteur == premier) pourSecond = chiffre;
        else pourPremier = chiffre;
        return null;
    }

    // "u" lit le message qui l'attend, puis il est effacé : une 2e lecture ne renvoie rien.
    // Renvoie le message, "" s'il n'y en a pas, ou null si la lecture est refusée
    // (relation non associée, ou "u" n'en fait pas partie).
    String lireEtEffacer (Utilisateur u) {
        if (estAssociee() == false || estMembre(u) == false) return null;
        String message;
        if (u == premier) {
            message = pourPremier;
            pourPremier = null;
        }
        else {
            message = pourSecond;
            pourSecond = null;
        }
        if (message == null) return "";
        return message;
    }
}