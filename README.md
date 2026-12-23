# À propos de l'application Vie Scolaire  
* Licence : [AGPL v3](http://www.gnu.org/licenses/agpl.txt) - Copyright Région Hauts-de-France, Département de l'Essonne, Région Nouvelle Aquitaine
* Développeur(s) : CGI
* Financeur(s) : Région Hauts-de-France, Département de la Seine-et-Marne, Région Nouvelle Aquitaine, Mairie de Paris, CGI
* Description : Application de vie scolaire

# Présentation du module

L'application Vie Scolaire est le socle commun des modules de vie scolaire (Compétences, Présences, Emploi du temps, Cahier de textes, Massmailing, Incidents). Elle porte le paramétrage partagé et l'activation de ces services par établissement.

Elle gère notamment (voir `src/main/java/fr/openent/viescolaire/controller/`) :

* les périodes et l'année scolaire, les créneaux horaires ;
* les matières et sous-matières, les services d'enseignement et la co-intervention ;
* les classes, groupes d'enseignement et regroupements, les élèves (trombinoscope, mémento) ;
* l'activation des services par établissement et l'initialisation de l'établissement ;
* l'import CSV.

Les fonctionnalités d'évaluation (devoirs, compétences, relevés de notes, bilans de fin de cycle) sont dans le module Compétences.

## Construction
```
./build.sh init clean install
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

Seul `/viescolaire/public/**` est servi depuis le disque. La vue HTML (`view-src/`), l'i18n et l'API viennent de la
recette : modifier `view-src/` ou ajouter une clé i18n n'a donc aucun effet en local.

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
        "massmailing": false,
        "incidents": false
    },
    "initDefaultSubject": "ÉCOLE"
  }
}

</pre>

Si vous souhaitez avoir accès depuis vie scolaire aux modules présents dans services, vous devez mettre à ***true*** les modules souhaités.