# ru_project

Projet info ru.

![exemple](image.png)


![alt text](image-2.png)

## DOC

### Backend

![fonctionnement des tokens](tokens.png)

## Getting Started

First, clone the project:


```bash
git clone https://github.com/PlsJustDoIt/ru_project.git
```

cd into the project directory:

```bash
cd ru_project
```

give permissions to the scripts:

```bash
chmod +x *.sh
```

### Installation of backend

Run the install_backend.sh script:

```bash
./install_backend.sh
```

### cron job

```bash
pwd # copy the path
crontab -e
```
add the following line:

```bash
0 0 * * MON /usr/bin/curl --silent -o {your path to ru_project}/backend/menus.xml 'http://webservices-v2.crous-mobile.fr:8080/feed/bfc/externe/menu.xml' &>/dev/null
```

#### MongoDB

##### Local installation

<!-- ##### Create a database

```bash
mongosh
use admin
```
 -->

follow instructions after step 6 : https://thelinuxforum.com/articles/912-how-to-install-mongodb-on-ubuntu-24-04

create a database:

```bash
mongosh
use admin
db.createUser({
    user:"{your username}", 
    pwd:"password", 
    roles:[{role: "root", db:"admin"}]
    })
```


use the database:

```bash
use ru_project
db.createUser({
    user:"ru_project_user",
    pwd:"ru_project_password",
    roles:[{role: "readWrite", db:"ru_project"}]
    })

exit()
```
#### create a user with admin role:
```bash
# Generate a hashed password
node -e "console.log(require('bcrypt').hashSync('MySecretPassword', 10))"

# Copy the resulting hash and paste it below
mongosh
use ru_project
db.users.insertOne({
    username: "adminUser",
    password: "<PASTE_THE_HASH_HERE>",
    role: "admin"})
exit
```

##### env file

the following instructions are for development mode : 

generate a JWT_ACCESS_SECRET with the following command:

```bash
node -e "console.log(require('crypto').randomBytes(32).toString('hex'))"
```

**copy the key**

**_repeat the operation for the JWT_REFRESH_SECRET._**

add a .env file in the backend directory with the following content:

```bash
MONGO_URI="mongodb://ru_project_user:ru_project_password@127.0.0.1:27017/ru_project?authSource=ru_project"
JWT_ACCESS_SECRET="{your first generated key}"
JWT_REFRESH_SECRET="{your second generated key}"
GINKO_API_KEY="{your ginko api key}"
```


### Install Flutter

run the install_flutter.sh script:

```bash
./install_flutter.sh
```

Now, open vs code and install the following extensions:
- flutter
- dart

and try to create a new flutter project, it will ask you to install the flutter sdk, install it in `~/development/`.

finish the installation of flutter and dart plugins.

#### local installation

In debug mode the app talks to `http://localhost:5000`. Release builds use
`https://ru.mehmetates.fr` by default; override it at build time:

```bash
flutter build web --release --dart-define=SERVER_URL=https://your-domain.example
```

## Running the project

### Backend

To run the backend, follow the instructions in the backend directory:
```bash
cd backend
npx tsx watch src/server.ts # watch allows you to restart the server when you save a file
```

### Frontend

It is recommended to launch flutter with vs code, but you can also run it with the following commands:

```bash
flutter pub get
```

```bash
flutter run
```




## Deployment (Docker)

Everything needed to self-host lives in `deploy/`: the backend (API + AdminJS),
a dedicated MongoDB, and an nginx container serving the Flutter web build and
proxying `/api` and `/socket.io` to the backend. Only local ports are exposed:
`127.0.0.1:5010` (site) and `127.0.0.1:5011` (admin panel).

```bash
cd flutter && flutter build web --release && cd ..   # build the web app first
cp deploy/docker.env.example deploy/.env             # then fill in the secrets
cp backend/banned-words.example.json backend/banned-words.json   # then fill in the list
chmod 600 deploy/.env
docker compose -f deploy/docker-compose.yml up -d --build
```

- `deploy/.env`: `MONGO_PASSWORD`, `JWT_ACCESS_SECRET`, `JWT_REFRESH_SECRET`
  (generate with `openssl rand -hex 32`) and `GINKO_API_KEY`.
- `backend/banned-words.json` is private (git-ignored) and mounted into the API
  container: banned terms are rejected in usernames and masked (`****`) in chat
  messages. Without it only the username format is checked.
