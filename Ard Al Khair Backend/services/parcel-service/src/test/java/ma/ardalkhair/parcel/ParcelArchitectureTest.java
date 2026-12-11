package ma.ardalkhair.parcel;

import com.tngtech.archunit.junit.AnalyzeClasses;
import com.tngtech.archunit.junit.ArchTest;
import com.tngtech.archunit.lang.ArchRule;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;

/** Règles ArchUnit pour la layered architecture (ADR-013). */
@AnalyzeClasses(packages = "ma.ardalkhair.parcel",
        importOptions = com.tngtech.archunit.core.importer.ImportOption.DoNotIncludeTests.class)
class ParcelArchitectureTest {

    @ArchTest
    static final ArchRule controllers_ne_touchent_pas_repositories =
            noClasses().that().resideInAPackage("..restcontrollers..")
                    .should().accessClassesThat().resideInAPackage("..repositories..")
                    .because("Les controllers passent par les services");

    @ArchTest
    static final ArchRule controllers_ne_touchent_pas_entities =
            noClasses().that().resideInAPackage("..restcontrollers..")
                    .should().accessClassesThat().resideInAPackage("..entities..")
                    .because("Les controllers utilisent uniquement les services");
}
