package platform.common.security;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;

/**
 * P2: auto-registers the shared {@link JwtHandshakeInterceptor} in every
 * service that declares a platform.app.jwtSecret (all four STOMP services do),
 * so no per-service @Component scanning or duplicated config classes are
 * needed. Registered via META-INF/spring/...AutoConfiguration.imports.
 */
@AutoConfiguration
@ConditionalOnProperty(name = "platform.app.jwtSecret")
public class JwtHandshakeAutoConfiguration {

	@Bean
	public JwtHandshakeInterceptor jwtHandshakeInterceptor(
			@Value("${platform.app.jwtSecret}") String jwtSecret) {
		return new JwtHandshakeInterceptor(jwtSecret);
	}
}