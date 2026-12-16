package com.autotech;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;

// A JPA slice: loads entities, repositories and Flyway against real Postgres, but not
// the web layer. Each test runs in a transaction that is rolled back afterwards.
@Import(TestcontainersConfiguration.class)
@DataJpaTest
class FlywayMigrationTests {

	private final Flyway flyway;

	private final JdbcTemplate jdbcTemplate;

	@Autowired
	FlywayMigrationTests(Flyway flyway, JdbcTemplate jdbcTemplate) {
		this.flyway = flyway;
		this.jdbcTemplate = jdbcTemplate;
	}

	@Test
	void allMigrationsAreApplied() {
		assertThat(flyway.info().applied()).isNotEmpty();
		assertThat(flyway.info().pending()).isEmpty();
	}

	@Test
	void customerGetsGeneratedIdAndDefaults() {
		var id = jdbcTemplate.queryForObject("INSERT INTO customer (name) VALUES ('Sam Rivera') RETURNING id",
				Long.class);

		assertThat(id).isNotNull().isPositive();
		assertThat(jdbcTemplate.queryForObject("SELECT version FROM customer WHERE id = ?", Long.class, id)).isZero();
	}

	@Test
	void shopSettingsStartsEmptyAndAllowsOnlyRowOne() {
		assertThat(jdbcTemplate.queryForObject("SELECT count(*) FROM shop_settings", Long.class)).isZero();

		assertThatThrownBy(() -> jdbcTemplate.update("INSERT INTO shop_settings (id) VALUES (2)"))
			.isInstanceOf(DataIntegrityViolationException.class)
			.hasMessageContaining("ck_shop_settings_single_row");
	}

	@Test
	void blankCustomerNameIsRejected() {
		assertThatThrownBy(() -> jdbcTemplate.update("INSERT INTO customer (name) VALUES ('   ')"))
			.isInstanceOf(DataIntegrityViolationException.class)
			.hasMessageContaining("ck_customer_name_not_blank");
	}

}
