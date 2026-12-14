package pl.damreboot.ownledger;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

/** OwnLedger: a self-hosted vault for receipts, warranties and the things you own. */
@SpringBootApplication
@ConfigurationPropertiesScan
public class OwnLedgerApplication {

    public static void main(String[] args) {
        SpringApplication.run(OwnLedgerApplication.class, args);
    }
}
