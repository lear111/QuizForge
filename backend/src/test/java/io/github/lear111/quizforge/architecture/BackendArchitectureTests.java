package io.github.lear111.quizforge.architecture;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.file.Path;

import com.tngtech.archunit.core.importer.ClassFileImporter;
import io.github.lear111.quizforge.QuizForgeApplication;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestReporter;
import org.springframework.modulith.core.ApplicationModules;

class BackendArchitectureTests {

    @Test
    void verifiesProductionModulesAndLayerDependencies(TestReporter reporter) throws Exception {
        var root = QuizForgeApplication.class.getPackageName();
        var output = Path.of(QuizForgeApplication.class.getProtectionDomain().getCodeSource()
                .getLocation().toURI());
        var classes = new ClassFileImporter().importPath(output);
        assertThat(classes.contain(QuizForgeApplication.class)).isTrue();

        var modules = ApplicationModules.of(root, location -> {
            var uri = location.asURI();
            return "file".equals(uri.getScheme()) && Path.of(uri).startsWith(output);
        });

        ArchitectureRules.verifyProjectArchitecture(root, classes, modules, QuizForgeApplication.class);
        reporter.publishEntry("production business modules", Long.toString(modules.stream().count()));
    }
}
