package io.github.lear111.quizforge.architecture;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.junit.jupiter.params.provider.Arguments.arguments;

import java.sql.Connection;
import java.util.stream.Stream;

import com.tngtech.archunit.core.domain.JavaModifier;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import io.github.lear111.architecturefixtures.boundaries.outside.OutsideProjectType;
import io.github.lear111.architecturefixtures.layers.FixtureAssembly;
import io.github.lear111.architecturefixtures.layers.UnapprovedRootType;
import io.github.lear111.architecturefixtures.layers.other.api.ExternalApi;
import io.github.lear111.architecturefixtures.layers.sample.PublicRootType;
import io.github.lear111.architecturefixtures.layers.sample.api.ApiTypes;
import io.github.lear111.architecturefixtures.layers.sample.application.ApplicationTypes;
import io.github.lear111.architecturefixtures.layers.sample.domain.DomainTypes;
import io.github.lear111.architecturefixtures.layers.sample.infrastructure.InfrastructureTypes;
import io.github.lear111.architecturefixtures.layers.sample.services.UnclassifiedType;
import io.github.lear111.architecturefixtures.layers.sample.web.WebTypes;
import io.github.lear111.quizforge.QuizForgeApplication;
import jakarta.servlet.http.HttpServletRequest;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.context.ApplicationContext;
import org.springframework.modulith.core.ApplicationModules;
import org.springframework.modulith.core.Violations;

class ArchitectureRuleFixtureTests {

    private static final String MODULE_FIXTURES = "io.github.lear111.architecturefixtures.modules.";
    private static final String LAYER_FIXTURES = "io.github.lear111.architecturefixtures.layers";

    private static ApplicationModules fixtureModules(String root) {
        // Modulith excludes test output by default. Only the isolated fixture namespace is selected here.
        return ApplicationModules.of(root, location -> true);
    }

    @Test
    void rejectsCompiledProjectTypeOutsideApplicationRoot() {
        var root = QuizForgeApplication.class.getPackageName();
        var classes = new ClassFileImporter().importClasses(QuizForgeApplication.class, OutsideProjectType.class);
        var modules = ApplicationModules.of(root);

        assertThatThrownBy(() -> ArchitectureRules.verifyProjectArchitecture(
                root, classes, modules, QuizForgeApplication.class))
                .isInstanceOf(AssertionError.class)
                .hasMessageContaining("compiled project types must reside under the application root")
                .hasMessageContaining(OutsideProjectType.class.getName());
    }

    @Test
    void rejectsPackagePrivateBusinessTypeAtModuleRoot() {
        var root = "io.github.lear111.architecturefixtures.boundaries.moduleroot";
        var classes = new ClassFileImporter().importPackages(root);
        var businessType = root + ".catalog.RootBusinessType";
        var modules = fixtureModules(root);

        assertThat(classes.get(businessType).getModifiers()).doesNotContain(JavaModifier.PUBLIC);
        assertThat(modules.stream()).hasSize(1);
        assertThatThrownBy(() -> ArchitectureRules.verifyProjectArchitecture(root, classes, modules))
                .isInstanceOf(AssertionError.class)
                .hasMessageContaining("module roots contain only package-info")
                .hasMessageContaining(businessType);
    }

