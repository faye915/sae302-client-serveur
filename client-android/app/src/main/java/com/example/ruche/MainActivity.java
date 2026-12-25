package com.example.ruche;

import android.content.Intent;
import android.os.Bundle;
import android.widget.Button;
import android.widget.EditText;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;

import com.example.ruche.modele.Utilisateur;
import com.example.ruche.reseau.ClientUDP;

// CONTRÔLEUR de la page de connexion :
// il lit l'écran (vue), demande la requête au modèle (Utilisateur),
// l'envoie au serveur (ClientUDP) et affiche la réponse.
public class MainActivity extends AppCompatActivity {

    EditText editEmail, editMdp;
    TextView textInfo;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main); // affiche activity_main.xml

        // on récupère les éléments de l'écran grâce à leur id
        editEmail = findViewById(R.id.editEmail);
        editMdp = findViewById(R.id.editMdp);
        textInfo = findViewById(R.id.textInfo);
        Button boutonConnexion = findViewById(R.id.boutonConnexion);
        TextView lienCreer = findViewById(R.id.lienCreer);

        // clic sur "Se connecter" -> connexion,email,mdp
        boutonConnexion.setOnClickListener(v -> {
            Utilisateur u = lireUtilisateur();
            if (u != null) envoyer(u.requeteConnexion());
        });

        // clic sur "Créer un compte" -> creation,email,mdp
        lienCreer.setOnClickListener(v -> {
            Utilisateur u = lireUtilisateur();
            if (u != null) envoyer(u.requeteCreation());
        });
    }

    // fabrique un Utilisateur avec ce qui est tapé ; renvoie null si c'est invalide
    Utilisateur lireUtilisateur() {
        String email = editEmail.getText().toString().trim();
        String mdp = editMdp.getText().toString().trim();
        Utilisateur u = new Utilisateur(email, mdp);
        if (!u.estValide()) {
            textInfo.setText("Email ou mot de passe vide, ou contient , | ;");
            return null;
        }
        return u;
    }

    // Android interdit le réseau sur le fil de l'écran : on passe par un Thread
    void envoyer(String requete) {
        textInfo.setText("Envoi...");
        new Thread(() -> {
            String reponse = ClientUDP.envoyer(requete);   // réseau (dans le Thread)
            runOnUiThread(() -> afficher(reponse));        // retour sur l'écran
        }).start();
    }

    // le serveur répond "serveur,login,commande,OK[,données]"
    //                 ou "serveur,login,commande,ERREUR,raison"
    void afficher(String reponse) {
        // on découpe en 5 morceaux max : [0]serveur [1]login [2]commande [3]OK/ERREUR [4]reste
        String[] morceaux = reponse.split(",", 5);

        if (morceaux.length >= 4 && morceaux[3].equals("OK")) {
            if (morceaux[2].equals("connexion")) {
                textInfo.setText("");
                // on ouvre la page 2 en lui donnant l'email de l'utilisateur
                Intent intent = new Intent(this, AccueilActivity.class);
                intent.putExtra("email", morceaux[1]);
                startActivity(intent);
            } else {
                textInfo.setText("Compte créé, tu peux te connecter");
            }
        } else if (morceaux.length >= 5) {
            textInfo.setText("Erreur : " + morceaux[4]);    // la raison donnée par le serveur
        } else {
            textInfo.setText(reponse);                     // réponse inattendue : on l'affiche telle quelle
        }
    }
}
