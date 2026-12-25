package com.example.ruche.reseau;

import java.net.DatagramPacket;
import java.net.DatagramSocket;
import java.net.InetAddress;
import java.net.SocketTimeoutException;
import java.nio.charset.StandardCharsets;

// Cette classe s'occupe UNIQUEMENT du réseau :
// elle envoie une requête au serveur en UDP et renvoie sa réponse.
// Elle reprend le "CLIENT UDP" du cours (envoi + réception d'un DatagramPacket).
public class ClientUDP {

    // 10.0.2.2 = l'ordinateur qui lance l'émulateur (là où tourne le serveur NetBeans).
    // Sur un vrai téléphone, mettre l'IP du PC serveur (ex : "192.168.1.20").
    static final String IP_SERVEUR = "10.0.2.2";   // attention : 10.0.2.2 (pas 10.0.0.2)
    static final int PORT = 3333;

    // Envoie "requete" au serveur et attend sa réponse (2 secondes max).
    // ATTENTION : à appeler dans un Thread, jamais directement depuis l'écran.
    // UNE SEULE socket pour toute l'appli : le serveur reconnaît le client à son IP + PORT.
    // Si on ouvrait une nouvelle socket à chaque envoi, le port changerait
    // et le serveur répondrait "non connecté" après la connexion.
    static DatagramSocket socket;

    // synchronized : un seul envoi à la fois (sinon deux réponses pourraient se mélanger)
    public static synchronized String envoyer(String requete) {
        try {
            if (socket == null) {
                socket = new DatagramSocket();   // créée une seule fois, port gardé ensuite
                socket.setSoTimeout(2000);       // on n'attend pas plus de 2 s
            }

            // 1) ENVOI : on transforme le texte en octets et on l'envoie
            InetAddress adresse = InetAddress.getByName(IP_SERVEUR);
            byte[] donnees = requete.getBytes(StandardCharsets.UTF_8);
            DatagramPacket envoye = new DatagramPacket(donnees, donnees.length, adresse, PORT);
            socket.send(envoye);

            // 2) RÉCEPTION : on prépare une boîte vide de 8192 octets et on attend
            byte[] buffer = new byte[8192];
            DatagramPacket recu = new DatagramPacket(buffer, buffer.length);
            socket.receive(recu);

            // 3) on retransforme les octets reçus en texte
            return new String(recu.getData(), 0, recu.getLength(), StandardCharsets.UTF_8);

        } catch (SocketTimeoutException e) {
            return "serveur,-,reseau,ERREUR,pas de reponse (serveur eteint ?)";
        } catch (Exception e) {
            return "serveur,-,reseau,ERREUR," + e.getMessage();
        }
    }
}
