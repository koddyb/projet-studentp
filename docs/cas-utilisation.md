# Cas d'utilisation

Ce diagramme représente les fonctionnalités **prévues** par le
[cahier des charges fonctionnel](cahier-des-charges-fonctionnel.md), et non
les fonctionnalités déjà développées. Les trois acteurs sont l'administrateur,
le formateur et l'étudiant. Une ligne associe un acteur à une action ; elle ne
représente pas une succession d'étapes.

GitHub ne propose pas de diagramme de cas d'utilisation UML natif dans
Mermaid : le diagramme utilise donc un graphe Mermaid, avec les acteurs à gauche
et les cas d'utilisation regroupés dans la plateforme.

```mermaid
flowchart LR
    A[Administrateur]
    F[Formateur]
    E[Étudiant]

    subgraph P["Plateforme de formation"]
        direction TB

        subgraph C["Comptes et accès"]
            CONNECT([Se connecter et se déconnecter])
            REGISTER([Créer son compte étudiant])
            ACCOUNTS([Gérer et désactiver les comptes])
        end

        subgraph PEOPLE["Étudiants et formateurs"]
            STUDENTS([Gérer les étudiants])
            SEARCH_STUDENTS([Rechercher et filtrer les étudiants])
            TRAINERS([Gérer les formateurs])
            SEARCH_TRAINERS([Rechercher les formateurs])
        end

        subgraph COURSES["Formations"]
            BROWSE([Consulter, rechercher, filtrer et trier les formations])
            MANAGE_COURSES([Créer, modifier et supprimer les formations])
            OWN_COURSES([Consulter ses formations et leurs étudiants])
        end

        subgraph ENROLL["Inscriptions et notes"]
            MANAGE_ENROLL([Gérer et consulter les inscriptions])
            VALIDATE([Valider ou refuser une inscription])
            ENROLL_SELF([Demander une inscription])
            CANCEL_SELF([Annuler son inscription])
            VIEW_SELF([Consulter ses inscriptions, notes et moyenne])
            GRADE([Saisir et corriger les notes])
            OWN_AVG([Consulter les moyennes de ses formations])
        end

        subgraph STATS["Tableau de bord"]
            DASHBOARD([Consulter les statistiques globales et graphiques])
        end
    end

    A --- CONNECT
    F --- CONNECT
    E --- CONNECT
    E --- REGISTER
    A --- ACCOUNTS
    A --- STUDENTS
    A --- SEARCH_STUDENTS
    A --- TRAINERS
    A --- SEARCH_TRAINERS
    A --- BROWSE
    E --- BROWSE
    A --- MANAGE_COURSES
    F --- OWN_COURSES
    A --- MANAGE_ENROLL
    A --- VALIDATE
    E --- ENROLL_SELF
    E --- CANCEL_SELF
    E --- VIEW_SELF
    A --- GRADE
    F --- GRADE
    F --- OWN_AVG
    A --- DASHBOARD
```

## Précisions sur les actions

- **Gérer les étudiants** : ajouter, lister, consulter, modifier, désactiver
  et supprimer ; la recherche comprend le filtre par niveau.
- **Gérer les formateurs** : ajouter, lister, modifier, désactiver et supprimer ;
  la consultation inclut les formations d'un formateur.
- **Gérer les inscriptions** : inscrire un étudiant, consulter les inscriptions
  par étudiant ou formation et annuler une inscription. L'administrateur
  valide ou refuse les demandes en attente.
- Un étudiant crée son propre compte et n'agit que sur ses inscriptions et ses
  notes. Son annulation est soumise aux conditions de la règle RG-18.
- Un formateur consulte ses formations et leurs inscrits ; il ne saisit ou ne
  corrige des notes que pour les formations dont il est responsable. Seules
  les inscriptions confirmées peuvent être notées.
- Le tableau de bord administrateur comprend les totaux, les répartitions,
  les moyennes et les classements prévus dans le cahier des charges ; au moins
  trois statistiques sont représentées par des graphiques.

Les contrôles d'accès, de saisie et de sécurité s'appliquent aux actions
concernées. Les règles détaillées, notamment celles de capacité, d'annulation
et de suppression, restent celles du cahier des charges fonctionnel.
