package com.garage.eureka;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpRequest.BodyPublishers;
import java.net.http.HttpResponse;
import java.net.http.HttpResponse.BodyHandlers;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.boot.test.web.server.LocalServerPort;

@SpringBootTest(webEnvironment = WebEnvironment.RANDOM_PORT)
class EurekaServerApplicationTests {

	@LocalServerPort
	int port;

	@Test
	void aRegisteredServiceIsInTheListAndOnThePage() throws Exception {
		var service = """
				{"instance": {"instanceId": "demo:1", "app": "DEMO-SERVICE", "hostName": "demo", "ipAddr": "10.0.0.1",
				"vipAddress": "demo-service", "status": "UP", "port": {"$": 1, "@enabled": "true"},
				"dataCenterInfo": {"@class": "com.netflix.appinfo.InstanceInfo$DefaultDataCenterInfo", "name": "MyOwn"}}}""";
		var registration = request("/eureka/apps/DEMO-SERVICE").header("Content-Type", "application/json")
			.POST(BodyPublishers.ofString(service));
		assertThat(send(registration).statusCode()).isEqualTo(204);

		assertThat(send(request("/eureka/apps")).body()).contains("DEMO-SERVICE");
		assertThat(send(request("/")).body()).contains("DEMO-SERVICE");
	}

	private HttpRequest.Builder request(String path) {
		return HttpRequest.newBuilder(URI.create("http://localhost:" + port + path));
	}

	private static HttpResponse<String> send(HttpRequest.Builder request) throws Exception {
		try (var client = HttpClient.newHttpClient()) {
			return client.send(request.build(), BodyHandlers.ofString());
		}
	}

}
