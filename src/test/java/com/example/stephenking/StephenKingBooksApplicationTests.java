package com.example.stephenking;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;

// Base en mémoire pour ne pas toucher au fichier data/reading.mv.db
@SpringBootTest(properties = "spring.datasource.url=jdbc:h2:mem:test;DB_CLOSE_DELAY=-1")
class StephenKingBooksApplicationTests {

	@Test
	void contextLoads() {
	}

}
