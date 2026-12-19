package fr.iris.formation.stats;

import java.util.List;
import java.util.stream.Stream;

import org.bson.Document;
import org.bson.types.ObjectId;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.aggregation.Aggregation;
import org.springframework.data.mongodb.core.aggregation.AggregationOperation;
import org.springframework.data.mongodb.core.aggregation.AggregationOptions;
import org.springframework.data.mongodb.core.query.Collation;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.stereotype.Service;

/**
 * Statistiques du tableau de bord. Tous les calculs sont faits par MongoDB ; Java ne fait que lire le résultat.
 * Les inscriptions et les notes ne comptent que pour les inscriptions CONFIRMEE (RG-29).
 */
@Service
public class StatsService {

    /** Ordre alphabétique français : « Électricité » est classé avec les E, et non après le Z. */
    private static final AggregationOptions ORDRE_FRANCAIS = AggregationOptions.builder()
            .collation(Collation.of("fr")).build();

    /** Joint à chaque formation ses inscriptions confirmées (tableau vide s'il n'y en a pas). */
    private static final String JOINDRE_CONFIRMEES = """
            { $lookup: {
                from: "inscriptions",
                localField: "_id",
                foreignField: "formationId",
                pipeline: [{ $match: { statut: "CONFIRMEE" } }],
                as: "confirmees"
            } }""";

    private final MongoTemplate mongo;

    public StatsService(MongoTemplate mongo) {
        this.mongo = mongo;
    }

    /**
     * Totaux : un pipeline de comptage ($count) par collection. Pour les inscriptions, $match ne garde d'abord que
     * les confirmées (RG-29).
     */
    public Totaux totaux() {
        return new Totaux(
                total("etudiants", "{ $count: 'total' }"),
                total("formateurs", "{ $count: 'total' }"),
                total("formations", "{ $count: 'total' }"),
                total("inscriptions", "{ $match: { statut: 'CONFIRMEE' } }", "{ $count: 'total' }"));
    }

    /**
     * Inscriptions par formation : part des formations et joint leurs inscriptions confirmées ($lookup), puis les
     * compte. Choix : une formation sans inscription confirmée apparaît avec 0.
     */
    public List<InscriptionsParFormation> inscriptionsParFormation() {
        return list("formations", InscriptionsParFormation.class,
                JOINDRE_CONFIRMEES,
                "{ $project: { _id: 0, formationId: '$_id', titre: 1, nombre: { $size: '$confirmees' } } }",
                "{ $sort: { nombre: -1, titre: 1, formationId: 1 } }");
    }

    /** Formations par catégorie : regroupe les formations par catégorie et les compte ($group), puis trie. */
    public List<FormationsParCategorie> formationsParCategorie() {
        return list("formations", FormationsParCategorie.class,
                "{ $group: { _id: '$categorie', nombre: { $sum: 1 } } }",
                "{ $project: { _id: 0, categorie: '$_id', nombre: 1 } }",
                "{ $sort: { nombre: -1, categorie: 1 } }");
    }

    /**
     * Prix moyen : moyenne ($avg) des prix. Choix : toutes les formations comptent, quel que soit leur statut, et
     * le résultat est arrondi à 2 décimales.
     */
    public PrixMoyen prixMoyen() {
        PrixMoyen prix = first("formations", PrixMoyen.class,
                "{ $group: { _id: null, prixMoyen: { $avg: '$prix' } } }",
                "{ $project: { _id: 0, prixMoyen: " + arrondi("'$prixMoyen'") + " } }");
        return prix == null ? new PrixMoyen(null) : prix;
    }

    /**
     * Moyenne générale (RG-23) : garde les inscriptions confirmées et notées ($match), calcule la moyenne simple
     * des notes ($group), puis l'arrondit à 2 décimales.
     */
    public MoyenneGenerale moyenneGenerale() {
        MoyenneGenerale moyenne = first("inscriptions", MoyenneGenerale.class,
                "{ $match: { statut: 'CONFIRMEE', note: { $ne: null } } }",
                "{ $group: { _id: null, moyenne: { $avg: '$note' } } }",
                "{ $project: { _id: 0, moyenne: " + arrondi("'$moyenne'") + " } }");
        return moyenne == null ? new MoyenneGenerale(null) : moyenne;
    }

