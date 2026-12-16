package com.autotech;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.resttestclient.autoconfigure.AutoConfigureRestTestClient;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.context.annotation.Import;
import org.springframework.test.web.servlet.client.RestTestClient;

@Import(TestcontainersConfiguration.class)
@SpringBootTest(webEnvironment = WebEnvironment.RANDOM_PORT)
@AutoConfigureRestTestClient
class ActuatorSecurityTests {

	private final RestTestClient restTestClient;

	@Autowired
	ActuatorSecurityTests(RestTestClient restTestClient) {
		this.restTestClient = restTestClient;
	}

	@Test
	void healthIsPublic() {
		restTestClient.get().uri("/actuator/health").exchange().expectStatus().isOk();
	}

	@Test
	void livenessProbeIsPublic() {
		restTestClient.get().uri("/actuator/health/liveness").exchange().expectStatus().isOk();
	}

	@Test
	void readinessProbeIsPublic() {
		restTestClient.get().uri("/actuator/health/readiness").exchange().expectStatus().isOk();
	}

	@Test
	void apiRequiresLogin() {
		restTestClient.get().uri("/api/invoices").exchange().expectStatus().isUnauthorized();
	}

}
