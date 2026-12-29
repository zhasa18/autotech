package com.autotech;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;

import org.junit.jupiter.api.Test;
import org.springframework.boot.env.YamlPropertySourceLoader;
import org.springframework.core.io.ClassPathResource;

class DevServerAddressTests {

	// Reads the file itself, so a SERVER_ADDRESS environment variable cannot change the
	// result.
	@Test
	void devProfileListensOnlyOnThisComputer() throws IOException {
		var sources = new YamlPropertySourceLoader().load("dev", new ClassPathResource("application-dev.yml"));

		assertThat(sources).singleElement()
			.extracting(source -> source.getProperty("server.address"))
			.isEqualTo("127.0.0.1");
	}

}
