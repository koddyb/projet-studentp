# 5. Présentation des principales fonctionnalités

Cette section présente l'application du point de vue de chaque rôle. Les droits
exacts et les règles sont décrits en [section 2](./02-cahier-des-charges.md). Les
captures viennent de l'application réelle, avec les seules données fictives de
`db/seed/seed.js`. Les dates de ce jeu de données sont calculées à partir du jour
de son chargement : les formations 01 à 20 sont en cours, les formations 21 à 30 à
venir.

## Éléments communs

Après la connexion, une barre de navigation propose les pages utiles au rôle,
indique la page active et permet de se déconnecter. Un étudiant peut créer son
compte depuis la page `/register`.

Les écrans suivent les mêmes principes : un message pendant le chargement, une
notification après une action réussie, et une alerte qui reprend le message de
l'API en cas de refus, par exemple « La formation est complète. ».

## Administrateur

Le tableau de bord donne les totaux, la moyenne générale et le prix moyen des
formations. Plus bas, des graphiques montrent les formations par catégorie, les
inscriptions confirmées par formation et les deux classements « Top 5 ».

![Tableau de bord de l'administrateur : totaux et graphiques](captures/admin-tableau-de-bord.png)\
*Figure 1 – Tableau de bord de l'administrateur : indicateurs et répartitions.*

Le catalogue des formations se filtre par texte, catégorie, niveau et statut, et
se trie, par exemple par prix ou par date de début. L'administrateur peut
ajouter une formation, puis la modifier ou la supprimer depuis sa fiche. Une
suppression interdite est refusée par l'API et le motif s'affiche.

![Liste des formations avec ses filtres](captures/admin-formations.png)\
*Figure 2 – Catalogue des formations : recherche, filtres et tri.*

Les pages « Étudiants » et « Formateurs » suivent le même modèle : recherche,
filtres, création et modification. La création d'un profil crée aussi le compte
de connexion. Un email déjà utilisé est signalé sous le champ concerné.

La page « Inscriptions » permet de filtrer les demandes par statut, puis de
valider ou de refuser celles qui sont en attente.

![Demandes d'inscription en attente avec les boutons Valider et Refuser](captures/admin-inscriptions.png)\
*Figure 3 – Traitement des demandes d'inscription en attente.*

## Formateur

Le formateur dispose d'un tableau de bord limité à ses formations, avec le nombre
d'inscriptions confirmées et la moyenne de chacune. La page « Inscriptions »
affiche d'abord les inscriptions confirmées à ses formations. Il y saisit ou
corrige une note entre 0 et 20, ligne par ligne. Les étudiants y sont désignés
par une référence, et non par leur nom.

![Inscriptions aux formations du formateur avec un champ de note par ligne](captures/formateur-notes.png)\
*Figure 4 – Saisie des notes par le formateur responsable : notes de la formation
01, déjà commencée, et champs vides de la formation 21, à venir.*

## Étudiant

L'étudiant ne voit dans le catalogue que les formations ouvertes. Depuis une
fiche, il demande son inscription. La demande est ensuite en attente jusqu'à la
décision de l'administrateur.

![Fiche d'une formation avec le bouton S'inscrire](captures/etudiant-formation.png)\
*Figure 5 – Fiche d'une formation à venir, avec la demande d'inscription.*

La page « Mes inscriptions » affiche le statut de chaque demande. L'annulation y
est proposée tant que la formation n'a pas commencé et qu'aucune note n'est
saisie. « Mes notes » présente les notes par formation et la moyenne générale.

L'interface s'adapte aux petits écrans : le menu se replie, les blocs passent
sur une colonne et les tableaux larges défilent dans leur cadre.

![Pages Mes notes, menu ouvert, et Tableau de bord sur un écran de 375 pixels de large](captures/etudiant-mobile.png)\
*Figure 6 – Vues de l'étudiant sur mobile : « Mes notes », menu ouvert, et tableau de bord.*

Certaines actions existent dans l'API sans avoir encore d'écran. Elles sont
listées dans les
[écarts entre l'API et l'interface](./02-cahier-des-charges.md#écarts-entre-lapi-et-linterface).