    @Test
    void allowsExplicitDependencyOnNamedApi() {
        var root = MODULE_FIXTURES + "valid";
        var classes = new ClassFileImporter().importPackages(root);
        var modules = fixtureModules(root);

        assertThat(modules.stream()).hasSize(2);
        ArchitectureRules.verifyProjectArchitecture(root, classes, modules);
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("invalidModuleDependencies")
    void rejectsInvalidCrossModuleDependency(String scenario, String reason, String detail) {
        var root = MODULE_FIXTURES + scenario;
        var classes = new ClassFileImporter().importPackages(root);
        var modules = fixtureModules(root);

        assertThat(modules.stream()).hasSize(2);
        ArchitectureRules.verifyModuleDeclarations(root, classes, modules);
        assertThatThrownBy(modules::verify)
                .isInstanceOf(Violations.class)
                .hasMessageContaining(reason)
                .hasMessageContaining(detail);
    }

    static Stream<Arguments> invalidModuleDependencies() {
        return Stream.of(
                arguments("internal", "non-exposed type", "CatalogInternal"),
                arguments("unlisted", "Allowed targets:", "catalog :: api"),
                arguments("cycle", "Cycle detected:", "catalog"));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("invalidDeclarations")
    void rejectsInvalidModuleDeclaration(String name, String reason) {
        var modules = fixtureModules(MODULE_FIXTURES + "metadata");
        var module = modules.stream()
                .filter(candidate -> candidate.getIdentifier().toString().equals(name))
                .findFirst().orElseThrow();

        assertThatThrownBy(() -> ArchitectureRules.verifyModuleDeclaration(module, modules))
                .isInstanceOf(AssertionError.class)
                .hasMessageContaining(reason);
    }

    static Stream<Arguments> invalidDeclarations() {
        return Stream.of(
                arguments("implicit", "Missing explicit @ApplicationModule"),
                arguments("open", "closed module"),
                arguments("defaultallowed", "explicit allowedDependencies"),
                arguments("unnamed", "Missing @NamedInterface"),
                arguments("broad", "must target an existing module's named api"),
                arguments("leaky", "api named interface exposes only types"));
    }

    @Test
    void allowsDeclaredLayerEdgesAndApplicationRootAssembly() {
        var classes = new ClassFileImporter().importClasses(
                FixtureAssembly.class, ApiTypes.class, ApplicationTypes.Allowed.class, DomainTypes.Entity.class,
                DomainTypes.Repository.class, InfrastructureTypes.Mapper.class, InfrastructureTypes.Allowed.class,
                WebTypes.Allowed.class, ExternalApi.class);

        assertThat(classes.contain(WebTypes.Allowed.class)).isTrue();
        ArchitectureRules.verifyApplicationRoot(LAYER_FIXTURES, classes, FixtureAssembly.class);
        ArchitectureRules.layerDependencies(LAYER_FIXTURES).check(classes);
        ArchitectureRules.domainIsFrameworkFree(LAYER_FIXTURES).check(classes);
        ArchitectureRules.moduleRootsContainOnlyPackageInfo(LAYER_FIXTURES).check(classes);
    }

    @Test
    void rejectsUnapprovedTypeAtApplicationRoot() {
        var classes = new ClassFileImporter().importClasses(FixtureAssembly.class, UnapprovedRootType.class);

        assertThatThrownBy(() -> ArchitectureRules.verifyApplicationRoot(LAYER_FIXTURES, classes, FixtureAssembly.class))
                .isInstanceOf(AssertionError.class)
                .hasMessageContaining("application root contains only explicit startup and assembly types")
                .hasMessageContaining("UnapprovedRootType");
    }

    @Test
    void rejectsPublicModuleRootType() {
        var classes = new ClassFileImporter().importClasses(PublicRootType.class);

        assertThatThrownBy(() -> ArchitectureRules.moduleRootsContainOnlyPackageInfo(LAYER_FIXTURES).check(classes))
                .isInstanceOf(AssertionError.class)
                .hasMessageContaining("module roots contain only package-info")
                .hasMessageContaining("PublicRootType");
    }

    @Test
    void rejectsUnclassifiedLayer() {
        var classes = new ClassFileImporter().importClasses(UnclassifiedType.class);

        assertThatThrownBy(() -> ArchitectureRules.layerDependencies(LAYER_FIXTURES).check(classes))
                .isInstanceOf(AssertionError.class)
                .hasMessageContaining("Unknown module layer services");
    }

    @ParameterizedTest(name = "{0}: {1} → {2}")
    @MethodSource("invalidLayerDependencies")
    void rejectsForbiddenLayerDependency(String layer, Class<?> source, Class<?> target) {
        var classes = new ClassFileImporter().importClasses(source, target);
        var message = layer + " cannot depend on " + target.getName();

        assertThatThrownBy(() -> ArchitectureRules.layerDependencies(LAYER_FIXTURES).check(classes))
                .isInstanceOf(AssertionError.class)
                .hasMessageContaining(message)
                .hasMessageContaining(source.getSimpleName());
    }

    static Stream<Arguments> invalidLayerDependencies() {
        return Stream.of(
                arguments("api", ApiTypes.LeaksDomain.class, DomainTypes.Entity.class),
                arguments("application", ApplicationTypes.UsesInfrastructure.class, InfrastructureTypes.Mapper.class),
                arguments("application", ApplicationTypes.UsesWeb.class, WebTypes.Allowed.class),
                arguments("application", ApplicationTypes.UsesRootAssembly.class, FixtureAssembly.class),
                arguments("domain", DomainTypes.UsesApi.class, ApiTypes.class),
                arguments("domain", DomainTypes.UsesApplication.class, ApplicationTypes.Allowed.class),
                arguments("domain", DomainTypes.UsesInfrastructure.class, InfrastructureTypes.Mapper.class),
                arguments("domain", DomainTypes.UsesWeb.class, WebTypes.Allowed.class),
                arguments("domain", DomainTypes.UsesOtherModule.class, ExternalApi.class),
                arguments("infrastructure", InfrastructureTypes.UsesWeb.class, WebTypes.Allowed.class),
                arguments("web", WebTypes.UsesDomain.class, DomainTypes.Entity.class),
                arguments("web", WebTypes.UsesRepository.class, DomainTypes.Repository.class),
                arguments("web", WebTypes.UsesMapper.class, InfrastructureTypes.Mapper.class),
                arguments("web", WebTypes.UsesOtherModule.class, ExternalApi.class));
    }

    @ParameterizedTest(name = "{0} → {1}")
    @MethodSource("frameworkDependencies")
    void rejectsFrameworkTypesInDomain(Class<?> source, Class<?> target) {
        var classes = new ClassFileImporter().importClasses(source);

        assertThatThrownBy(() -> ArchitectureRules.domainIsFrameworkFree(LAYER_FIXTURES).check(classes))
                .isInstanceOf(AssertionError.class)
                .hasMessageContaining("domain is independent of infrastructure frameworks")
                .hasMessageContaining(source.getSimpleName())
                .hasMessageContaining(target.getName());
    }

    static Stream<Arguments> frameworkDependencies() {
        return Stream.of(
                arguments(DomainTypes.UsesSpring.class, ApplicationContext.class),
                arguments(DomainTypes.UsesServlet.class, HttpServletRequest.class),
                arguments(DomainTypes.UsesSql.class, Connection.class));
    }
}
