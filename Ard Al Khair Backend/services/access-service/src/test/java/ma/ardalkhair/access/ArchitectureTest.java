package ma.ardalkhair.access;

import jakarta.persistence.Entity;
import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.junit.AnalyzeClasses;
import com.tngtech.archunit.junit.ArchTest;
import com.tngtech.archunit.lang.ArchRule;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;
import static com.tngtech.archunit.library.dependencies.SlicesRuleDefinition.slices;

@AnalyzeClasses(packages = "ma.ardalkhair.access", importOptions = ImportOption.DoNotIncludeTests.class)
class ArchitectureTest {

    @ArchTest
    static final ArchRule domainIsIndependent = noClasses().that().resideInAPackage("..entities..").and()
            .areNotAnnotatedWith(Entity.class)
            .should().dependOnClassesThat().resideInAnyPackage("org.springframework..", "jakarta.persistence..",
                    "..services..", "..repositories..", "..clients..", "..restcontrollers..").allowEmptyShould(true);

    @ArchTest
    static final ArchRule applicationIsIndependent = noClasses().that().resideInAPackage("..services..")
            .should().dependOnClassesThat().resideInAnyPackage("..restcontrollers..", "..config..")
            .allowEmptyShould(true);

    @ArchTest
    static final ArchRule presentationUsesInboundPorts = noClasses().that().resideInAPackage("..restcontrollers..")
            .should().dependOnClassesThat().resideInAnyPackage("..repositories..", "..clients..", "..schedulers..")
            .allowEmptyShould(true);

    @ArchTest
    static final ArchRule infrastructureDoesNotDependOnPresentation = noClasses()
            .that().resideInAnyPackage("..repositories..", "..clients..", "..schedulers..")
            .should().dependOnClassesThat().resideInAPackage("..restcontrollers..").allowEmptyShould(true);

    @ArchTest
    static final ArchRule exposedLayersHaveNoCycles = slices()
            .matching("ma.ardalkhair.access.(entities|restcontrollers|config|exceptions)..")
            .should().beFreeOfCycles().allowEmptyShould(true);
}
