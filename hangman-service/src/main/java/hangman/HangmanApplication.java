package hangman;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.kafka.annotation.EnableKafka;

@SpringBootApplication
@EnableKafka
public class HangmanApplication {
	public static void main(String[] args) {
		SpringApplication.run(HangmanApplication.class, args);
	}
}
