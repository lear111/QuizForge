package io.github.lear111.quizforge.architecture;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.classes;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;
import static org.assertj.core.api.Assertions.assertThat;

import java.util.Arrays;
import java.util.Map;
import java.util.Set;

import com.tngtech.archunit.base.DescribedPredicate;
import com.tngtech.archunit.core.domain.JavaClass;
import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.lang.ArchCondition;
import com.tngtech.archunit.lang.ArchRule;
import com.tngtech.archunit.lang.ConditionEvents;
import com.tngtech.archunit.lang.SimpleConditionEvent;
import org.springframework.modulith.ApplicationModule;
import org.springframework.modulith.NamedInterface;
import org.springframework.modulith.core.ApplicationModules;

final class ArchitectureRules {

    private static final Map<String, Set<String>> SAME_MODULE_TARGETS = Map.of(
            "api", Set.of("api"),
            "application", Set.of("application", "domain", "api"),
            "domain", Set.of("domain"),
            "infrastructure", Set.of("infrastructure", "application", "domain", "api"),
            "web", Set.of("web", "application", "api"));

    private ArchitectureRules() {
    }

    static void verifyProjectArchitecture(String root, JavaClasses classes, ApplicationModules modules,
            Class<?>... assemblyTypes) {
        classes().should().resideInAPackage(root + "..")
                .as("compiled project types must reside under the application root " + root)
                .check(classes);
        verifyApplicationRoot(root, classes, assemblyTypes);
        moduleRootsContainOnlyPackageInfo(root).check(classes);
        verifyModuleDeclarations(root, classes, modules);
        modules.verify();
        layerDependencies(root).check(classes);
        domainIsFrameworkFree(root).check(classes);
    }

    static void verifyApplicationRoot(String root, JavaClasses classes, Class<?>... assemblyTypes) {
        var allowed = Arrays.stream(assemblyTypes).map(Class::getName).toList();

        assertThat(classes.stream().filter(type -> type.getPackageName().equals(root))
                .filter(type -> !type.getSimpleName().equals("package-info"))
                .map(JavaClass::getName))
                .as("application root contains only explicit startup and assembly types")
                .containsExactlyInAnyOrderElementsOf(allowed);
    }

    static void verifyModuleDeclarations(String root, JavaClasses classes, ApplicationModules modules) {
        var expectedPackages = classes.stream()
                .filter(type -> isBelow(type.getPackageName(), root))
                .map(type -> root + "." + moduleOf(type, root))
                .distinct()
                .toList();

        assertThat(modules.stream().map(module -> module.getBasePackage().getName()))
                .as("every direct module package is verified")
                .containsExactlyInAnyOrderElementsOf(expectedPackages);

        modules.forEach(module -> verifyModuleDeclaration(module, modules));
    }

    static void verifyModuleDeclaration(org.springframework.modulith.core.ApplicationModule module,
            ApplicationModules modules) {
        var modulePackage = module.getBasePackage();
        var name = modulePackage.getName();
        assertThat(module.isOpen()).as("closed module %s", name).isFalse();

        var declaration = modulePackage.getAnnotation(ApplicationModule.class)
                .orElseThrow(() -> new AssertionError("Missing explicit @ApplicationModule on " + name));
        assertThat(declaration.allowedDependencies())
                .as("explicit allowedDependencies on %s", name)
                .doesNotContain(ApplicationModule.OPEN_TOKEN);

        verifyNamedApi(module);

        var preciseTargets = modules.stream()
                .filter(candidate -> !candidate.equals(module))
                .filter(candidate -> candidate.getNamedInterfaces().getByName("api").isPresent())
                .map(candidate -> candidate.getIdentifier() + " :: api")
                .toList();
        assertThat(declaration.allowedDependencies())
                .as("allowedDependencies on %s must target an existing module's named api", name)
                .allSatisfy(target -> assertThat(target.trim().replaceAll("\\s*::\\s*", " :: "))
                        .isIn(preciseTargets));
    }

