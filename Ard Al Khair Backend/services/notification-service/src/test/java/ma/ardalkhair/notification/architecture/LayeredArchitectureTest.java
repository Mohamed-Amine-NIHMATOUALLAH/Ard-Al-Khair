package ma.ardalkhair.notification.architecture;

import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.junit.AnalyzeClasses;
import com.tngtech.archunit.junit.ArchTest;
import com.tngtech.archunit.lang.ArchRule;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;

/**
 * Vérifie les dépendances autorisées entre couches (Layered Architecture).
 * ADR-013 : remplacement de l'architecture hexagonale.
 */
@AnalyzeClasses(
        packages = "ma.ardalkhair.notification",
        importOptions = ImportOption.DoNotIncludeTests.class)
class LayeredArchitectureTest {

    /** Les contrôleurs REST n'accèdent pas directement aux repositories JPA. */
    @ArchTest
    static final ArchRule restcontrollers_ne_touchent_pas_repositories =
            noClasses()
                    .that().resideInAPackage("..restcontrollers..")
                    .should().accessClassesThat()
                    .resideInAPackage("..repositories..")
                    .because("Les contrôleurs passent par les services, jamais par les repositories");

    /** Les contrôleurs REST n'accèdent pas directement aux entités JPA. */
    @ArchTest
    static final ArchRule restcontrollers_ne_touchent_pas_entities =
            noClasses()
                    .that().resideInAPackage("..restcontrollers..")
                    .should().accessClassesThat()
                    .resideInAPackage("..entities..")
                    .because("Les contrôleurs manipulent des DTOs, pas des entités JPA");

    /** Le messaging n'accède pas directement aux repositories. */
    @ArchTest
    static final ArchRule consumer_passe_par_service =
            noClasses()
                    .that().resideInAPackage("..messaging.consumer..")
                    .should().accessClassesThat()
                    .resideInAPackage("..repositories..")
                    .because("Le consumer délègue aux services, jamais aux repositories directement");

    /** Le scheduler n'accède pas aux repositories directement. */
    @ArchTest
    static final ArchRule scheduler_passe_par_service =
            noClasses()
                    .that().resideInAPackage("..schedulers..")
                    .should().accessClassesThat()
                    .resideInAPackage("..repositories..")
                    .because("Les schedulers délèguent aux services");
}
