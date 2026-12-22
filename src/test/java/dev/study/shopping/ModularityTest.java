package dev.study.shopping;

import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.core.importer.ImportOption;
import org.junit.jupiter.api.Test;
import org.springframework.modulith.core.ApplicationModules;
import org.springframework.modulith.docs.Documenter;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;

/**
 * Architecture tests. They don't start Spring: they are fast and break the build if someone
 * crosses a boundary (a coding agent included).
 */
class ModularityTest {

    private final ApplicationModules modules = ApplicationModules.of(ShoppingAssistantApplication.class);

    private final JavaClasses classes = new ClassFileImporter()
            .withImportOption(ImportOption.Predefined.DO_NOT_INCLUDE_TESTS)
            .importPackages("dev.study.shopping");

    /** Spring Modulith: no cycles between modules and nobody uses another module's internals. */
    @Test
    void modulesRespectTheirBoundaries() {
        modules.verify();
    }

    /** Hexagonal: the domain is plain Java. */
    @Test
    void domainDoesNotDependOnFrameworks() {
        noClasses().that().resideInAPackage("..domain..")
                .should().dependOnClassesThat().resideInAnyPackage(
                        "org.springframework..", "jakarta.persistence..", "io.temporal..")
                .because("the domain must not know Spring, JPA or Temporal")
                .check(classes);
    }

    /** Hexagonal: the application depends on ports, never on adapters. */
    @Test
    void applicationDoesNotDependOnAdapters() {
        noClasses().that().resideInAPackage("..application..")
                .should().dependOnClassesThat().resideInAPackage("..adapter..")
                .because("the application talks to the outside world only through ports")
                .check(classes);
    }

    /** Generates C4/PlantUML diagrams and module canvases in target/spring-modulith-docs. */
    @Test
    void writeModuleDocumentation() {
        new Documenter(modules)
                .writeModulesAsPlantUml()
                .writeIndividualModulesAsPlantUml()
                .writeModuleCanvases();
    }
}
