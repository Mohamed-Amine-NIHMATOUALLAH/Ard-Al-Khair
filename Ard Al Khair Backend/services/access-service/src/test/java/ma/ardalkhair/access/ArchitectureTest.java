package ma.ardalkhair.access;

import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.junit.AnalyzeClasses;
import com.tngtech.archunit.junit.ArchTest;
import com.tngtech.archunit.lang.ArchRule;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;
import static com.tngtech.archunit.library.dependencies.SlicesRuleDefinition.slices;

@AnalyzeClasses(packages = "ma.ardalkhair.access", importOptions = ImportOption.DoNotIncludeTests.class)
class ArchitectureTest {

    @ArchTest
    static final ArchRule domainIsIndependent = noClasses().that().resideInAPackage("..domain..")
            .should().dependOnClassesThat().resideInAnyPackage("org.springframework..", "jakarta.persistence..",
                    "..application..", "..infrastructure..", "..presentation..").allowEmptyShould(true);

    @ArchTest
    static final ArchRule applicationIsIndependent = noClasses().that().resideInAPackage("..application..")
            .should().dependOnClassesThat().resideInAnyPackage("..infrastructure..", "..presentation..")
            .allowEmptyShould(true);

    @ArchTest
    static final ArchRule presentationUsesInboundPorts = noClasses().that().resideInAPackage("..presentation..")
            .should().dependOnClassesThat().resideInAnyPackage("..infrastructure..", "..application.port.out..",
                    "..application.usecase..", "..application.service..").allowEmptyShould(true);

    @ArchTest
    static final ArchRule infrastructureDoesNotDependOnPresentation = noClasses()
            .that().resideInAPackage("..infrastructure..").should().dependOnClassesThat()
            .resideInAPackage("..presentation..");

    @ArchTest
    static final ArchRule layersHaveNoCycles = slices().matching("ma.ardalkhair.access.(*)..")
            .should().beFreeOfCycles();
}
