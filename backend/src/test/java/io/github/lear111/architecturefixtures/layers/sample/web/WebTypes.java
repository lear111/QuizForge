package io.github.lear111.architecturefixtures.layers.sample.web;

import io.github.lear111.architecturefixtures.layers.other.api.ExternalApi;
import io.github.lear111.architecturefixtures.layers.sample.api.ApiTypes;
import io.github.lear111.architecturefixtures.layers.sample.application.ApplicationTypes;
import io.github.lear111.architecturefixtures.layers.sample.domain.DomainTypes;
import io.github.lear111.architecturefixtures.layers.sample.infrastructure.InfrastructureTypes;

public final class WebTypes {
    private WebTypes() {
    }

    public record Allowed(ApplicationTypes.Allowed useCase, ApiTypes contract) {
    }

    public record UsesDomain(DomainTypes.Entity entity) {
    }

    public record UsesRepository(DomainTypes.Repository repository) {
    }

    public record UsesMapper(InfrastructureTypes.Mapper mapper) {
    }

    public record UsesOtherModule(ExternalApi external) {
    }
}
