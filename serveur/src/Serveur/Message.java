package Serveur;

/**
 * COPIE DE TRAVAIL (version adaptée au nouveau Utilisateur.java de Duvall).
 * Un message reçu : origine, sujet, corps.
 */
class Message {
    private final String origine;   // qui a écrit ("serveur" pour les messages automatiques)
    private final String sujet;     // sujet, ou nom du groupe pour un message de groupe
    private final String corps;

    Message (String o, String s, String c) {
        origine = o;
        sujet = s;
        corps = c;
    }

    // Format d'un élément dans la réponse à "lecture" : MESSAGE;origine;sujet;corps
    String versElement () {
        return "MESSAGE;" + origine + ";" + sujet + ";" + corps;
    }
}
