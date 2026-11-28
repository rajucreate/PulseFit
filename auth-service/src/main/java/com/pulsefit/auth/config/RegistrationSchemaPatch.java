package com.pulsefit.auth.config;

import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.io.ClassPathResource;
import org.springframework.jdbc.datasource.init.ScriptUtils;
import org.springframework.stereotype.Component;

import javax.sql.DataSource;
import java.sql.Connection;

@Component
public class RegistrationSchemaPatch implements ApplicationRunner {
  private final DataSource dataSource;

  public RegistrationSchemaPatch(DataSource dataSource) {
    this.dataSource = dataSource;
  }

  @Override
  public void run(ApplicationArguments args) throws Exception {
    try (Connection connection = dataSource.getConnection()) {
      ScriptUtils.executeSqlScript(connection, new ClassPathResource("db/V20261128__registration_profile.sql"));
      ScriptUtils.executeSqlScript(connection, new ClassPathResource("db/V20261128__member_invitation.sql"));
    }
  }
}
