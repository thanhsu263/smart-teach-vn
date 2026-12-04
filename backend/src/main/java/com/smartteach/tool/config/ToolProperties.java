package com.smartteach.tool.config;

import java.util.List;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * @param embedHosts hosts an admin may show inside an iframe, e.g. {@code docs.google.com}. An
 *                   iframe runs the other site's page inside ours, so only well-known sites are allowed.
 */
@ConfigurationProperties("app.tools")
public record ToolProperties(List<String> embedHosts) {

    public ToolProperties {
        embedHosts = embedHosts == null ? List.of() : List.copyOf(embedHosts);
    }
}
