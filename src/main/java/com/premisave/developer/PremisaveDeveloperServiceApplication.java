package com.premisave.developer;

import com.premisave.developer.portal.PortalSettingsBootListener;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

@SpringBootApplication
public class PremisaveDeveloperServiceApplication {

	public static void main(String[] args) {
		SpringApplication application = new SpringApplication(PremisaveDeveloperServiceApplication.class);
		// Values an administrator saved from the app go first in the Environment, before any bean is built.
		application.addListeners(new PortalSettingsBootListener());
		application.run(args);
	}

}
