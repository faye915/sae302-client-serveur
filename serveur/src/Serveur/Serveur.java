package Serveur;

import java.io.IOException;
import java.net.DatagramPacket;
import java.net.DatagramSocket;
import java.net.InetAddress;
import java.nio.charset.StandardCharsets;

/**
 * Serveur UDP du réseau social.
 * Rôle : recevoir une requête, la traduire en appel de méthode métier
 * (classes Utilisateur / Ami / Message), puis renvoyer la réponse.
 * Il ne contient AUCUNE règle métier sur les amis ou les messages.
 */
public class Serveur {
    static final int PORT = 3333;
    static final int TAILLE_DATAGRAMME = 8192;   // taille max d'un datagramme
    static final int MAX_UTILISATEURS = 4;
    static final int MAX_CHAMP = 64;             // longueur max d'un champ (login, mot de passe, sujet...)
    static final int MAX_CORPS = 200;            // longueur max du corps d'un message
    static final int INDEX_CORPS = 4;            // place du corps dans "message,login,dest,sujet,corps"
    static final int MAX_GROUPES = 4;

    private DatagramSocket socket;
    private DatagramPacket recu;
    private byte [] buffer;

    // -> ArrayList<Utilisateur> serait préférable (voir le compte rendu)
    private final Utilisateur [] utilisateurs = new Utilisateur [MAX_UTILISATEURS];
    private int nbUtilisateurs = 0;
    private final Groupe [] groupes = new Groupe [MAX_GROUPES];
    private int nbGroupes = 0;

    // ajout : relations anonymes (messagerie anonyme, rendu 4.3)
    static final int MAX_RELATIONS = 10;
    static final int MAX_CHIFFRE = 400;          // longueur max d'un message chiffré (Base64)
    private final RelationAnonyme [] relations = new RelationAnonyme [MAX_RELATIONS];
    private int nbRelations = 0;
    Serveur () throws IOException {
        socket = new DatagramSocket (PORT);
        buffer = new byte [TAILLE_DATAGRAMME];
        recu = new DatagramPacket (buffer, buffer.length);   // le buffer reçoit les octets, sa taille fixe le maximum
    }

    // Boucle principale : reçoit une requête, la traite, renvoie la réponse
    void demarrer () throws IOException {
        System.out.println("Serveur en cours");
        while (true) {
            String requete = recu();                 // bloque jusqu'à l'arrivée d'une requête
            System.out.println("recu = " + requete);
            // split sépare la chaîne sur les virgules, en 5 morceaux maximum :
            // le corps d'un message est le dernier champ et peut contenir des virgules
            // ex : "message,a,b,Coucou,Salut, ça va ?" -> t[0]=message t[1]=a t[2]=b t[3]=Coucou t[4]=Salut, ça va ?
            String [] t = decouper(requete);
            envoi(traiter(t, recu.getAddress(), recu.getPort()));
        }
    }

    // ------------------------------------------------------------------
    //  UDP : réception et envoi
    // ------------------------------------------------------------------

    // Reçoit un datagramme et le renvoie sous forme de texte
    private String recu () throws IOException {
        recu.setLength(buffer.length);           // on remet la taille max avant chaque réception,
                                                 // sinon un long message serait coupé à la taille du précédent
        socket.receive(recu);
        // getLength() = nombre d'octets vraiment reçus (le buffer est plus grand)
        return new String (recu.getData(), 0, recu.getLength(), StandardCharsets.UTF_8);
    }

    // Envoie un texte au client qui vient d'écrire (adresse et port lus dans le paquet reçu)
    private void envoi (String msg) throws IOException {
        byte [] message = msg.getBytes(StandardCharsets.UTF_8);
        // la longueur est celle du tableau d'octets (un "é" fait 2 octets en UTF-8)
        DatagramPacket envoye = new DatagramPacket (message, message.length, recu.getAddress(), recu.getPort());
        socket.send(envoye);
        System.out.println("envoye = " + msg);
    }

    // ------------------------------------------------------------------
    //  Format des réponses
    // ------------------------------------------------------------------

    // Réponse positive : serveur,login,commande,OK[,données]  (pas de données = pas de dernière virgule)
    private String ok (String login, String commande, String donnees) {
        String reponse = "serveur," + login + "," + commande + ",OK";
        if (donnees.length() > 0) reponse = reponse + "," + donnees;
        return reponse;
    }

