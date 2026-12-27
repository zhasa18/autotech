package com.autotech.vehicle;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withServerError;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.restclient.test.autoconfigure.RestClientTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClientException;

// A slice with a fake vPIC server, so the tests never use the network.
@RestClientTest(components = VpicClient.class, properties = "autotech.vpic.base-url=https://vpic.test/api")
class VpicClientTests {

	private static final String MODELS = "https://vpic.test/api/vehicles/GetModelsForMakeYear/make/";

	private static final String VIN = "1HGCM82633A004352";

	private final VpicClient client;

	private final MockRestServiceServer server;

	@Autowired
	VpicClientTests(VpicClient client, MockRestServiceServer server) {
		this.client = client;
		this.server = server;
	}

	private void respond(String url, String results) {
		server.expect(requestTo(url))
			.andRespond(withSuccess("{\"Count\": 1, \"Results\": [" + results + "]}", MediaType.APPLICATION_JSON));
	}

	private static String model(String make, String name) {
		return "{\"Make_ID\": 1, \"Make_Name\": \"%s\", \"Model_ID\": 2, \"Model_Name\": \"%s\"}".formatted(make, name);
	}

	@Test
	void modelsOfCarsTrucksAndSuvsAreMergedAndSorted() {
		respond(MODELS + "Honda/modelyear/2015/vehicletype/car?format=json",
				model("HONDA", "Fit") + "," + model("HONDA", "Accord"));
		respond(MODELS + "Honda/modelyear/2015/vehicletype/truck?format=json", "");
		respond(MODELS + "Honda/modelyear/2015/vehicletype/mpv?format=json",
				model("HONDA", "CR-V") + "," + model("HONDA", "Fit"));

		assertThat(client.findModels("Honda", 2015)).containsExactly("Accord", "CR-V", "Fit");
		server.verify();
	}

	@Test
	void yearsVpicCannotFilterByReturnAllModelsOfTheMake() {
		respond(MODELS + "Land%20Rover/vehicletype/car?format=json", "");
		respond(MODELS + "Land%20Rover/vehicletype/truck?format=json", "");
		respond(MODELS + "Land%20Rover/vehicletype/mpv?format=json", model("LAND ROVER", "Defender"));

		assertThat(client.findModels("Land Rover", 1995)).containsExactly("Defender");
		server.verify();
	}

	@Test
	void makesThatOnlyContainTheNameAreLeftOut() {
		respond(MODELS + "Ram/vehicletype/car?format=json", "");
		respond(MODELS + "Ram/vehicletype/truck?format=json",
				model("RAM", "1500") + "," + model("RAMCO TRAILERS", "Flatbed"));
		respond(MODELS + "Ram/vehicletype/mpv?format=json", "");

		assertThat(client.findModels("Ram", null)).containsExactly("1500");
	}

	@Test
	void vinGivesYearMakeModelAndTrim() {
		respondToVin("""
				{"ModelYear": "2003", "Make": "HONDA", "Model": "Accord", "Trim": "EX-V6", "ErrorCode": "0"}""");

		assertThat(client.decodeVin(VIN)).isEqualTo(new VinDetails(2003, "HONDA", "Accord", "EX-V6"));
	}

	@Test
	void valuesVpicDoesNotKnowAreNull() {
		respondToVin("""
				{"ModelYear": "2003", "Make": "HONDA", "Model": "", "Trim": "", "ErrorCode": "8,14"}""");

		assertThat(client.decodeVin(VIN)).isEqualTo(new VinDetails(2003, "HONDA", null, null));
	}

	@Test
	void vinWithAWrongCheckDigitIsNotTrusted() {
		respondToVin("""
				{"ModelYear": "2003", "Make": "HONDA", "Model": "Accord", "Trim": "", "ErrorCode": "1,14"}""");

		assertThat(client.decodeVin(VIN)).isEqualTo(VinDetails.UNKNOWN);
	}

	private void respondToVin(String result) {
		respond("https://vpic.test/api/vehicles/DecodeVinValues/" + VIN + "?format=json", result);
	}

	@Test
	void serverErrorIsThrown() {
		server.expect(requestTo("https://vpic.test/api/vehicles/DecodeVinValues/" + VIN + "?format=json"))
			.andRespond(withServerError());

		assertThatThrownBy(() -> client.decodeVin(VIN)).isInstanceOf(RestClientException.class);
	}

}
