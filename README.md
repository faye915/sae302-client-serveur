# SAE 302 : application communicante client-serveur

Application de messagerie réalisée en Java pendant la SAE 302 « Développer des applications communicantes », en BUT Réseaux et Télécommunications (IUT Belfort-Montbéliard).

Elle se compose d'un **client Android** et d'un **serveur Java** qui dialoguent en **UDP** avec un protocole que nous avons défini.

| Connexion | Messages | Groupe | Anonyme |
|---|---|---|---|
| ![Écran de connexion](docs/connexion.png) | ![Conversation avec un ami](docs/messages.png) | ![Conversation de groupe](docs/groupe.png) | ![Messagerie anonyme](docs/anonyme.png) |

## Le but de la SAE

Le but n'est pas de faire un vrai réseau social, mais de **comprendre comment deux programmes communiquent par le réseau** :

- concevoir un protocole applicatif au-dessus d'UDP ;
- programmer un serveur qui répond à plusieurs clients ;
- programmer un client graphique qui utilise ce protocole ;
- vérifier l'ensemble avec un client de test et des scénarios.

## L'architecture client-serveur

Les clients ne se parlent jamais directement. Tout passe par le serveur, qui garde les comptes, les amis et les messages.

```mermaid
flowchart LR
    A["Client Android 1"] <-->|"UDP, port 3333"| S["Serveur Java"]
    B["Client Android 2"] <-->|"UDP, port 3333"| S
    T["Client de test (console)"] <-->|"UDP, port 3333"| S
    S --- M[("Données en mémoire")]
```

- **Le client** affiche les écrans, envoie une requête et affiche la réponse.
- **Le serveur** reçoit la requête, la vérifie, la traite et répond.
- Le client parle toujours en premier. Le serveur ne fait que répondre, donc l'appli demande ses nouveaux messages toutes les 10 secondes.

### Exemple : Alice écrit à Bob

```mermaid
sequenceDiagram
    participant A as Alice (client)
    participant S as Serveur
    participant B as Bob (client)
    A->>S: message,alice,bob,Message,Salut
    S-->>A: serveur,alice,message,OK
    Note over S: Le message attend dans la boîte de Bob
    B->>S: lecture,bob
    S-->>B: serveur,bob,lecture,OK,MESSAGE;alice;Message;Salut
```

Bob n'a pas besoin d'être connecté quand Alice écrit : le message l'attend sur le serveur.

### Pourquoi UDP ?

Avec UDP, il n'y a pas de connexion à ouvrir et tous les clients utilisent le même port du serveur. Le serveur peut donc traiter les requêtes une par une dans une seule boucle, sans thread.

En échange, UDP ne garantit pas l'arrivée des paquets. La réponse du serveur sert d'accusé de réception : sans réponse au bout de 2 secondes, le client affiche une erreur.

## Le protocole

Les échanges sont de simples textes, avec des champs séparés par des virgules.

- Requête : `commande,login,paramètres...`
- Réponse positive : `serveur,login,commande,OK[,données]`
- Réponse négative : `serveur,login,commande,ERREUR,raison`

| Requête | Rôle |
|---|---|
| `creation,login,mdp` | Créer un compte |
| `connexion,login,mdp` | Se connecter |
| `deconnexion,login` | Se déconnecter |
| `demande_ami,login,ami` | Demander quelqu'un en ami |
| `reponse_ami,login,demandeur,oui` ou `non` | Accepter ou refuser une demande |
| `amis,login` | Lister ses amis |
| `message,login,destinataire,sujet,corps` | Écrire à un ami, ou à tous ses amis avec `TOUS` |
| `lecture,login` | Lire ses invitations et ses messages |
| `creer_groupe,login,groupe` | Créer un groupe |
| `ajout_membre,login,groupe,ami` | Ajouter un ami à un groupe |
| `message_groupe,login,groupe,corps` | Écrire à un groupe |
| `groupes,login` | Lister ses groupes (pas utilisée par l'appli) |
| `secret_associer,login,idcode` | Associer deux personnes avec un code commun |
| `secret_envoi,login,idcode,chiffre` | Envoyer un message chiffré |
| `secret_lecture,login,idcode` | Lire le message chiffré, qui est ensuite effacé |

Dans les listes, `|` sépare les éléments et `;` sépare les champs d'un élément.

### La messagerie anonyme

1. Les deux personnes tapent le même code, à moins de 60 secondes d'écart.
2. Le client n'envoie jamais ce code, seulement son empreinte SHA-256 (`idcode`).
3. Le message est chiffré sur le téléphone, par un XOR avec le code, puis écrit en Base64.
4. Le serveur garde le message chiffré et l'efface dès qu'il est lu.

## L'organisation du code

```
client-android/   Application Android (à ouvrir avec Android Studio)
serveur/          Serveur Java
test/             Client de test en console
docs/             Captures d'écran
```

**Côté client**, le code suit le modèle MVC :

- Vue : les fichiers XML de `res/layout`
- Contrôleur : `MainActivity` (connexion) et `AccueilActivity` (amis, messages, groupes, anonyme)
- Modèle : `Utilisateur` et `Anonyme`
- Réseau : `ClientUDP`, la seule classe qui envoie et reçoit des paquets

**Côté serveur** :

- `Serveur` reçoit les requêtes et appelle les bonnes méthodes
- `Utilisateur` gère le compte, la session, les amis et la boîte de messages
- `Ami`, `Message`, `Groupe` et `RelationAnonyme` représentent les données

## Lancer le projet

**1. Le serveur** (avec un JDK installé), depuis le dossier `serveur` :

```
javac -encoding UTF-8 -d classes src/Serveur/*.java
java -cp classes Serveur.Serveur
```

Sous Windows, `lancer_serveur.bat` fait la même chose avec le Java d'Android Studio. Attention, il arrête d'abord le programme qui occupe déjà le port 3333.

**2. Le test en console** (facultatif), depuis le dossier principal :

```
java test/ClientScenarioSocial.java
```

**3. L'application** : ouvrir `client-android` dans Android Studio et la lancer.

- Avec l'émulateur, l'adresse `10.0.2.2` déjà réglée désigne le PC.
- Avec un vrai téléphone, mettre l'adresse IP du PC dans `IP_SERVEUR` (fichier `ClientUDP.java`). Le téléphone et le PC doivent être sur le même réseau.

## Les limites

C'est un projet d'apprentissage, à ne pas utiliser pour de vrais échanges :

- 4 utilisateurs, 4 amis par personne et 4 groupes au maximum ;
- 10 messages gardés par personne ;
- les données sont perdues quand le serveur s'arrête ;
- les mots de passe circulent et sont stockés en clair, comme le prévoit le sujet ;
- le chiffrement XOR est simple et ne protège pas contre une vraie attaque.