    // Réponse négative : serveur,login,commande,ERREUR,raison
    private String erreur (String login, String commande, String raison) {
        return "serveur," + login + "," + commande + ",ERREUR," + raison;
    }

    // Transforme le résultat d'une méthode métier : raison == null -> OK, sinon -> ERREUR
    private String reponse (String login, String commande, String raison) {
        if (raison == null) return ok(login, commande, "");
        return erreur(login, commande, raison);
    }

    // Le corps est le dernier champ et peut contenir des virgules :
    //   message,a,b,Coucou,Salut, ça va ?        -> 5 morceaux max
    //   message_groupe,a,projet,Salut, ça va ?   -> 4 morceaux max
    private String [] decouper (String requete) {
        String commande = requete.split(",", 2) [0];
        int limite = 5;
        if (commande.equals("message_groupe") || commande.equals("secret_envoi")) limite = 4;
        return requete.split(",", limite);
    }

    // Place du corps dans la requête (0 = pas de corps)
    private int indexCorps (String commande) {
        if (commande.equals("message")) return 4;
        if (commande.equals("message_groupe") || commande.equals("secret_envoi")) return 3;
        return 0;
    }
    // ------------------------------------------------------------------
    //  Vérification d'une requête
    // ------------------------------------------------------------------

    // Nombre de champs de chaque commande (commande et login compris), 0 si la commande n'existe pas
    private int nbChamps (String commande) {
        if (commande.equals("creation") || commande.equals("connexion") || commande.equals("demande_ami") || commande.equals("creer_groupe")) return 3;
        if (commande.equals("secret_associer") || commande.equals("secret_lecture")) return 3;
        if (commande.equals("deconnexion") || commande.equals("amis") || commande.equals("lecture")) return 2;
        if (commande.equals("groupes")) return 2;     // ajout : liste de mes groupes
        if (commande.equals("reponse_ami") || commande.equals("ajout_membre") || commande.equals("message_groupe")
                || commande.equals("secret_envoi")) return 4;
        if (commande.equals("message")) return 5;
        return 0;
    }

    // "|" et ";" sont réservés aux listes : interdits dans les textes saisis
    private boolean contientCaractereInterdit (String texte) {
        return texte.indexOf('|') >= 0 || texte.indexOf(';') >= 0;
    }

    // Vérifie les champs saisis. Renvoie la raison du refus, ou null si tout est valide.
    private String verifierChamps (String [] t) {
        for (int i = 1; i < t.length; i++) {
            if (contientCaractereInterdit(t [i])) return "caractère interdit";
        }
        for (int i = 1; i < t.length; i++) {
            if (t [i].isEmpty()) return "champ vide";
            int max = MAX_CHAMP;
            if (i == indexCorps(t [0])) max = MAX_CORPS;
            // ajout : un message chiffré en Base64 est plus long que le texte d'origine
            if (i == indexCorps(t [0]) && t [0].equals("secret_envoi")) max = MAX_CHIFFRE;
            if (t [i].length() > max) return "champ trop long";
        }
        return null;
    }

    // ------------------------------------------------------------------
    //  Traitement d'une requête : traduction protocole -> méthodes métier
    // ------------------------------------------------------------------

