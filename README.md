# Baccalauréat+ | لعبة الحروف

![Java](https://img.shields.io/badge/Java-17+-orange)
![JavaFX](https://img.shields.io/badge/JavaFX-21-blue)
![License](https://img.shields.io/badge/License-MIT-green)

## 📝 Description

**Baccalauréat+** est une version modernisée du jeu classique du Petit Bac (aussi connu sous le nom de "لعبة الحروف" en arabe). C'est une application JavaFX qui permet de jouer seul ou en multijoueur via réseau local.

### Fonctionnalités principales

- 🎮 **Mode Solo** : Jouez contre la montre et améliorez votre score
- 👥 **Mode Multijoueur** : Affrontez vos amis en réseau local via TCP
- ✅ **Validation API** : Les mots sont validés automatiquement via des API externes
- 💾 **Cache Local** : Les mots déjà validés sont stockés localement pour des parties plus rapides
- 📊 **Statistiques** : Suivez vos performances avec des statistiques détaillées
- 🏆 **Classement** : Comparez vos scores avec les autres joueurs
- 📑 **Export** : Exportez vos résultats en PDF ou CSV
- 🎨 **Thèmes** : Interface personnalisable avec thème clair/sombre

## 🏗️ Architecture

Le projet suit l'architecture **MVC (Model-View-Controller)** :

```
src/main/java/com/baccalaureatplus/
├── model/           # Modèles de données
├── view/            # Fichiers FXML (interface)
├── controller/      # Contrôleurs JavaFX
├── service/         # Logique métier
├── dao/             # Accès aux données
└── network/         # Communication réseau
```

## 🛠️ Technologies utilisées

- **Java 17** - Langage de programmation
- **JavaFX 21** - Framework d'interface graphique
- **Maven** - Gestionnaire de dépendances
- **MySQL/PostgreSQL** - Base de données
- **Gson** - Parsing JSON
- **iText 7** - Génération PDF
- **Apache Commons CSV** - Export CSV
- **SLF4J + Logback** - Logging

## 📋 Prérequis

- JDK 17 ou supérieur
- Maven 3.8+
- MySQL 8.0+ ou PostgreSQL 13+ (optionnel)
- Connexion Internet (pour la validation API)

## 🚀 Installation

### 1. Cloner le projet

```bash
git clone https://github.com/votre-repo/baccalaureat-plus.git
cd baccalaureat-plus
```

### 2. Configurer la base de données (optionnel)

```bash
# MySQL
mysql -u root -p < src/main/resources/sql/init_mysql.sql

# PostgreSQL
psql -U postgres -f src/main/resources/sql/init_postgresql.sql
```

### 3. Configurer Firebase

**IMPORTANT : Configuration Firebase requise**

1. Copiez le fichier template :
```bash
cp src/main/resources/config/firebase-credentials.json.template src/main/resources/config/firebase-credentials.json
```

2. Allez sur [Firebase Console](https://console.firebase.google.com/)
3. Sélectionnez votre projet ou créez-en un nouveau
4. Allez dans Project Settings → Service Accounts
5. Cliquez sur "Generate new private key"
6. Téléchargez le fichier JSON et copiez son contenu dans `src/main/resources/config/firebase-credentials.json`

**⚠️ NE COMMITEZ JAMAIS le fichier `firebase-credentials.json` sur Git !**

### 4. Configurer les autres fichiers properties

Modifiez les fichiers dans `src/main/resources/config/` selon votre environnement :
- `database.properties` - Configuration de la base de données
- `api.properties` - Configuration des API de validation
- `game.properties` - Paramètres du jeu

### 5. Compiler et exécuter

```bash
# Compiler
mvn clean compile

# Exécuter
mvn javafx:run

# Ou créer un JAR exécutable
mvn clean package
java -jar target/baccalaureat-plus-1.0.0.jar
```

## 🎮 Utilisation

### Mode Solo

1. Lancez l'application
2. Cliquez sur "🎮 Mode Solo"
3. Entrez votre pseudo
4. Sélectionnez les catégories
5. Jouez ! Remplissez les champs avant la fin du temps

### Mode Multijoueur

#### Héberger une partie
1. Cliquez sur "👥 Multijoueur"
2. Choisissez "Créer une partie"
3. Partagez le code de partie avec vos amis
4. Attendez que tous les joueurs soient prêts
5. Lancez la partie

#### Rejoindre une partie
1. Cliquez sur "👥 Multijoueur"
2. Choisissez "Rejoindre une partie"
3. Entrez l'adresse du serveur et le code
4. Cliquez sur "Prêt" quand vous êtes prêt

## 🔧 Configuration

### Base de données

```properties
# src/main/resources/config/database.properties
db.type=MySQL
db.host=localhost
db.port=3306
db.name=baccalaureat_plus
db.user=root
db.password=
```

### API de validation

```properties
# src/main/resources/config/api.properties
api.type=dictionary
api.dictionary.url=https://api.dictionaryapi.dev/api/v2/entries/
api.timeout=10
api.cache.enabled=true
```

### Paramètres de jeu

```properties
# src/main/resources/config/game.properties
game.roundTime=60
game.roundsPerGame=10
game.pointsCorrect=10
game.pointsUnique=20
```

## 📁 Structure du projet

```
BaccalaureatPlus/
├── pom.xml                          # Configuration Maven
├── README.md                        # Ce fichier
├── src/
│   ├── main/
│   │   ├── java/
│   │   │   └── com/baccalaureatplus/
│   │   │       ├── MainApp.java           # Point d'entrée
│   │   │       ├── Launcher.java          # Launcher pour JAR
│   │   │       ├── controller/            # Contrôleurs
│   │   │       ├── dao/                   # Accès données
│   │   │       ├── model/                 # Modèles
│   │   │       ├── network/               # Réseau
│   │   │       └── service/               # Services
│   │   └── resources/
│   │       ├── config/                    # Fichiers config
│   │       ├── css/                       # Styles CSS
│   │       ├── fxml/                      # Vues FXML
│   │       ├── images/                    # Images
│   │       ├── sql/                       # Scripts SQL
│   │       └── logback.xml                # Config logging
│   └── test/                              # Tests unitaires
└── target/                                # Fichiers compilés
```

## 🤝 Contribution

Les contributions sont les bienvenues ! N'hésitez pas à :

1. Fork le projet
2. Créer une branche (`git checkout -b feature/nouvelle-fonctionnalite`)
3. Commit vos changements (`git commit -am 'Ajouter nouvelle fonctionnalité'`)
4. Push la branche (`git push origin feature/nouvelle-fonctionnalite`)
5. Ouvrir une Pull Request

## 📜 Licence

Ce projet est sous licence MIT. Voir le fichier `LICENSE` pour plus de détails.

## 👨‍💻 Auteur

Développé avec ❤️ pour le cours de développement Java.

## 🙏 Remerciements

- [Dictionary API](https://dictionaryapi.dev/) - API gratuite de dictionnaire
- [Datamuse API](https://www.datamuse.com/api/) - API de mots
- [Wikipedia API](https://www.mediawiki.org/wiki/API:Main_page) - API Wikipedia
- [JavaFX](https://openjfx.io/) - Framework UI
- [iText](https://itextpdf.com/) - Bibliothèque PDF
