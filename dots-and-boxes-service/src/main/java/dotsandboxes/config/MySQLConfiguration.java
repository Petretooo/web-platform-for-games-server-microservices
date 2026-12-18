package dotsandboxes.config;

import javax.sql.DataSource;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.jdbc.datasource.DriverManagerDataSource;

/**
 * The MySQL wiring of the service: the game rooms, games, boxes and edges live in the MySQL
 * datasource built here from the {@code spring.datasource.mysql.*} properties.
 */
@Configuration
public class MySQLConfiguration {

  /**
   * The JDBC class name of the MySQL driver.
   */
  private static final String MYSQL_DRIVER_CLASS_NAME = "com.mysql.cj.jdbc.Driver";

  /**
   * The JDBC url of the dots-and-boxes database.
   */
  @Value("${spring.datasource.mysql.url}")
  private String url;

  /**
   * The user the database is accessed with.
   */
  @Value("${spring.datasource.mysql.username}")
  private String username;

  /**
   * The password the database is accessed with.
   */
  @Value("${spring.datasource.mysql.password}")
  private String password;

  /**
   * Builds the driver-managed datasource of the service.
   *
   * @return the datasource every repository runs against
   */
  @Bean
  public DataSource dataSource() {

    DriverManagerDataSource dataSource = new DriverManagerDataSource();
    dataSource.setDriverClassName(MYSQL_DRIVER_CLASS_NAME);
    dataSource.setUrl(url);
    dataSource.setUsername(username);
    dataSource.setPassword(password);
    return dataSource;
  }
}