- Behind a reverse proxy, point it at `127.0.0.1:5010` with WebSocket support.
  Apache example (then `certbot --apache` for HTTPS):

```apache
<VirtualHost *:80>
    ServerName ru.example.fr
    ProxyPreserveHost On
    ProxyPass / http://127.0.0.1:5010/ upgrade=websocket
    ProxyPassReverse / http://127.0.0.1:5010/
</VirtualHost>
```

- First deployment only: create the 9 sectors of the RU Lumière map (r135),
  otherwise the Map tab shows the floor plan without any clickable sector:
  `docker exec -w /app/dist ru-api node scripts/script.js`
  (the restaurant must already exist: it is synced from the CROUS feed at startup).
- Admin panel, through an SSH tunnel only:
  `ssh -L 5011:127.0.0.1:5011 your-server`, then open `http://localhost:5011`
  (log in with the username of an account whose role is `admin`).
- After changing `deploy/nginx.conf`, run `docker restart ru-web`.

---

This project is a starting point for a Flutter application.

A few resources to get you started if this is your first Flutter project:

- [Lab: Write your first Flutter app](https://docs.flutter.dev/get-started/codelab)
- [Cookbook: Useful Flutter samples](https://docs.flutter.dev/cookbook)

For help getting started with Flutter development, view the
[online documentation](https://docs.flutter.dev/), which offers tutorials,
samples, guidance on mobile development, and a full API reference.

## Android release (APK)

L'APK est publié dans les [Releases GitHub](https://github.com/M3-4T35/ru_project/releases)
(identifiant `fr.mehmetates.moncampus`).

Signature : la clé de release n'est **pas** dans le repo. `flutter/android/key.properties`
(git-ignoré) pointe vers le keystore :

```properties
storePassword=...
keyPassword=...
keyAlias=moncampus
storeFile=/chemin/absolu/vers/moncampus-release.jks
```

Sans ce fichier, le build release est signé avec la clé de debug : il s'installe, mais ne
peut pas mettre à jour une version publiée. **Le keystore et son mot de passe doivent être
sauvegardés** : sans eux, aucune mise à jour n'est possible pour les utilisateurs.

```bash
cd flutter
flutter build apk --release                    # APK universel
flutter build apk --release --split-per-abi    # un APK par architecture (plus léger)
```

Avant une nouvelle release, incrémenter `version:` dans `pubspec.yaml` (le nombre après
`+` doit augmenter à chaque release, sinon Android refuse la mise à jour).

## Crédits et licence

MonCampus a été réalisé à plusieurs dans le cadre de l'université de Franche-Comté,
notamment avec **Léo Maugeri**, dont le dépôt d'origine est
[PlsJustDoIt/ru_project](https://github.com/PlsJustDoIt/ru_project). L'historique git
complet de ce dépôt indique qui a écrit quoi.

### Contribution de Mehmet Ates

D'après l'historique git (septembre 2024 – décembre 2026) :

- **Menus** : premier écran des menus du RU et son affichage par pages, gestion du RU
  fermé, `MenuProvider` ; en 2026, réécriture complète pour afficher **toutes** les
  sections publiées par le CROUS, repas par repas, comme sur le site.
- **Comptes et profil** : routes de mise à jour du compte (nom, mot de passe, statut),
  validation des champs, écran de profil, photo de profil (upload, cache),
  suppression de compte, formulaires de connexion et d'inscription.
- **Social** : recherche d'utilisateurs avec score de pertinence, demandes d'amis,
  interface du chat.
- **Carte du RU Lumière** : plan, modèle des secteurs, routes pour s'installer dans un
  secteur et voir ses amis, intégration à l'administration.
- **API** : documentation Swagger, logs (Winston, Morgan).
- **2026** :
  - auto-hébergement Docker sur [ru.mehmetates.fr](https://ru.mehmetates.fr) ;
  - filtre de contenu (noms d'utilisateur, messages) ;
  - correctifs du chat ;
  - onglet Bus avec tous les arrêts de Besançon ;
  - widgets Android redimensionnables (menu, bus) ;
  - anti-brute-force à la connexion ;
  - publication de l'APK signé.

### Licence

Ce dépôt **n'a pas de licence open source**. Tous les droits restent à leurs auteurs
respectifs : le code peut être consulté, mais pas réutilisé ni redistribué sans leur
accord.
