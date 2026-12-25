package Serveur;

/**
 * COPIE DE TRAVAIL (version adaptée au nouveau Utilisateur.java de Duvall).
 * Un ami, ou une demande d'ami en attente, dans la liste d'un utilisateur.
 */
class Ami {
    private final Utilisateur utilisateur;   // l'ami lui-même
    private boolean accepte = false;         // false = demande d'ami en attente

    Ami (Utilisateur u) {
        utilisateur = u;
    }

    Utilisateur getUtilisateur () {
        return utilisateur;
    }

    String getNom () {
        return utilisateur.getNom();
    }

    boolean estAccepte () {
        return accepte;
    }

    boolean estEnAttente () {
        return !accepte;
    }

    void accepter () {
        accepte = true;
    }
}
