package com.example.ruche.modele;

import android.util.Base64;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;

// Outils de la messagerie anonyme (rendu, partie 4.3) :
//  - idcode    : l'empreinte SHA-256 du code. C'est elle qu'on envoie, JAMAIS le code lui-même.
//  - chiffrer  : XOR du message avec le code, puis Base64 pour que ça reste du texte.
//  - dechiffrer: l'inverse (Base64 -> octets, puis le même XOR).
public class Anonyme {

    // SHA-256 du code, écrit en hexadécimal (64 caractères)
    public static String idcode(String code) {
        try {
            MessageDigest sha = MessageDigest.getInstance("SHA-256");
            byte[] empreinte = sha.digest(code.getBytes(StandardCharsets.UTF_8));
            StringBuilder hexa = new StringBuilder();
            for (byte b : empreinte) {
                hexa.append(String.format("%02x", b));   // chaque octet -> 2 chiffres hexa
            }
            return hexa.toString();
        } catch (Exception e) {
            return "";                                   // n'arrive pas : SHA-256 existe toujours
        }
    }

    // message -> octets -> XOR avec le code -> Base64
    public static String chiffrer(String message, String code) {
        byte[] octets = message.getBytes(StandardCharsets.UTF_8);
        byte[] cle = code.getBytes(StandardCharsets.UTF_8);
        byte[] resultat = xor(octets, cle);
        // NO_WRAP : pas de retour à la ligne ; Base64 n'a ni virgule, ni | ni ;
        return Base64.encodeToString(resultat, Base64.NO_WRAP);
    }

    // Base64 -> octets -> XOR avec le code (le XOR s'annule) -> message
    public static String dechiffrer(String chiffre, String code) {
        byte[] octets = Base64.decode(chiffre, Base64.NO_WRAP);
        byte[] cle = code.getBytes(StandardCharsets.UTF_8);
        return new String(xor(octets, cle), StandardCharsets.UTF_8);
    }

    // XOR octet par octet ; la clé est répétée si le message est plus long qu'elle
    static byte[] xor(byte[] donnees, byte[] cle) {
        byte[] resultat = new byte[donnees.length];
        for (int i = 0; i < donnees.length; i++) {
            resultat[i] = (byte) (donnees[i] ^ cle[i % cle.length]);
        }
        return resultat;
    }
}