    private static void verifyNamedApi(org.springframework.modulith.core.ApplicationModule module) {
        var modulePackage = module.getBasePackage();
        var apiPackage = modulePackage.getName() + ".api";

        modulePackage.getDirectSubPackages().stream()
                .filter(candidate -> candidate.getName().equals(apiPackage))
                .findFirst()
                .ifPresent(candidate -> {
                    var annotation = candidate.getAnnotation(NamedInterface.class)
                            .orElseThrow(() -> new AssertionError("Missing @NamedInterface on " + apiPackage));
                    assertThat(annotation.name()).as("named interface on %s", apiPackage).containsExactly("api");
                });

        var exportedInterfaces = module.getNamedInterfaces().stream()
                .filter(org.springframework.modulith.core.NamedInterface::isNamed)
                .toList();
        assertThat(exportedInterfaces).allSatisfy(exported -> {
            assertThat(exported.getName()).as("only the api named interface is permitted").isEqualTo("api");
            assertThat(exported.asJavaClasses()).as("api named interface exposes only types in %s", apiPackage)
                    .allMatch(type -> type.getPackageName().equals(apiPackage)
                            || isBelow(type.getPackageName(), apiPackage));
        });
    }

    static ArchRule moduleRootsContainOnlyPackageInfo(String root) {
        return classes().that(DescribedPredicate.describe("are at a module root", type ->
                        isBelow(type.getPackageName(), root) && layerOf(type, root).isEmpty()))
                .should().haveSimpleName("package-info")
                .as("module roots contain only package-info")
                .allowEmptyShould(true);
    }

    static ArchRule layerDependencies(String root) {
        return classes().that(DescribedPredicate.describe("are inside a module layer", type ->
                        isBelow(type.getPackageName(), root) && !layerOf(type, root).isEmpty()))
                .should(new ArchCondition<JavaClass>("respect ADR-006-01 module layer dependencies") {
                    @Override
                    public void check(JavaClass source, ConditionEvents events) {
                        var sourceLayer = layerOf(source, root);
                        if (!SAME_MODULE_TARGETS.containsKey(sourceLayer)) {
                            events.add(SimpleConditionEvent.violated(source,
                                    "Unknown module layer " + sourceLayer + " in " + source.getName()));
                            return;
                        }

                        for (var dependency : source.getDirectDependenciesFromSelf()) {
                            var target = dependency.getTargetClass();
                            if (!isAllowed(source, target, root)) {
                                events.add(SimpleConditionEvent.violated(dependency,
                                        sourceLayer + " cannot depend on " + target.getName()
                                                + ": " + dependency.getDescription()));
                            }
                        }
                    }
                })
                .allowEmptyShould(true);
    }

    static ArchRule domainIsFrameworkFree(String root) {
        return noClasses().that(DescribedPredicate.describe("are in a domain layer", type ->
                        isBelow(type.getPackageName(), root) && layerOf(type, root).equals("domain")))
                .should().dependOnClassesThat().resideInAnyPackage(
                        "org.springframework..", "jakarta.servlet..", "javax.servlet..",
                        "jakarta.ws.rs..", "javax.ws.rs..", "io.netty..",
                        "jakarta.validation..", "javax.validation..",
                        "jakarta.persistence..", "javax.persistence..", "org.hibernate..",
                        "org.apache.ibatis..", "com.baomidou.mybatisplus..", "org.jooq..",
                        "java.sql..", "javax.sql..", "jakarta.transaction..", "javax.transaction..")
                .as("domain is independent of infrastructure frameworks")
                .allowEmptyShould(true);
    }

    private static boolean isAllowed(JavaClass source, JavaClass target, String root) {
        if (target.getPackageName().equals(root)) {
            return false;
        }
        if (!isBelow(target.getPackageName(), root)) {
            return true;
        }

        var sourceLayer = layerOf(source, root);
        if (!moduleOf(source, root).equals(moduleOf(target, root))) {
            return !sourceLayer.equals("domain") && !sourceLayer.equals("web");
        }

        return SAME_MODULE_TARGETS.get(sourceLayer).contains(layerOf(target, root));
    }

    private static boolean isBelow(String packageName, String basePackage) {
        return packageName.startsWith(basePackage + ".");
    }

    private static String moduleOf(JavaClass type, String root) {
        return type.getPackageName().substring(root.length() + 1).split("\\.", 2)[0];
    }

    private static String layerOf(JavaClass type, String root) {
        var parts = type.getPackageName().substring(root.length() + 1).split("\\.", 3);
        return parts.length == 1 ? "" : parts[1];
    }
}
