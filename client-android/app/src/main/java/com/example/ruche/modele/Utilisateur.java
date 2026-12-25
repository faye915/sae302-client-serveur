package com.example.ruche.modele;

// MODÈLE : un utilisateur = un email (son login) + un mot de passe.
// C'est lui qui sait fabriquer les requêtes du protocole.
public class Utilisateur {

    private final String email;
    private final String mdp;

    public Utilisateur(String email, String mdp) {
        this.email = email;
        this.mdp = mdp;
    }

    public String getEmail() { return email; }

    // les champs ne doivent pas être vides ni contenir , | ; (séparateurs du protocole)
    public boolean estValide() {
        String texte = email + mdp;
        return !email.isEmpty() && !mdp.isEmpty()
                && !texte.contains(",") && !texte.contains("|") && !texte.contains(";");
    }

    // connexion,login,mdp
    public String requeteConnexion() { return "connexion," + email + "," + mdp; }

    // creation,login,mdp
    public String requeteCreation()  { return "creation," + email + "," + mdp; }
}
