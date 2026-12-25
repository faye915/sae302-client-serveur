package Serveur;

/**
 * Un groupe de discussion (V2) : de 1 à 4 membres.
 * Le créateur en est le premier membre. Un membre ajouté n'a PAS le choix :
 * il est affecté d'office, sans accepter ni refuser.
 *
 * Les méthodes qui peuvent être refusées renvoient la raison du refus
 * (texte du protocole), ou null si l'action a réussi.
 */
class Groupe {
    static final int MAX_MEMBRES = 4;     // il y a 4 utilisateurs au maximum

    private final String nom;
    private final Utilisateur [] membres = new Utilisateur [MAX_MEMBRES];
    private int nbMembres = 0;

    // Crée le groupe avec son créateur comme premier membre
    Groupe (String n, Utilisateur createur) {
        nom = n;
        membres [0] = createur;
        nbMembres = 1;
    }

    String getNom () {
        return nom;
    }

    // Vrai si "u" fait partie du groupe
    boolean estMembre (Utilisateur u) {
        for (int i = 0; i < nbMembres; i++) {
            if (membres [i] == u) return true;
        }
        return false;
    }

    // "ajouteur" ajoute son ami "nouveau" au groupe (ajout d'office, "nouveau" n'a rien à accepter).
    // "nouveau" vaut null si l'utilisateur n'existe pas : même réponse que pour un non-ami.
    String ajouterMembre (Utilisateur ajouteur, Utilisateur nouveau) {
        if (estMembre(ajouteur) == false) return "pas membre";
        if (ajouteur.estAmi(nouveau) == false) return "pas ami";
        if (estMembre(nouveau)) return "déjà dans le groupe";
        // Garde-fou : impossible tant qu'il y a 4 utilisateurs au maximum
        if (nbMembres >= MAX_MEMBRES) return "groupe complet";
        membres [nbMembres] = nouveau;
        nbMembres++;
        return null;
    }

    // Un membre écrit au groupe : le message est copié dans la boîte de TOUS LES AUTRES membres.
    // Dans leur "lecture" : MESSAGE;expéditeur;nom du groupe;corps
    String envoyerMessage (Utilisateur expediteur, String corps) {
        if (estMembre(expediteur) == false) return "pas membre";
        for (int i = 0; i < nbMembres; i++) {
            if (membres [i] != expediteur) {
                membres [i].recevoirMessage(expediteur.getNom(), nom, corps);
            }
        }
        return null;
    }
}
