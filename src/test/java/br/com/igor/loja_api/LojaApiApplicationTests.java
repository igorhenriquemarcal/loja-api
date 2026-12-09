package br.com.igor.loja_api;

import org.junit.jupiter.api.Test;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.boot.test.context.SpringBootTest;

// sobe a aplicação INTEIRA (controllers, services, Flyway, Hibernate) só para ver se ela liga.
// @AutoConfigureTestDatabase troca o PostgreSQL por um H2 em memória:
// o teste não depende do PostgreSQL estar ligado, nem da senha, e nunca mexe nos dados de verdade.
// de quebra, prova que as migrações V1, V2, V3... montam um banco do zero e o Hibernate aprova (validate)
@SpringBootTest
@AutoConfigureTestDatabase
class LojaApiApplicationTests {

	@Test
	void contextLoads() {
	}

}