    /**
     * Top 5 des formations (RG-25) : compte les inscriptions confirmées par formation ($match, $group), récupère le
     * titre ($lookup, $unwind), trie par nombre puis par titre et garde 5 lignes ($limit). Choix : le pipeline part
     * des inscriptions, donc une formation sans inscription confirmée n'est jamais classée.
     */
    public List<InscriptionsParFormation> topFormations() {
        return list("inscriptions", InscriptionsParFormation.class,
                "{ $match: { statut: 'CONFIRMEE' } }",
                "{ $group: { _id: '$formationId', nombre: { $sum: 1 } } }",
                "{ $lookup: { from: 'formations', localField: '_id', foreignField: '_id', as: 'formation' } }",
                "{ $unwind: '$formation' }",
                "{ $sort: { nombre: -1, 'formation.titre': 1, _id: 1 } }",
                "{ $limit: 5 }",
                "{ $project: { _id: 0, formationId: '$_id', titre: '$formation.titre', nombre: 1 } }");
    }

    /**
     * Top 5 des étudiants (RG-24) : calcule la moyenne et le nombre de notes de chaque étudiant ($match, $group),
     * écarte ceux qui ont moins de 2 notes ($match), récupère leur nom ($lookup, $unwind), puis trie par moyenne,
     * nombre de notes et nom. Choix : le classement utilise la moyenne arrondie, celle qui est affichée, pour que
     * deux moyennes identiques à l'écran soient bien départagées par le nombre de notes.
     */
    public List<TopEtudiant> topEtudiants() {
        return list("inscriptions", TopEtudiant.class,
                "{ $match: { statut: 'CONFIRMEE', note: { $ne: null } } }",
                "{ $group: { _id: '$etudiantId', moyenne: { $avg: '$note' }, nombreNotes: { $sum: 1 } } }",
                "{ $match: { nombreNotes: { $gte: 2 } } }",
                "{ $project: { nombreNotes: 1, moyenne: " + arrondi("'$moyenne'") + " } }",
                "{ $lookup: { from: 'etudiants', localField: '_id', foreignField: '_id', as: 'etudiant' } }",
                "{ $unwind: '$etudiant' }",
                "{ $sort: { moyenne: -1, nombreNotes: -1, 'etudiant.nom': 1, 'etudiant.prenom': 1, _id: 1 } }",
                "{ $limit: 5 }",
                """
                { $project: {
                    _id: 0,
                    etudiantId: '$_id',
                    nom: '$etudiant.nom',
                    prenom: '$etudiant.prenom',
                    moyenne: 1,
                    nombreNotes: 1
                } }""");
    }

    /**
     * Formations d'un formateur : ne garde que ses formations ($match, en premier), joint leurs inscriptions
     * confirmées ($lookup), puis donne leur nombre et la moyenne de leurs notes (null sans note).
     */
    public List<StatistiquesFormation> mesFormations(ObjectId formateurId) {
        return run("formations", StatistiquesFormation.class, List.of(
                Aggregation.match(Criteria.where("formateurId").is(formateurId)),
                Aggregation.stage(JOINDRE_CONFIRMEES),
                Aggregation.stage("""
                        { $project: {
                            _id: 0,
                            formationId: '$_id',
                            titre: 1,
                            inscriptionsConfirmees: { $size: '$confirmees' },
                            moyenne: %s
                        } }""".formatted(arrondi("{ $avg: '$confirmees.note' }"))),
                Aggregation.stage("{ $sort: { titre: 1, formationId: 1 } }")));
    }

    /**
     * Arrondi à 2 décimales au demi supérieur : 14,125 donne 14,13. Choix : $round n'est pas utilisé car il arrondit
     * au chiffre pair le plus proche et donnerait 14,12. Une valeur null reste null.
     */
    private static String arrondi(String expression) {
        return "{ $divide: [{ $floor: { $add: [{ $multiply: [" + expression + ", 100] }, 0.5] } }, 100] }";
    }

    /** $count ne renvoie aucun document quand il n'y a rien à compter : le total vaut alors 0. */
    private long total(String collection, String... stages) {
        Document result = first(collection, Document.class, stages);
        return result == null ? 0 : result.get("total", Number.class).longValue();
    }

    private <T> T first(String collection, Class<T> type, String... stages) {
        return list(collection, type, stages).stream().findFirst().orElse(null);
    }

    private <T> List<T> list(String collection, Class<T> type, String... stages) {
        return run(collection, type, Stream.of(stages).map(Aggregation::stage).toList());
    }

    private <T> List<T> run(String collection, Class<T> type, List<AggregationOperation> stages) {
        return mongo.aggregate(Aggregation.newAggregation(stages).withOptions(ORDRE_FRANCAIS), collection, type)
                .getMappedResults();
    }
}
