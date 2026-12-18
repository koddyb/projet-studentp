# Sécurité des entrées et des réponses

## Requêtes et MongoDB

Les contrôleurs désérialisent les corps JSON dans des DTO typés. Les propriétés
inconnues sont refusées : un objet contenant un opérateur MongoDB à la place
d'une valeur attendue ne devient donc pas un opérateur de requête. Les filtres
MongoDB sont construits côté serveur avec des champs fixes ; les valeurs sont
passées séparément aux critères. Les tris utilisent des listes de champs
autorisés et les recherches textuelles échappent les métacaractères des
expressions régulières.

`InputSanitizer` refuse les noms de paramètres de requête contenant `$` ou `.`,
qui pourraient représenter des opérateurs ou chemins de champs MongoDB. Les
identifiants sont ensuite validés comme ObjectId et les champs métier sont
validés par les DTO et les services. Le rejet des clés d'opérateur complète ces
contrôles ; il ne remplace ni les droits d'accès ni les règles métier.

## Échappement HTML et validation

L'équivalent de `htmlspecialchars` est assuré dans l'interface par l'échappement
contextuel de React : les chaînes interpolées dans le JSX sont rendues comme du
texte, pas comme du HTML. Ne pas utiliser `dangerouslySetInnerHTML` pour des
données utilisateur. La validation vérifie la forme et les règles métier des
valeurs côté client pour l'expérience utilisateur et côté serveur comme
frontière de confiance.

Ne pas encoder les entrées en HTML avant de les stocker : l'encodage dépend du
contexte de sortie et peut altérer les données. Pour MongoDB, utiliser les DTO
typés et critères de requête ; pour l'affichage, laisser React échapper les
chaînes.

## Transport et en-têtes

Le backend accepte les requêtes cross-origin uniquement depuis `FRONTEND_ORIGIN`
(défaut local : `http://localhost:3000`). Cette origine unique est configurée
avec `allowCredentials` afin que le navigateur transmette le cookie de session ;
les origines génériques (`*`) sont interdites. En production, définir
`FRONTEND_ORIGIN` sur l'origine HTTPS exacte du frontend.

La réponse de l'API inclut les en-têtes de protection contre l'intégration en
iframe, l'exécution de contenu non autorisé, le renvoi du référent et l'accès
inutile aux fonctions du navigateur. HSTS est envoyé sur les connexions HTTPS.
Les écritures restent protégées par le jeton CSRF et le cookie JWT demeure
`HttpOnly`.