    // Renvoie le texte de la réponse à envoyer au client
    private String traiter (String [] t, InetAddress adresse, int port) {
        String commande = t [0];
        String login = "";
        if (t.length > 1) login = t [1];

        // 1. La requête est-elle bien formée ?
        if (nbChamps(commande) == 0) return erreur(login, commande, "commande inconnue");
        if (t.length < nbChamps(commande)) return erreur(login, commande, "requête invalide");
        String raison = verifierChamps(t);
        if (raison != null) return erreur(login, commande, raison);

        // 2. Commandes sans session ouverte
        if (commande.equals("creation")) return creation(login, t [2]);
        if (commande.equals("connexion")) return connexion(login, t [2], adresse, port);

        // 3. Toutes les autres : l'utilisateur doit être connecté, depuis ce client
        Utilisateur moi = trouve(login);
        if (moi == null || moi.estConnecteDepuis(adresse, port) == false) {
            return erreur(login, commande, "non connecté");
        }
        moi.rafraichirSession();    // il vient de parler : sa session repart pour 30 secondes

        if (commande.equals("deconnexion")) {
            moi.fermerSession();
            return ok(login, commande, "");
        }
        if (commande.equals("amis")) return ok(login, commande, moi.listeAmis());
        if (commande.equals("lecture")) return ok(login, commande, moi.lecture());
        if (commande.equals("demande_ami")) return reponse(login, commande, demandeAmi(moi, t [2]));
        if (commande.equals("reponse_ami")) return reponse(login, commande, reponseAmi(moi, t [2], t [3]));
        if (commande.equals("message")) return reponse(login, commande, message(moi, t [2], t [3], t [4]));
        if (commande.equals("creer_groupe")) return reponse(login, commande, creerGroupe(moi, t [2]));
        if (commande.equals("ajout_membre")) return reponse(login, commande, ajoutMembre(moi, t [2], t [3]));
        if (commande.equals("message_groupe")) return reponse(login, commande, messageGroupe(moi, t [2], t [3]));
        // ajout : groupes,login  ->  OK,groupe1|groupe2  (les groupes dont je suis membre)
        if (commande.equals("groupes")) return ok(login, commande, listeGroupes(moi));
        // ajout : messagerie anonyme (rendu 4.3), avec la classe RelationAnonyme de Duvall
        if (commande.equals("secret_associer")) return secretAssocier(moi, t [2]);
        if (commande.equals("secret_envoi")) return secretEnvoi(moi, t [2], t [3]);
        if (commande.equals("secret_lecture")) return secretLecture(moi, t [2]);
        return erreur(login, commande, "commande inconnue");
    }

    // ------------------------------------------------------------------
    //  Les commandes
    // ------------------------------------------------------------------

    // Cherche un utilisateur par son nom, null s'il n'existe pas
    private Utilisateur trouve (String nom) {
        for (int i = 0; i < nbUtilisateurs; i++) {
            if (utilisateurs [i].getNom().equals(nom)) return utilisateurs [i];
        }
        return null;
    }

    // creation,login,mdp
    private String creation (String login, String mdp) {
        // (ordre conservé : table pleine testée avant "compte existant")
        if (nbUtilisateurs >= MAX_UTILISATEURS) return erreur(login, "creation", "4 utilisateurs atteints");
        if (trouve(login) != null) return erreur(login, "creation", "compte existant");
        utilisateurs [nbUtilisateurs] = new Utilisateur (login, mdp);
        nbUtilisateurs++;
        return ok(login, "creation", "");
    }

    // connexion,login,mdp  ->  réponse OK avec la liste des amis
    private String connexion (String login, String mdp, InetAddress adresse, int port) {
        Utilisateur moi = trouve(login);
        if (moi == null) return erreur(login, "connexion", "connexion impossible");
        if (moi.verifierMotDePasse(mdp) == false) return erreur(login, "connexion", "connexion impossible");
        if (moi.estConnecte()) return erreur(login, "connexion", "déjà connecté");
        moi.ouvrirSession(adresse, port);        // on retient IP + port du client
        return ok(login, "connexion", moi.listeAmis());
    }

    // demande_ami,login,ami   (renvoie la raison du refus, ou null)
    private String demandeAmi (Utilisateur moi, String nomCible) {
        Utilisateur cible = trouve(nomCible);
        if (cible == null) return "inconnu";
        return moi.demanderAmi(cible);
    }

    // reponse_ami,login,demandeur,oui ou non   (renvoie la raison du refus, ou null)
    private String reponseAmi (Utilisateur moi, String nomDemandeur, String choix) {
        Utilisateur demandeur = trouve(nomDemandeur);     // null si le demandeur n'existe pas
        if (choix.equals("oui")) return moi.accepterDemande(demandeur);
        if (choix.equals("non")) return moi.refuserDemande(demandeur);
        // choix incorrect : "aucune demande" passe avant "réponse invalide"
        if (moi.aDemandeEnAttenteDe(demandeur)) return "réponse invalide";
        return "aucune demande";
    }

    // message,login,destinataire,sujet,corps   (renvoie la raison du refus, ou null)
    private String message (Utilisateur moi, String dest, String sujet, String corps) {
        if (dest.equals("TOUS")) return moi.envoyerATous(sujet, corps);
        return moi.envoyerMessage(trouve(dest), sujet, corps);
    }
    
