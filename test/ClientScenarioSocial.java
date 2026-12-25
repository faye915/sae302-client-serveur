
import java.io.IOException;
import java.net.DatagramPacket;
import java.net.DatagramSocket;
import java.net.InetAddress;

// Client de test en console : joue un scénario et affiche les réponses du serveur
public class ClientScenarioSocial {

  static final String IP_SERVEUR = "127.0.0.1"; // localhost
  static final int PORT = 3333;                 // port du serveur 
  DatagramSocket socket;
  InetAddress address;

  // envoie une phrase au serveur
  void envoi(String msg) throws IOException {
    byte[] message = msg.getBytes("UTF-8");
    DatagramPacket envoye = new DatagramPacket(message, message.length, address, PORT);
    socket.send(envoye);
    System.out.println("envoye : " + msg);
  }

  // attend la réponse du serveur (2 s max)
  String recu() throws IOException {
    byte[] buf = new byte[8192];
    DatagramPacket recu = new DatagramPacket(buf, buf.length);
    socket.receive(recu);
    return new String(recu.getData(), 0, recu.getLength(), "UTF-8");
  }

  // envoie puis affiche la réponse
  void test(String msg) throws IOException {
    envoi(msg);
    System.out.println("recu   : " + recu() + "\n");
  }

  ClientScenarioSocial() throws IOException {
    address = InetAddress.getByName(IP_SERVEUR);
    socket = new DatagramSocket();
    socket.setSoTimeout(2000);

    test("creation,francois@mail.fr,1234");
    test("creation,hakim@mail.fr,abcd");
    test("creation,francois@mail.fr,1234");          // ERREUR attendue : existe déjà
    test("connexion,francois@mail.fr,1234");
    test("connexion,jean@mail.fr,0000");             // ERREUR attendue : inconnu
    test("demande_ami,francois@mail.fr,hakim@mail.fr");
    test("connexion,hakim@mail.fr,abcd");
    test("lecture,hakim@mail.fr");                   // doit montrer l'invitation
    test("reponse_ami,hakim@mail.fr,francois@mail.fr,oui");
    test("amis,francois@mail.fr");
    test("message,francois@mail.fr,hakim@mail.fr,cours,salut");
    test("lecture,hakim@mail.fr");                   // doit montrer le message
    test("creer_groupe,francois@mail.fr,projet");
    test("ajout_membre,francois@mail.fr,projet,hakim@mail.fr");
    test("message_groupe,francois@mail.fr,projet,reunion demain");
    test("deconnexion,francois@mail.fr");
    socket.close();
  }

  public static void main(String[] args) throws IOException {
    new ClientScenarioSocial();
  }
}
