package io.github.lear111.architecturefixtures.layers.sample.application;

import io.github.lear111.architecturefixtures.layers.FixtureAssembly;
import io.github.lear111.architecturefixtures.layers.other.api.ExternalApi;
import io.github.lear111.architecturefixtures.layers.sample.api.ApiTypes;
import io.github.lear111.architecturefixtures.layers.sample.domain.DomainTypes;
import io.github.lear111.architecturefixtures.layers.sample.infrastructure.InfrastructureTypes;
import io.github.lear111.architecturefixtures.layers.sample.web.WebTypes;

public final class ApplicationTypes {
    private ApplicationTypes() {
    }

    public record Allowed(ApiTypes contract, DomainTypes.Entity entity, ExternalApi external) {
    }

    public record UsesInfrastructure(InfrastructureTypes.Mapper mapper) {
    }

    public record UsesWeb(WebTypes.Allowed endpoint) {
    }

    public record UsesRootAssembly(FixtureAssembly assembly) {
    }
}