    private Groupe trouveGroupe (String nom) {
        for (int i = 0; i < nbGroupes; i++) {
            if (groupes [i].getNom().equals(nom)) return groupes [i];
        }
    return null;
    }

    private String creerGroupe (Utilisateur moi, String nomGroupe) {
        if (trouveGroupe(nomGroupe) != null) return "nom déjà pris";
        if (nbGroupes >= MAX_GROUPES) return "trop de groupes";
        groupes [nbGroupes] = new Groupe (nomGroupe, moi);
        nbGroupes++;
        return null;
    }

    private String ajoutMembre (Utilisateur moi, String nomGroupe, String nomAmi) {
        Groupe g = trouveGroupe(nomGroupe);
        if (g == null) return "groupe inconnu";
        Utilisateur nouveau = trouve(nomAmi);
        String raison = g.ajouterMembre(moi, nouveau);
        // ajout : le nouveau membre est prévenu par un message du serveur dans sa boîte
        if (raison == null) nouveau.recevoirMessage("serveur", "Groupe", moi.getNom() + " t'a ajouté au groupe " + nomGroupe);
        return raison;
    }

    // ajout : noms des groupes dont "moi" est membre, séparés par "|"
    private String listeGroupes (Utilisateur moi) {
        String liste = "";
        for (int i = 0; i < nbGroupes; i++) {
            if (groupes [i].estMembre(moi)) {
                if (liste.length() > 0) liste = liste + "|";
                liste = liste + groupes [i].getNom();
            }
        }
        return liste;
    }

    private String messageGroupe (Utilisateur moi, String nomGroupe, String corps) {
        Groupe g = trouveGroupe(nomGroupe);
        if (g == null) return "groupe inconnu";
        return g.envoyerMessage(moi, corps);
    }
    // ------------------------------------------------------------------
    //  Messagerie anonyme (ajout) : toute erreur répond seulement "refusé"
    // ------------------------------------------------------------------

    // Cherche la relation d'un idcode ; une relation en attente depuis plus de 60 s est supprimée
    private RelationAnonyme trouveRelation (String idcode) {
        for (int i = 0; i < nbRelations; i++) {
            if (relations [i].getIdcode().equals(idcode)) {
                if (relations [i].estExpiree()) {           // personne n'est venu à temps
                    relations [i] = relations [nbRelations - 1];
                    nbRelations--;
                    return null;
                }
                return relations [i];
            }
        }
        return null;
    }

    // secret_associer,login,idcode  ->  OK,attente (premier) ou OK,associe (second)
    private String secretAssocier (Utilisateur moi, String idcode) {
        String login = moi.getNom();
        RelationAnonyme r = trouveRelation(idcode);
        if (r == null) {                                    // personne n'a encore tapé ce code
            if (nbRelations >= MAX_RELATIONS) return erreur(login, "secret_associer", "refusé");
            relations [nbRelations] = new RelationAnonyme (idcode, moi);
            nbRelations++;
            return ok(login, "secret_associer", "attente");
        }
        if (r.associer(moi) != null) return erreur(login, "secret_associer", "refusé");
        return ok(login, "secret_associer", "associe");
    }

    // secret_envoi,login,idcode,chiffre  ->  OK
    private String secretEnvoi (Utilisateur moi, String idcode, String chiffre) {
        RelationAnonyme r = trouveRelation(idcode);
        if (r == null || r.deposer(moi, chiffre) != null) return erreur(moi.getNom(), "secret_envoi", "refusé");
        return ok(moi.getNom(), "secret_envoi", "");
    }

    // secret_lecture,login,idcode  ->  OK,chiffre  (ou OK seul s'il n'y a rien), puis effacé
    private String secretLecture (Utilisateur moi, String idcode) {
        RelationAnonyme r = trouveRelation(idcode);
        String message = null;
        if (r != null) message = r.lireEtEffacer(moi);
        if (message == null) return erreur(moi.getNom(), "secret_lecture", "refusé");
        return ok(moi.getNom(), "secret_lecture", message);
    }

    public static void main (String [] args) throws IOException {
        new Serveur ().demarrer();
    }
}
