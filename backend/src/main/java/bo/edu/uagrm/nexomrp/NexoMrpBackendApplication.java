package bo.edu.uagrm.nexomrp;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

@SpringBootApplication
@ConfigurationPropertiesScan
public class NexoMrpBackendApplication {

	public static void main(String[] args) {
		SpringApplication.run(NexoMrpBackendApplication.class, args);
	}

}
