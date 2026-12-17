# À propos de l'application Vie Scolaire  
* Licence : [AGPL v3](http://www.gnu.org/licenses/agpl.txt) - Copyright Région Hauts-de-France, Département de l'Essonne, Région Nouvelle Aquitaine
* Développeur(s) : CGI
* Financeur(s) : Région Hauts-de-France, Département de la Seine-et-Marne, Région Nouvelle Aquitaine, Mairie de Paris, CGI
* Description : Application de vie scolaire

# Présentation du module

L'application Vie Scolaire implémente des fonctionnalités de gestion des devoirs et de visualisation des résultats des élèves.

#### Evaluation

* Création de devoirs, évaluation possible de compétences, évaluation numérique ou non.
* Edition de devoirs.
* Ajout de notes et d'appréciations.
* Visualisation des devoirs numériques non-notés ou partiellement notés, avec pourcentage de complétion.
* Mise à jour en temps réel des notes minimum, maximum et de la moyenne lors de la notation d'un devoir.
* Gestion des remplacements.

#### Resultat

* Compte-rendus des évaluations de compétences.
* Historique des évaluations de compétences.
* Bilan de fin de cycle, export vers pdf.
* Releve de notes

## Construction
```
gradle copyMod
```

Le front se construit sous **Node 24** (image `opendigitaleducation/node:24-alpine-pnpm`, cf. `docker-compose.yml`).
En local, `nvm use` sélectionne la version déclarée dans `.nvmrc`.

## Développement local (watcher + proxy vers une recette)

Permet de développer le front TypeScript/AngularJS sans installer le backend en local : le bundle est reconstruit
à la volée (webpack via la tâche gulp `watch-dev`), le Sass est recompilé, et tout le reste (page HTML, `ng-app.js`,
thème, i18n, API, autres modules) est proxyfié vers une recette distante avec la session de l'utilisateur connecté.
Le navigateur se recharge automatiquement à chaque modification d'un `.ts` ou d'un template.

1. `nvm use` puis `pnpm install`
2. `cp .env.template .env` (une seule fois — rend le module détectable par `dev-auth-fetcher`)
3. `dev-auth-fetcher connect` (`--watch` pour maintenir la session) — ou le skill Claude `auth-user-frontend` —
   pour remplir le `.env`
4. `pnpm dev` → ouvre `http://localhost:3000/viescolaire` (port modifiable : `PORT=3001 pnpm dev`)

`/viescolaire/public/**` et l'i18n du module (`/viescolaire/i18n`, lu depuis `src/main/resources/i18n/<lang>.json`
selon `Accept-Language`, `fr` par défaut) sont servis depuis le disque : une clé ajoutée est visible au rechargement,
avant déploiement. Les surcharges de thème appliquées par le backend et l'i18n des autres modules viennent de la
recette, tout comme la vue HTML (`view-src/`) et l'API : modifier `view-src/` n'a donc aucun effet en local.

Des templates plateforme copiés par un ancien build complet (`public/template/entcore/`, `public/templates/entcore/`)
seraient servis en local à la place de ceux de la recette : les supprimer s'ils existent.

Le CSS applicatif est compilé dans le `theme.css` du skin (ode-themes) et non servi depuis `/viescolaire/public/css/`.
Le serveur de dev injecte la feuille compilée localement (`pnpm watch:sass`, ou ponctuellement `pnpm build:sass`)
après le thème. Le rendu est indicatif : les variables du skin déployé ne sont pas celles de la compilation locale.

Une session expirée se manifeste par une redirection vers `/auth/login`, signalée explicitement dans la console du
serveur de dev : régénérer alors le `.env`.

## Configuration

<pre>
{
  "config": {
    ...
    "temporary-directory": "/tmp",
    "exports" : {
       "template-path" : "./public/templates/pdf/"
    },
    "update-classes" : {
       "timeout-transaction" : 1000,
       "enable-date" : "2021-09-20"
    },
    "services": {
        "competences": false,
        "presences": false,
        "edt": false,
        "diary": false,
        "massmailing": false
    },
    "initDefaultSubject": "ÉCOLE"
  }
}

</pre>

Si vous souhaitez avoir accès depuis vie scolaire aux modules présents dans services, vous devez mettre à ***true*** les modules souhaités.