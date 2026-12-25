package com.example.ruche;

import android.content.res.ColorStateList;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;

import com.example.ruche.modele.Anonyme;
import com.example.ruche.reseau.ClientUDP;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;

// PAGE 2 (contrôleur) : amis, messages (conversations), groupes et anonyme
// 4 onglets en haut ; on affiche UNE section à la fois (les autres sont cachées).
public class AccueilActivity extends AppCompatActivity {

    // Sujet mis sur nos messages privés (le protocole demande un sujet, l'écran n'en montre plus)
    static final String SUJET = "Message";

    String email;                 // l'email de l'utilisateur connecté (reçu de la page 1)
    EditText editAmi;                                  // section Amis
    EditText editCorps;                                // section Conversation
    EditText editGroupe, editMembre;                   // section Groupes
    EditText editCode, editAnonyme;                    // section Anonyme
    TextView textAnonyme;         // résultat de la messagerie anonyme
    TextView textNomAmi;          // nom de l'ami (ou du groupe) en haut de la conversation
    LinearLayout listeAmis, listeAmisMessages, listeGroupes, bulles;
    ScrollView defilement;
    View pastilleAmis, pastilleMessages, pastilleGroupes;   // les ronds rouges des onglets

    String[] mesAmis = new String[0];                 // dernière liste d'amis reçue
    // mes groupes : le serveur de Duvall n'a pas de commande pour les demander,
    // donc l'appli construit la liste elle-même (groupes créés, complétés, où on écrit ou reçoit)
    List<String> mesGroupes = new ArrayList<>();
    String groupeEnCours = "";                        // groupe de la dernière requête de groupe envoyée
    // conversation ouverte (null = aucune) : le login d'un ami, ou "#" + nom pour un groupe
    // (le # permet de ne pas confondre un groupe "bob" et un ami "bob")
    String ouvert = null;
    // les conversations : pour chaque ami ou groupe, la liste des messages ("moi:texte" ou "lui:texte")
    // Nos messages envoyés ne sont pas renvoyés par le serveur : on les garde ici, dans l'appli.
    HashMap<String, List<String>> conversations = new HashMap<>();
    HashSet<String> nonLus = new HashSet<>();         // conversations avec des messages pas encore lus

    // éléments de la lecture précédente (null = première lecture)
    List<String> dejaVus = null;
    String derniereErreur = "";   // pour ne pas montrer 10 fois de suite la même pop-up

    // minuteur : relance la lecture toutes les 10 secondes.
    // Sans ça, on ne reçoit rien tout seul, et le serveur nous déconnecte au bout de 30 s.
    Handler minuteur = new Handler(Looper.getMainLooper());
    Runnable lectureAuto = new Runnable() {
        @Override
        public void run() {
            envoyer("lecture," + email);
            minuteur.postDelayed(this, 10000);   // se relance dans 10 000 ms
        }
    };

