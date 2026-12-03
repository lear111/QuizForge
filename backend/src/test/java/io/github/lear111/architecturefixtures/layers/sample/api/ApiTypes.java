package io.github.lear111.architecturefixtures.layers.sample.api;

import java.util.List;

import io.github.lear111.architecturefixtures.layers.sample.domain.DomainTypes;

public interface ApiTypes {
    interface LeaksDomain {
        List<DomainTypes.Entity> entities();
    }
}
