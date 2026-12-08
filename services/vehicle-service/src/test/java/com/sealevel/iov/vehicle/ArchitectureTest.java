package com.sealevel.iov.vehicle;

import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.lang.ArchRule;
import org.junit.jupiter.api.Test;
import org.springframework.transaction.annotation.Transactional;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.classes;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.methods;

class ArchitectureTest {

    private final JavaClasses classes = new ClassFileImporter()
            .withImportOption(ImportOption.Predefined.DO_NOT_INCLUDE_TESTS)
            .importPackages("com.sealevel.iov.vehicle");

    @Test
    void apiMustNotDependOnInfrastructure() {
        ArchRule rule = classes()
                .that().resideInAPackage("..vehicle.api..")
                .should().onlyDependOnClassesThat()
                .resideOutsideOfPackage("..vehicle.infra..");
        rule.check(classes);
    }

    @Test
    void domainMustStayFrameless() {
        ArchRule rule = classes()
                .that().resideInAPackage("..vehicle.domain..")
                .should().onlyDependOnClassesThat()
                .resideInAnyPackage("java..", "jakarta.persistence..", "com.sealevel.iov.vehicle.domain..");
        rule.check(classes);
    }

    @Test
    void transactionalMethodsLiveInApplicationLayer() {
        ArchRule rule = methods()
                .that().areAnnotatedWith(Transactional.class)
                .should().beDeclaredInClassesThat().resideInAPackage("..vehicle.application..");
        rule.check(classes);
    }
}