    // les sections et les 4 onglets
    View sectionAmis, sectionMessages, sectionConversation, sectionGroupes, sectionAnonyme;
    Button ongletAmis, ongletMessages, ongletGroupes, ongletAnonyme;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_accueil);

        // on récupère l'email envoyé par la page 1
        email = getIntent().getStringExtra("email");
        TextView textBonjour = findViewById(R.id.textBonjour);
        textBonjour.setText("Bonjour " + email);

        editAmi = findViewById(R.id.editAmi);
        editCorps = findViewById(R.id.editCorps);
        editGroupe = findViewById(R.id.editGroupe);
        editMembre = findViewById(R.id.editMembre);
        editCode = findViewById(R.id.editCode);
        editAnonyme = findViewById(R.id.editAnonyme);
        listeGroupes = findViewById(R.id.listeGroupes);
        textAnonyme = findViewById(R.id.textAnonyme);
        textNomAmi = findViewById(R.id.textNomAmi);
        listeAmis = findViewById(R.id.listeAmis);
        listeAmisMessages = findViewById(R.id.listeAmisMessages);
        bulles = findViewById(R.id.bulles);
        defilement = findViewById(R.id.defilement);
        pastilleAmis = findViewById(R.id.pastilleAmis);
        pastilleMessages = findViewById(R.id.pastilleMessages);
        pastilleGroupes = findViewById(R.id.pastilleGroupes);

        // ----- ONGLETS -----
        sectionAmis = findViewById(R.id.sectionAmis);
        sectionMessages = findViewById(R.id.sectionMessages);
        sectionConversation = findViewById(R.id.sectionConversation);
        sectionGroupes = findViewById(R.id.sectionGroupes);
        sectionAnonyme = findViewById(R.id.sectionAnonyme);
        ongletAmis = bouton(R.id.ongletAmis);
        ongletMessages = bouton(R.id.ongletMessages);
        ongletGroupes = bouton(R.id.ongletGroupes);
        ongletAnonyme = bouton(R.id.ongletAnonyme);
        ongletAmis.setOnClickListener(v -> {
            montrer(sectionAmis, ongletAmis);
            pastilleAmis.setVisibility(View.GONE);   // on a regardé : plus de pastille
            envoyer("amis," + email);                // on redemande la liste au serveur
        });
        ongletMessages.setOnClickListener(v -> {
            montrer(sectionMessages, ongletMessages);
            envoyer("amis," + email);                // la liste doit être à jour pour cliquer dessus
        });
        ongletGroupes.setOnClickListener(v -> {
            montrer(sectionGroupes, ongletGroupes);
            pastilleGroupes.setVisibility(View.GONE);
        });
        ongletAnonyme.setOnClickListener(v -> montrer(sectionAnonyme, ongletAnonyme));
        montrer(sectionAmis, ongletAmis);   // au départ : onglet Amis
        envoyer("amis," + email);           // ... avec la liste des amis

        // ----- AMIS -----
        bouton(R.id.bDemander).setOnClickListener(v -> {
            if (ok(editAmi)) envoyer("demande_ami," + email + "," + texte(editAmi));
        });
        bouton(R.id.bAccepter).setOnClickListener(v -> {
            if (ok(editAmi)) envoyer("reponse_ami," + email + "," + texte(editAmi) + ",oui");
        });
        bouton(R.id.bRefuser).setOnClickListener(v -> {
            if (ok(editAmi)) envoyer("reponse_ami," + email + "," + texte(editAmi) + ",non");
        });

        // ----- CONVERSATION ----- : on écrit à l'ami ou au groupe ouvert
        bouton(R.id.bEnvoyer).setOnClickListener(v -> {
            if (ouvert != null && ok(editCorps)) {
                String corps = texte(editCorps);
                if (ouvert.startsWith("#")) {                // c'est un groupe
                    groupeEnCours = ouvert.substring(1);     // on enlève le #
                    envoyer("message_groupe," + email + "," + groupeEnCours + "," + corps);
                } else {                                     // c'est un ami
                    envoyer("message," + email + "," + ouvert + "," + SUJET + "," + corps);
                }
                ajouterMessage(ouvert, "moi:" + corps);      // on le garde pour l'afficher à droite
                editCorps.setText("");
                afficherConversation();
            }
        });

        // ----- GROUPES -----
        bouton(R.id.bCreerGroupe).setOnClickListener(v -> {
            if (ok(editGroupe)) {
                groupeEnCours = texte(editGroupe);   // on retient le nom : il ira dans la liste si OK
                envoyer("creer_groupe," + email + "," + groupeEnCours);
            }
        });
        bouton(R.id.bAjoutMembre).setOnClickListener(v -> {
            if (ok(editGroupe) && ok(editMembre)) {
                groupeEnCours = texte(editGroupe);
                envoyer("ajout_membre," + email + "," + groupeEnCours + "," + texte(editMembre));
            }
        });

        // ----- ANONYME ----- (rendu 4.3 : on n'envoie jamais le code, seulement son SHA-256)
        // 1) les deux tapent le même code et cliquent sur Associer (moins de 60 s d'écart)
        bouton(R.id.bAssocier).setOnClickListener(v -> {
            if (ok(editCode))
                envoyer("secret_associer," + email + "," + Anonyme.idcode(texte(editCode)));
        });
        // 2) envoyer : le message est chiffré (XOR avec le code + Base64) AVANT de partir
        bouton(R.id.bEnvoyerAnonyme).setOnClickListener(v -> {
            if (ok(editCode) && ok(editAnonyme)) {
                String code = texte(editCode);
                String chiffre = Anonyme.chiffrer(texte(editAnonyme), code);
                envoyer("secret_envoi," + email + "," + Anonyme.idcode(code) + "," + chiffre);
            }
        });
        // 3) lire : le serveur renvoie le message chiffré puis l'efface (lu une seule fois)
        bouton(R.id.bLireAnonyme).setOnClickListener(v -> {
            if (ok(editCode))
                envoyer("secret_lecture," + email + "," + Anonyme.idcode(texte(editCode)));
        });

        // ----- DÉCONNEXION -----
        // ferme la page 2 -> on revient à la page 1 (la requête part dans onDestroy)
        findViewById(R.id.bDeconnexion).setOnClickListener(v -> finish());

        remplirGroupes();             // liste des groupes vide au départ
        minuteur.post(lectureAuto);   // première lecture tout de suite, puis toutes les 10 s
    }

    // Appelée quand la page se ferme : bouton "Se déconnecter" OU bouton retour du téléphone
    @Override
    protected void onDestroy() {
        super.onDestroy();
        minuteur.removeCallbacks(lectureAuto);   // on arrête la lecture automatique
        if (isFinishing()) {                     // vraie fermeture (pas une simple rotation d'écran)
            envoyer("deconnexion," + email);
        }
    }

    // Affiche une section et cache les autres ; l'onglet choisi devient foncé
    void montrer(View section, Button onglet) {
        sectionAmis.setVisibility(View.GONE);
        sectionMessages.setVisibility(View.GONE);
        sectionConversation.setVisibility(View.GONE);
        sectionGroupes.setVisibility(View.GONE);
        sectionAnonyme.setVisibility(View.GONE);
        section.setVisibility(View.VISIBLE);
        if (section != sectionConversation) ouvert = null;   // on a quitté la conversation

        Button[] onglets = {ongletAmis, ongletMessages, ongletGroupes, ongletAnonyme};
        for (Button b : onglets) {
            boolean choisi = (b == onglet);
            int fond = choisi ? R.color.brun : R.color.miel;
            int texte = choisi ? R.color.blanc : R.color.brun;
            b.setBackgroundTintList(ColorStateList.valueOf(ContextCompat.getColor(this, fond)));
            b.setTextColor(ContextCompat.getColor(this, texte));
        }
    }

    // petits raccourcis pour écrire moins de code
    Button bouton(int id)    { return findViewById(id); }
    String texte(EditText e) { return e.getText().toString().trim(); }

    // un champ est bon s'il n'est pas vide et ne contient pas | ;
    // (la virgule est interdite partout sauf dans un texte de message, qui est le dernier champ)
    boolean ok(EditText champ) {
        String t = texte(champ);
        // (le message anonyme peut tout contenir : il est chiffré en Base64 avant d'être envoyé)
        if (champ == editAnonyme) {
            if (t.isEmpty()) { champ.setError("Vide"); return false; }
            return true;
        }
        boolean dernierChamp = (champ == editCorps);
        boolean interdit = t.contains("|") || t.contains(";")
                || (!dernierChamp && t.contains(","));
        if (t.isEmpty() || interdit) {
            champ.setError("Vide ou caractère interdit");
            return false;
        }
        return true;
    }

    // le réseau est interdit sur le fil de l'écran : on passe par un Thread,
    // puis on revient sur le fil de l'écran (runOnUiThread) pour afficher la réponse
    void envoyer(String requete) {
        new Thread(() -> {
            String reponse = ClientUDP.envoyer(requete);
            runOnUiThread(() -> afficher(reponse));
        }).start();
    }

    // Pop-up Android classique : titre "Erreur", la raison du serveur, bouton OK en bas à droite
    void popupErreur(String raison) {
        if (isFinishing()) return;                   // la page se ferme : pas de pop-up
        if (raison.equals(derniereErreur)) return;   // déjà montrée (ex. serveur éteint toutes les 10 s)
        derniereErreur = raison;
        new AlertDialog.Builder(this)
                .setTitle("Erreur")
                .setMessage(raison)
                .setPositiveButton("OK", null)      // null = le bouton ferme juste la pop-up
                .show();
    }

    // réponse : "serveur,login,commande,OK[,données]" ou "serveur,login,commande,ERREUR,raison"
    void afficher(String reponse) {
        // [0]serveur [1]login [2]commande [3]OK/ERREUR [4]données ou raison
        String[] morceaux = reponse.split(",", 5);
        if (morceaux.length < 4) {
            popupErreur("Réponse inattendue : " + reponse);
            return;
        }
        // la session a expiré ou le serveur a redémarré : retour à la page de connexion
        if (reponse.endsWith("ERREUR,non connecté")) {
            finish();
            return;
        }
        String commande = morceaux[2];
        String donnees = (morceaux.length == 5) ? morceaux[4] : "";

        // ----- PAS BON : une pop-up avec la raison envoyée par le serveur -----
        if (morceaux[3].equals("ERREUR")) {
            if (commande.startsWith("secret_") && donnees.equals("refusé"))
                donnees = "refusé (code faux, délai de 60 s dépassé ou déjà 2 personnes)";
            popupErreur(donnees);
            return;
        }
        // ----- BON : on n'affiche pas la réponse, on met juste l'écran à jour -----
        derniereErreur = "";
        if (commande.equals("amis")) afficherListeAmis(donnees);
        if (commande.equals("lecture")) afficherBoite(donnees);
        if (commande.startsWith("secret_")) afficherAnonyme(commande, donnees);
        // la liste des amis a changé : on la redemande
        if (commande.equals("reponse_ami")) {
            editAmi.setText("");
            envoyer("amis," + email);
        }
        if (commande.equals("demande_ami")) editAmi.setText("");
        // groupe créé, complété ou message de groupe accepté : j'en fais partie -> dans ma liste
        if (commande.equals("creer_groupe") || commande.equals("ajout_membre")
                || commande.equals("message_groupe"))
            ajouterGroupe(groupeEnCours);
    }

    // ===================== AMIS =====================

    // liste reçue du serveur : "ami1|ami2|ami3" (vide si je n'ai pas encore d'ami)
    // On la met dans les DEUX onglets (Amis et Messages) : chaque ami est une ligne cliquable.
    void afficherListeAmis(String liste) {
        mesAmis = liste.isEmpty() ? new String[0] : liste.split("\\|");
        remplirListe(listeAmis);
        remplirListe(listeAmisMessages);
    }

    void remplirListe(LinearLayout conteneur) {
        conteneur.removeAllViews();                       // on vide l'ancienne liste
        if (mesAmis.length == 0) {
            conteneur.addView(ligne("Tu n'as pas encore d'ami."));
            return;
        }
        for (String ami : mesAmis) {
            String texte = "👤 " + ami;
            if (nonLus.contains(ami)) texte += "   🔴";      // il m'a écrit et je n'ai pas lu
            TextView ligne = ligne(texte);
            ligne.setOnClickListener(v -> ouvrirConversation(ami));   // clic = on discute
            conteneur.addView(ligne);
        }
    }

    // fabrique une ligne de liste : texte sur fond blanc arrondi (comme les champs)
    TextView ligne(String texte) {
        TextView t = new TextView(this);
        t.setText(texte);
        t.setTextSize(16);
        t.setTextColor(ContextCompat.getColor(this, R.color.brun));
        t.setBackgroundResource(R.drawable.champ);
        t.setPadding(40, 30, 40, 30);
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        p.topMargin = 16;
        t.setLayoutParams(p);
        return t;
    }

    // ===================== CONVERSATION =====================

    // ouvre la conversation avec un ami
    void ouvrirConversation(String ami) {
        montrer(sectionConversation, ongletMessages);
        ouvert = ami;                            // (après montrer, qui le remet à null)
        textNomAmi.setText("👤 " + ami);
        nonLus.remove(ami);                      // on lit ses messages : ils ne sont plus "non lus"
        if (!resteUnAmiNonLu()) pastilleMessages.setVisibility(View.GONE);
        afficherConversation();
    }

    // ouvre la conversation d'un groupe : même écran, mais l'onglet Groupes reste choisi
    void ouvrirGroupe(String groupe) {
        montrer(sectionConversation, ongletGroupes);
        ouvert = "#" + groupe;
        textNomAmi.setText("👥 " + groupe);
        nonLus.remove(ouvert);
        remplirGroupes();                        // pour enlever son 🔴
        afficherConversation();
    }

    // reste-t-il un AMI (pas un groupe, qui commence par #) avec des messages non lus ?
    boolean resteUnAmiNonLu() {
        for (String cle : nonLus) if (!cle.startsWith("#")) return true;
        return false;
    }

    // ajoute un message dans la conversation d'un ami (la crée si besoin)
    void ajouterMessage(String ami, String message) {
        if (!conversations.containsKey(ami)) conversations.put(ami, new ArrayList<>());
        conversations.get(ami).add(message);
    }

    // redessine toutes les bulles : les siennes à gauche (blanc), les miennes à droite (gris)
    void afficherConversation() {
        bulles.removeAllViews();
        List<String> messages = conversations.get(ouvert);
        if (messages == null) {
            TextView vide = new TextView(this);
            vide.setText("Pas encore de message. Écris le premier !");
            vide.setTextColor(ContextCompat.getColor(this, R.color.brun_clair));
            vide.setPadding(0, 30, 0, 0);
            bulles.addView(vide);
            return;
        }
        for (String m : messages) {
            boolean deMoi = m.startsWith("moi:");
            String texte = m.substring(m.indexOf(':') + 1);    // on enlève "moi:" ou "lui:"

            TextView bulle = new TextView(this);
            bulle.setText(texte);
            bulle.setTextSize(16);
            bulle.setTextColor(ContextCompat.getColor(this, R.color.brun));
            bulle.setBackgroundResource(R.drawable.champ);
            if (deMoi) bulle.setBackgroundTintList(
                    ColorStateList.valueOf(ContextCompat.getColor(this, R.color.miel)));
            bulle.setPadding(36, 22, 36, 22);
            bulle.setMaxWidth(getResources().getDisplayMetrics().widthPixels * 2 / 3);

            LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            p.gravity = deMoi ? Gravity.END : Gravity.START;   // moi à droite, lui à gauche
            p.topMargin = 14;
            bulle.setLayoutParams(p);
            bulles.addView(bulle);
        }
        // on descend en bas de l'écran pour voir le dernier message
        defilement.post(() -> defilement.fullScroll(View.FOCUS_DOWN));
    }

    // ===================== GROUPES =====================

    // ajoute un groupe à ma liste (s'il n'y est pas déjà) puis réaffiche la liste
    void ajouterGroupe(String nom) {
        if (!mesGroupes.contains(nom)) mesGroupes.add(nom);
        remplirGroupes();
    }

    // la liste des groupes : une ligne cliquable par groupe, comme pour les amis
    void remplirGroupes() {
        listeGroupes.removeAllViews();
        if (mesGroupes.isEmpty()) {
            listeGroupes.addView(ligne("Tu n'es dans aucun groupe pour l'instant."));
            return;
        }
        for (String groupe : mesGroupes) {
            String texte = "👥 " + groupe;
            if (nonLus.contains("#" + groupe)) texte += "   🔴";   // nouveau message dans ce groupe
            TextView ligne = ligne(texte);
            ligne.setOnClickListener(v -> ouvrirGroupe(groupe));    // clic = on ouvre le groupe
            listeGroupes.addView(ligne);
        }
    }

    // ===================== LECTURE (toutes les 10 s) =====================

    // Boîte : "INVITATION;demandeur" ou "MESSAGE;origine;sujet;corps", séparés par |
    // Le serveur renvoie TOUTE la boîte à chaque fois (il n'efface rien).
    // Un élément est NOUVEAU s'il n'était pas dans la lecture précédente.
    void afficherBoite(String liste) {
        String[] elements = liste.isEmpty() ? new String[0] : liste.split("\\|");
        boolean premiere = (dejaVus == null);
        List<String> anciens = premiere ? new ArrayList<>() : new ArrayList<>(dejaVus);

        String demandeur = "";
        for (String element : elements) {
            // remove() renvoie false si l'élément n'était pas déjà là -> il est nouveau
            // (et ça marche même si on reçoit 2 fois le même texte)
            boolean nouveau = !anciens.remove(element);
            String[] champs = element.split(";", 4);

            if (champs[0].equals("INVITATION")) {
                demandeur = champs[1];                      // qui veut être mon ami
                if (nouveau) pastilleAmis.setVisibility(View.VISIBLE);
            } else if (champs.length == 4 && champs[1].equals("serveur") && champs[2].equals("Groupe")) {
                // "x t'a ajouté au groupe y" : le nom du groupe est juste après "au groupe "
                int i = champs[3].indexOf("au groupe ");
                if (i >= 0) ajouterGroupe(champs[3].substring(i + "au groupe ".length()));
                if (nouveau && !premiere) pastilleGroupes.setVisibility(View.VISIBLE);
            } else if (champs.length == 4 && champs[1].equals("serveur")) {
                // ex. "x a accepté" (invitation) : la liste d'amis a changé
                if (nouveau && !premiere) {
                    pastilleAmis.setVisibility(View.VISIBLE);
                    envoyer("amis," + email);
                }
            } else if (champs.length == 4 && !champs[2].equals(SUJET)) {
                // message de GROUPE : le serveur met le nom du groupe à la place du sujet
                // (nos messages privés ont toujours le sujet "Message")
                ajouterGroupe(champs[2]);
                if (nouveau) {
                    // il va à GAUCHE dans la conversation du groupe, avec le nom de celui qui écrit
                    String cle = "#" + champs[2];
                    ajouterMessage(cle, "lui:" + champs[1] + " : " + champs[3]);
                    if (cle.equals(ouvert)) {
                        afficherConversation();             // je suis dans ce groupe
                    } else if (!premiere) {
                        nonLus.add(cle);                    // sinon : pastille rouge
                        pastilleGroupes.setVisibility(View.VISIBLE);
                        remplirGroupes();
                    }
                }
            } else if (champs.length == 4 && nouveau) {
                // message privé d'un ami : il va à GAUCHE dans sa conversation
                String ami = champs[1];
                ajouterMessage(ami, "lui:" + champs[3]);
                if (ami.equals(ouvert)) {
                    afficherConversation();                 // je suis en train de lui parler
                } else if (!premiere) {
                    nonLus.add(ami);                        // sinon : pastille rouge
                    pastilleMessages.setVisibility(View.VISIBLE);
                }
            }
        }
        dejaVus = java.util.Arrays.asList(elements);   // on retient ce qu'on vient de voir

        // demande d'ami : pas de message, juste la pastille rouge sur Amis.
        // On écrit le login du demandeur dans le champ : il ne reste qu'à toucher Accepter ou Refuser.
        if (!demandeur.isEmpty() && texte(editAmi).isEmpty()) editAmi.setText(demandeur);
        remplirListe(listeAmis);              // on redessine les listes pour montrer les 🔴
        remplirListe(listeAmisMessages);
    }

    // ===================== ANONYME =====================
    //   secret_associer -> OK,attente (on attend l'autre) ou OK,associe (c'est bon)
    //   secret_envoi    -> OK
    //   secret_lecture  -> OK,chiffre (à déchiffrer avec le code) ou OK tout court (rien à lire)
    void afficherAnonyme(String commande, String donnees) {
        if (commande.equals("secret_associer") && donnees.equals("attente")) {
            textAnonyme.setText("Code enregistré. Ton correspondant a 60 s pour taper le même code.");
        } else if (commande.equals("secret_associer")) {
            textAnonyme.setText("Associés ! Vous pouvez vous écrire anonymement.");
        } else if (commande.equals("secret_envoi")) {
            editAnonyme.setText("");                          // le message est parti : on vide le champ
            textAnonyme.setText("Message anonyme envoyé.");
        } else if (donnees.isEmpty()) {
            textAnonyme.setText("Aucun message anonyme.");
        } else {
            String message = Anonyme.dechiffrer(donnees, texte(editCode));
            textAnonyme.setText("Message anonyme : " + message
                    + "\n(il vient d'être effacé du serveur)");
        }
    }
}
