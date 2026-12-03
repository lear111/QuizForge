package io.github.lear111.architecturefixtures.layers.sample.infrastructure;

import io.github.lear111.architecturefixtures.layers.sample.application.ApplicationTypes;
import io.github.lear111.architecturefixtures.layers.sample.domain.DomainTypes;
import io.github.lear111.architecturefixtures.layers.sample.web.WebTypes;

public final class InfrastructureTypes {
    private InfrastructureTypes() {
    }

    public interface Mapper {
        DomainTypes.Entity toEntity(int id);
    }

    public record Allowed(DomainTypes.Repository repository, ApplicationTypes.Allowed useCase) {
    }

    public record UsesWeb(WebTypes.Allowed endpoint) {
    }
}
