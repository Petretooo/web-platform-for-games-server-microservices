package dotsandboxes;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.kafka.annotation.EnableKafka;

@SpringBootApplication
@EnableKafka
public class DotsAndBoxesApplication {

	public static void main(String[] args) {
		SpringApplication.run(DotsAndBoxesApplication.class, args);
	}

}
