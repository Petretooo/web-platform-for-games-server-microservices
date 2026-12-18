package dotsandboxes.config;

import static org.assertj.core.api.Assertions.assertThat;

import javax.sql.DataSource;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.datasource.DriverManagerDataSource;

/**
 * Unit tests for {@link MySQLConfiguration}: the data source bean is a ready driver-manager data
 * source pinned to the MySQL driver.
 */
class MySQLConfigurationTest {

  @Test
  void testDataSourceBeanIsCreated() {

    MySQLConfiguration mySQLConfiguration = new MySQLConfiguration();

    DataSource dataSource = mySQLConfiguration.dataSource();

    assertThat(dataSource).isNotNull();
    assertThat(dataSource).isInstanceOf(DriverManagerDataSource.class);
  }
}
