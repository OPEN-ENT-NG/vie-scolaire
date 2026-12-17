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

Le build tourne dans Docker (front pnpm + gulp + sass, puis backend Maven).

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