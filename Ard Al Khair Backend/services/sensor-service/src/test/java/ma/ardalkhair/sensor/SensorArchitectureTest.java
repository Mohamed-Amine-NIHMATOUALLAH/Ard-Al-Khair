package ma.ardalkhair.sensor;

import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.junit.AnalyzeClasses;
import com.tngtech.archunit.junit.ArchTest;
import com.tngtech.archunit.lang.ArchRule;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;

@AnalyzeClasses(packages = "ma.ardalkhair.sensor",
        importOptions = ImportOption.DoNotIncludeTests.class)
class SensorArchitectureTest {

    @ArchTest
    static final ArchRule controllers_ne_touchent_pas_repositories =
            noClasses().that().resideInAPackage("..restcontrollers..")
                    .should().accessClassesThat().resideInAPackage("..repositories..")
                    .because("Les controllers passent par les services");
}
