package fr.iris.formation;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;

@SpringBootTest(properties = "JWT_SECRET=test-only-signing-key-with-at-least-32-bytes")
class BackendApplicationTests {

	@Test
	void contextLoads() {
	}

}
