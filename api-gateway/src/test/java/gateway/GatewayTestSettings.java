package gateway;

/**
 * Boot settings shared by the API-gateway tests: command-line settings handed to the production
 * {@link ApiGatewayApplication#main(String[])} entry point, plus the property-form setting for
 * the Spring test context. Class-level annotations cannot reference constants declared inside the
 * annotated class, so the settings live here instead of inside the test class itself.
 */
public class GatewayTestSettings {

  /**
   * Command-line setting that binds the reactive server to a random free port, keeping the tests
   * clear of the production port 8080 held by the running instance.
   */
  public static final String RANDOM_PORT_SETTING = "--server.port=0";

  /**
   * Command-line setting that keeps the tests out of the running Eureka registry.
   */
  public static final String EUREKA_DISABLED_SETTING = "--eureka.client.enabled=false";

  /**
   * Property form of the Eureka-disabling setting, for the Spring test context.
   */
  public static final String EUREKA_DISABLED_PROPERTY = "eureka.client.enabled=false";

  /**
   * Constructs the settings holder; the class is a constant home and is never instantiated.
   */
  private GatewayTestSettings() {}
}
