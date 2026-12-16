package security.config;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.config.annotation.authentication.configuration.AuthenticationConfiguration;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;

import security.service.jwt.JwtAuthEntryPoint;
import security.service.jwt.JwtAuthTokenFilter;

/**
 * P3: migrated from the removed {@code WebSecurityConfigurerAdapter} (Spring
 * Security 5) to the Boot 3 / Security 6 component style: a
 * {@link SecurityFilterChain} bean plus an {@link AuthenticationManager}
 * built from the {@link AuthenticationConfiguration}.
 *
 * The single {@code UserDetailsService} bean (UserDetailsServiceImpl) and the
 * {@link PasswordEncoder} bean below are picked up automatically by Boot's
 * AuthenticationManager auto-configuration, replacing the old
 * AuthenticationManagerBuilder override.
 */
@Configuration
@EnableWebSecurity
@EnableMethodSecurity(prePostEnabled = true)
public class WebSecurityConfig {

	@Autowired
	private JwtAuthEntryPoint unauthorizedHandler;

	@Autowired
	private SessionSecurityContextRepository securityContextRepository;

	@Bean
	public JwtAuthTokenFilter authenticationJwtTokenFilter() {
		return new JwtAuthTokenFilter();
	}

	@Bean
	public PasswordEncoder passwordEncoder() {
		return new BCryptPasswordEncoder();
	}

	@Bean
	public AuthenticationManager authenticationManager(AuthenticationConfiguration configuration) throws Exception {
		return configuration.getAuthenticationManager();
	}

	@Bean
	public SecurityFilterChain filterChain(HttpSecurity http) throws Exception {
		http.cors(cors -> { })
				.csrf(csrf -> csrf.disable())
				.authorizeHttpRequests(auth -> auth
						.requestMatchers("/api/auth/**", "/ws/**", "/chatroom/**", "/hangman/**",
								"/private-message/**", "/message/**", "/user/**", "/private/**")
						.permitAll()
						.anyRequest().authenticated())
				.exceptionHandling(ex -> ex.authenticationEntryPoint(unauthorizedHandler))
				.securityContext(sc -> sc.securityContextRepository(securityContextRepository));

		http.addFilterBefore(authenticationJwtTokenFilter(), UsernamePasswordAuthenticationFilter.class);

		return http.build();
	}
}