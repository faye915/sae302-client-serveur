package Serveur;

import java.net.InetAddress;

/**
 * Un compte utilisateur : identité, session, liste d'amis et boîte de messages.
 * Toute la logique métier (amis, messages, session) est ici ;
 * le Serveur ne fait que traduire les requêtes UDP en appels à ces méthodes.
 *
 * Les méthodes qui peuvent être refusées renvoient la RAISON du refus
 * (texte du protocole), ou null si l'action a réussi.
 */
class Utilisateur {
    static final int MAX_AMIS = 4;
    static final int MAX_MESSAGES = 10;
    static final long DUREE_SESSION_MS = 30000;   // session expirée après 30 s sans requête

    private final String nom;      // login (e-mail)
    private final String mdp;

    // Liste d'amis (et demandes en attente) : tableau de taille fixe
    // -> ArrayList<Ami> serait préférable (voir le compte rendu)
    private final Ami [] amis = new Ami [MAX_AMIS];
    private int nbAmis = 0;

    // Les 10 derniers messages reçus, tous amis confondus
    // -> ArrayList<Message> serait préférable (voir le compte rendu)
    private final Message [] boite = new Message [MAX_MESSAGES];
    private int nbMessages = 0;

    // Session : connecté ou non, adresse IP et port du client, heure de la dernière requête
    private boolean connecte = false;
    private InetAddress adresse;
    private int port;
    private long derniereRequete;

    Utilisateur (String n, String m) {
        nom = n;
        mdp = m;
    }

    // ------------------------------------------------------------------
    //  Identité
    // ------------------------------------------------------------------

    String getNom () {
        return nom;
    }

    boolean verifierMotDePasse (String essai) {
        return mdp.equals(essai);
    }

    // ------------------------------------------------------------------
    //  Session
    // ------------------------------------------------------------------

    // Connecté ET session non expirée
    boolean estConnecte () {
        long ecoule = System.currentTimeMillis() - derniereRequete;
        return connecte && ecoule <= DUREE_SESSION_MS;
    }

    // Vrai si la requête vient bien du client qui s'est connecté (même IP, même port)
    boolean estConnecteDepuis (InetAddress ad, int p) {
        return estConnecte() && adresse.equals(ad) && port == p;
    }

    // On retient l'IP et le port du client qui se connecte
    void ouvrirSession (InetAddress ad, int p) {
        connecte = true;
        adresse = ad;
        port = p;
        rafraichirSession();
    }

    // À appeler à chaque requête reçue de cet utilisateur : la session repart pour 30 secondes
    void rafraichirSession () {
        derniereRequete = System.currentTimeMillis();
    }

    void fermerSession () {
        connecte = false;
    }

    // ------------------------------------------------------------------
    //  Amis
    // ------------------------------------------------------------------

    // Vrai si "autre" est un ami accepté
    boolean estAmi (Utilisateur autre) {
        Ami a = trouverAmi(autre);
        return a != null && a.estAccepte();
    }

    // Vrai si "autre" m'a envoyé une demande d'ami à laquelle je n'ai pas encore répondu
    boolean aDemandeEnAttenteDe (Utilisateur autre) {
        return trouverDemande(autre) != null;
    }

    // Envoie une demande d'ami à "cible". La demande attend dans SA liste.
    String demanderAmi (Utilisateur cible) {
        if (cible == this) return "soi-même";
        if (estAmi(cible)) return "déjà ami";
        // une demande existe déjà : celle de "cible" vers moi, ou la mienne vers "cible"
        if (trouverAmi(cible) != null || cible.trouverAmi(this) != null) return "demande en cours";
        if (listeAmisPleine() || cible.listeAmisPleine()) return "4 amis atteints";
        cible.ajouterAmi(this, false);
        return null;
    }

    // J'accepte la demande de "demandeur" : l'amitié devient réciproque
    // et le serveur dépose un message dans la boîte du demandeur.
    String accepterDemande (Utilisateur demandeur) {
        Ami demande = trouverDemande(demandeur);
        if (demande == null) return "aucune demande";
        if (demandeur.listeAmisPleine()) return "4 amis atteints";
        demande.accepter();                          // de mon côté
        demandeur.ajouterAmi(this, true);            // du côté du demandeur
        demandeur.recevoirMessage("serveur", "Invitation", nom + " a accepté");
        return null;
    }

