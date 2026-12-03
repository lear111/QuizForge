package io.github.lear111.architecturefixtures.layers;

import io.github.lear111.architecturefixtures.layers.sample.domain.DomainTypes;
import io.github.lear111.architecturefixtures.layers.sample.infrastructure.InfrastructureTypes;

public record FixtureAssembly(DomainTypes.Repository repository, InfrastructureTypes.Mapper mapper) {
}
