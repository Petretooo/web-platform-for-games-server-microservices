package com.platform.security.config;

import com.platform.security.service.jwt.JwtAuthEntryPoint;
import com.platform.security.service.jwt.JwtAuthTokenFilter;
import com.platform.security.service.jwt.JwtProvider;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.config.annotation.authentication.configuration.AuthenticationConfiguration;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.web.cors.CorsConfigurationSource;

/**
 * The security wiring of the platform: the JWT filter authenticates requests carrying a platform
 * token, the auth and WebSocket endpoints stay public, and everything else requires an
 * authentication. Migrated from the removed {@code WebSecurityConfigurerAdapter} (Spring Security
 * 5) to the Boot 3 / Security 6 component style: a {@link SecurityFilterChain} bean plus an
 * {@link AuthenticationManager} built from the {@link AuthenticationConfiguration}.
 *
 * <p>The single {@code UserDetailsService} bean (UserDetailsServiceImpl) and the
 * {@link PasswordEncoder} bean below are picked up automatically by Boot's AuthenticationManager
 * auto-configuration, replacing the old AuthenticationManagerBuilder override.
 */
@Configuration
@EnableWebSecurity
@EnableMethodSecurity(prePostEnabled = true)
public class WebSecurityConfig {

  /**
   * The URL patterns every client may reach without authentication: the auth endpoints, the
   * WebSocket handshake paths and the public game rooms. Wire contract: must not change.
   */
  private static final String[] PUBLIC_URL_PATTERNS = {
    "/api/v1/auth/**",
    // Published OpenAPI metadata (API-04): public by design, carries no data or credentials.
    "/v3/api-docs/**",
    "/swagger-ui/**",
    "/swagger-ui.html",
    "/ws/**",
    "/chatroom/**",
    "/hangman/**",
    "/private-message/**",
    "/message/**",
    "/user/**",
    "/private/**"
  };

  /**
   * The entry point answering unauthenticated requests with 401.
   */
  private final JwtAuthEntryPoint unauthorizedHandler;

  /**
   * The provider validating the platform JWTs carried by the requests.
   */
  private final JwtProvider jwtProvider;

  /**
   * The user details service loading the user behind a validated token.
   */
  private final UserDetailsService userDetailsService;

  /**
   * The explicit CORS configuration for the auth surface.
   */
  private final CorsConfigurationSource corsConfigurationSource;

  /**
   * Constructs the security wiring over its collaborators.
   *
   * @param unauthorizedHandler the entry point answering unauthenticated requests
   * @param jwtProvider the provider validating the platform JWTs
   * @param userDetailsService the service loading the user behind a validated token
   * @param corsConfigurationSource the explicit CORS configuration for the auth surface
   */
  public WebSecurityConfig(
      JwtAuthEntryPoint unauthorizedHandler,
      JwtProvider jwtProvider,
      UserDetailsService userDetailsService,
      CorsConfigurationSource corsConfigurationSource) {
    this.unauthorizedHandler = unauthorizedHandler;
    this.jwtProvider = jwtProvider;
    this.userDetailsService = userDetailsService;
    this.corsConfigurationSource = corsConfigurationSource;
  }

  /**
   * Creates the filter authenticating requests carrying a platform JWT.
   *
   * @return the JWT filter registered before the username/password filter
   */
  @Bean
  public JwtAuthTokenFilter authenticationJwtTokenFilter() {

    JwtAuthTokenFilter jwtAuthTokenFilter = new JwtAuthTokenFilter(jwtProvider, userDetailsService);
    return jwtAuthTokenFilter;
  }

  /**
   * Creates the encoder hashing the passwords before they are stored or matched.
   *
   * @return the BCrypt encoder used by the authentication service
   */
  @Bean
  public PasswordEncoder passwordEncoder() {

    // SEC-11: cost 12 (default is 10) for new hashes.
    PasswordEncoder passwordEncoder = new BCryptPasswordEncoder(12);
    return passwordEncoder;
  }

  /**
   * Exposes the authentication manager built from the auto-configured user details service.
   *
   * @param configuration the authentication configuration of the application
   * @return the manager authenticating the login forms
   * @throws Exception when the manager cannot be built
   */
  @Bean
  public AuthenticationManager authenticationManager(AuthenticationConfiguration configuration)
      throws Exception {

    AuthenticationManager authenticationManager = configuration.getAuthenticationManager();
    return authenticationManager;
  }

  /**
   * Builds the filter chain: explicit CORS, CSRF off, the public endpoints open, every other
   * request authenticated, and the JWT filter running before the username/password filter.
   * Stateless (SEC-08): no HttpSession is ever created - the Bearer token is the only credential,
   * matching the gateway and every other service.
   *
   * @param http the security configuration of the application
   * @return the filter chain applied to every request
   * @throws Exception when the chain cannot be built
   */
  @Bean
  public SecurityFilterChain filterChain(HttpSecurity http) throws Exception {

    http.cors(cors -> cors.configurationSource(corsConfigurationSource))
        .csrf(csrf -> csrf.disable())
        .authorizeHttpRequests(auth ->
            auth.requestMatchers(PUBLIC_URL_PATTERNS).permitAll().anyRequest().authenticated())
        .exceptionHandling(ex -> ex.authenticationEntryPoint(unauthorizedHandler))
        .sessionManagement(sm -> sm.sessionCreationPolicy(SessionCreationPolicy.STATELESS));

    JwtAuthTokenFilter jwtAuthTokenFilter = authenticationJwtTokenFilter();
    http.addFilterBefore(jwtAuthTokenFilter, UsernamePasswordAuthenticationFilter.class);

    SecurityFilterChain securityFilterChain = http.build();
    return securityFilterChain;
  }
}
