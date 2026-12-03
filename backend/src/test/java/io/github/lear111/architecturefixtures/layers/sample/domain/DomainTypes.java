package io.github.lear111.architecturefixtures.layers.sample.domain;

import java.sql.Connection;

import io.github.lear111.architecturefixtures.layers.other.api.ExternalApi;
import io.github.lear111.architecturefixtures.layers.sample.api.ApiTypes;
import io.github.lear111.architecturefixtures.layers.sample.application.ApplicationTypes;
import io.github.lear111.architecturefixtures.layers.sample.infrastructure.InfrastructureTypes;
import io.github.lear111.architecturefixtures.layers.sample.web.WebTypes;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.context.ApplicationContext;

public final class DomainTypes {
    private DomainTypes() {
    }

    public record Entity(int id) {
    }

    public interface Repository {
        Entity find(int id);
    }

    public record UsesApi(ApiTypes contract) {
    }

    public record UsesApplication(ApplicationTypes.Allowed useCase) {
    }

    public record UsesInfrastructure(InfrastructureTypes.Mapper mapper) {
    }

    public record UsesWeb(WebTypes.Allowed endpoint) {
    }

    public record UsesOtherModule(ExternalApi external) {
    }

    public record UsesSpring(ApplicationContext context) {
    }

    public record UsesServlet(HttpServletRequest request) {
    }

    public record UsesSql(Connection connection) {
    }
}
