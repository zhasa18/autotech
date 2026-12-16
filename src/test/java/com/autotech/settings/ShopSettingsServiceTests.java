package com.autotech.settings;

import static org.assertj.core.api.Assertions.assertThat;

import com.autotech.TestcontainersConfiguration;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.context.annotation.Import;

// A JPA slice: loads entities, repositories and Flyway against real Postgres, but not
// the web layer. Each test runs in a transaction that is rolled back afterwards.
@Import({ TestcontainersConfiguration.class, ShopSettingsService.class })
@DataJpaTest
class ShopSettingsServiceTests {

	private final ShopSettingsService service;

	private final ShopSettingsRepository repository;

	private final EntityManager entityManager;

	@Autowired
	ShopSettingsServiceTests(ShopSettingsService service, ShopSettingsRepository repository,
			EntityManager entityManager) {
		this.service = service;
		this.repository = repository;
		this.entityManager = entityManager;
	}

	private static ShopSettingsForm form(String name, String tagline, String address, String phone) {
		var form = new ShopSettingsForm();
		form.setName(name);
		form.setTagline(tagline);
		form.setAddress(address);
		form.setPhone(phone);
		return form;
	}

	private void flushAndClear() {
		entityManager.flush();
		entityManager.clear();
	}

	@Test
	void currentIsEmptyWhenNothingIsSaved() {
		assertThat(service.current()).isEqualTo(ShopSettingsView.empty());
		assertThat(service.current().configured()).isFalse();
	}

	@Test
	void savedValuesAreReturnedByCurrent() {
		service.save(form("Sample Body Shop", "Fixing dents", "100 Example Rd, Springfield", "(555) 555-0100"));
		flushAndClear();

		var view = service.current();

		assertThat(view).isEqualTo(new ShopSettingsView("Sample Body Shop", "Fixing dents",
				"100 Example Rd, Springfield", "(555) 555-0100"));
		assertThat(view.configured()).isTrue();
	}

	@Test
	void secondSaveUpdatesTheSameSingleRow() {
		service.save(form("Sample Body Shop", "Fixing dents", "100 Example Rd, Springfield", "(555) 555-0100"));
		flushAndClear();

		service.save(form("Renamed Shop", null, null, null));
		flushAndClear();

		assertThat(repository.count()).isEqualTo(1);
		assertThat(service.current().name()).isEqualTo("Renamed Shop");
	}

	@Test
	void blankOptionalFieldsAreStoredAsNullAndValuesAreTrimmed() {
		service.save(form("  Sample Body Shop ", "  ", "", " "));
		flushAndClear();

		var saved = repository.findById((short) 1).orElseThrow();

		assertThat(saved.getName()).isEqualTo("Sample Body Shop");
		assertThat(saved.getTagline()).isNull();
		assertThat(saved.getAddress()).isNull();
		assertThat(saved.getPhone()).isNull();
	}

	@Test
	void currentFormReflectsTheSavedRow() {
		service.save(form("Sample Body Shop", null, "100 Example Rd, Springfield", null));
		flushAndClear();

		var form = service.currentForm();

		assertThat(form.getName()).isEqualTo("Sample Body Shop");
		assertThat(form.getAddress()).isEqualTo("100 Example Rd, Springfield");
		assertThat(form.getTagline()).isNull();
	}

}