    // Je refuse la demande de "demandeur" : la demande est supprimée
    String refuserDemande (Utilisateur demandeur) {
        Ami demande = trouverDemande(demandeur);
        if (demande == null) return "aucune demande";
        supprimerAmi(demande);
        return null;
    }

    // Liste des amis acceptés séparés par "|" (PDF 4.1)
    String listeAmis () {
        String liste = "";
        for (int i = 0; i < nbAmis; i++) {
            if (amis [i].estAccepte()) {
                liste = ajouterElement(liste, amis [i].getNom());
            }
        }
        return liste;
    }

    private boolean listeAmisPleine () {
        return nbAmis >= MAX_AMIS;
    }

    // Cherche "autre" dans ma liste (ami accepté OU demande en attente), null s'il n'y est pas
    private Ami trouverAmi (Utilisateur autre) {
        for (int i = 0; i < nbAmis; i++) {
            if (amis [i].getUtilisateur() == autre) return amis [i];
        }
        return null;
    }

    // Cherche une demande EN ATTENTE venant de "autre", null s'il n'y en a pas
    private Ami trouverDemande (Utilisateur autre) {
        Ami a = trouverAmi(autre);
        if (a != null && a.estEnAttente()) return a;
        return null;
    }

    // Ajoute "autre" à ma liste (sans effet si la liste est pleine)
    private void ajouterAmi (Utilisateur autre, boolean accepte) {
        if (nbAmis < MAX_AMIS) {
            Ami a = new Ami (autre);
            if (accepte) a.accepter();
            amis [nbAmis] = a;
            nbAmis++;
        }
    }

    // Supprime un ami de la liste en décalant les suivants
    private void supprimerAmi (Ami aSupprimer) {
        int i = 0;
        while (i < nbAmis && amis [i] != aSupprimer) i++;
        if (i < nbAmis) {
            for (int j = i; j < nbAmis - 1; j++) {
                amis [j] = amis [j + 1];
            }
            nbAmis--;
            amis [nbAmis] = null;
        }
    }

    // ------------------------------------------------------------------
    //  Messages
    // ------------------------------------------------------------------

    // Envoie un message à un ami (il n'a pas besoin d'être connecté : le message l'attend)
    // "dest" vaut null si le destinataire n'existe pas : même réponse que pour un non-ami.
    String envoyerMessage (Utilisateur dest, String sujet, String corps) {
        if (estAmi(dest) == false) return "pas ami";
        dest.recevoirMessage(nom, sujet, corps);
        return null;
    }

    // Copie le message à tous mes amis acceptés
    String envoyerATous (String sujet, String corps) {
        int nbEnvoyes = 0;
        for (int i = 0; i < nbAmis; i++) {
            if (amis [i].estAccepte()) {      // les demandes en attente ne sont pas des amis
                amis [i].getUtilisateur().recevoirMessage(nom, sujet, corps);
                nbEnvoyes++;
            }
        }
        if (nbEnvoyes == 0) return "pas ami";
        return null;
    }

    // Garde les 10 derniers messages reçus : si la boîte est pleine, le plus ancien disparaît
    void recevoirMessage (String origine, String sujet, String corps) {
        if (nbMessages == MAX_MESSAGES) {
            for (int i = 1; i < MAX_MESSAGES; i++) {
                boite [i - 1] = boite [i];
            }
            nbMessages--;
        }
        boite [nbMessages] = new Message (origine, sujet, corps);
        nbMessages++;
    }

    // Réponse à "lecture" : demandes d'ami en attente puis messages reçus, séparés par "|".
    // Lire n'efface rien.
    String lecture () {
        String elements = "";
        for (int i = 0; i < nbAmis; i++) {
            if (amis [i].estEnAttente()) {
                elements = ajouterElement(elements, "INVITATION;" + amis [i].getNom());
            }
        }
        for (int i = 0; i < nbMessages; i++) {
            elements = ajouterElement(elements, boite [i].versElement());
        }
        return elements;
    }

    // Ajoute un élément à une liste, avec "|" entre les éléments
    private static String ajouterElement (String liste, String element) {
        if (liste.length() == 0) return element;
        return liste + "|" + element;
    }
}
