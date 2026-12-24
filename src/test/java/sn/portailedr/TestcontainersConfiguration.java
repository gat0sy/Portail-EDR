package sn.portailedr;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.Map;

import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.context.annotation.Bean;
import org.springframework.test.context.DynamicPropertyRegistrar;
import org.testcontainers.postgresql.PostgreSQLContainer;

/**
 * PostgreSQL jetable pour les tests, meme version majeure que docker-compose.yml.
 * {@link ServiceConnection} fournit a Spring l'URL et les identifiants du conteneur,
 * qui remplacent alors les variables DATABASE_*.
 *
 * Le conteneur est statique : un seul conteneur pour toute l'execution des tests,
 * partage par tous les contextes Spring qui importent cette configuration
 * (@DataJpaTest et @SpringBootTest creent des contextes differents). Le second
 * contexte retrouve le conteneur deja demarre, et Flyway n'a plus rien a appliquer.
 * Consequence : un test qui enregistre des donnees sans les annuler les laisse
 * visibles pour les autres classes de test.
 *
 * Delai d'attente du demarrage : 105 s au lieu des 60 s par defaut (x 1,75), pour
 * les postes de developpement au disque lent ou PostgreSQL met plus d'une minute a s'initialiser.
 * Pour la meme raison, les donnees de la base jetable sont en memoire (tmpfs) : l'initialisation
 * et les ecritures des tests ne touchent pas le disque. Elles disparaissent avec le conteneur.
 *
 * Les pieces deposees pendant les tests vont dans un dossier temporaire du systeme,
 * jamais dans le depot Git (propriete portail.fichiers.dossier).
 */
@TestConfiguration(proxyBeanMethods = false)
public class TestcontainersConfiguration {

    private static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:18")
            .withTmpFs(Map.of("/var/lib/postgresql", "rw"))
            .withStartupTimeout(Duration.ofSeconds(105));

    private static final Path DOSSIER_FICHIERS = dossierTemporaire();

    private static Path dossierTemporaire() {
        try {
            return Files.createTempDirectory("portail-edr-tests-");
        } catch (IOException erreur) {
            throw new UncheckedIOException(erreur);
        }
    }

    @Bean
    DynamicPropertyRegistrar dossierFichiers() {
        return registre -> registre.add("portail.fichiers.dossier", DOSSIER_FICHIERS::toString);
    }

    @Bean
    @ServiceConnection
    PostgreSQLContainer postgresContainer() {
        return POSTGRES;
    }
}
