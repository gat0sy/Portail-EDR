package sn.portailedr.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBooleanProperty;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.Scheduled;

/**
 * Declenchement planifie de l'expiration : au demarrage, puis toutes les portail.expiration.intervalle
 * (1 heure par defaut) apres la fin du passage precedent (fixedDelay : deux passages ne se chevauchent pas).
 * portail.expiration.active=false retire la tache (les tests le font : src/test/resources/config).
 */
@Configuration(proxyBeanMethods = false)
@EnableScheduling
@ConditionalOnBooleanProperty(name = "portail.expiration.active", matchIfMissing = true)
public class TacheExpiration {

    private static final Logger LOG = LoggerFactory.getLogger(TacheExpiration.class);

    private final ExpirationService expiration;

    public TacheExpiration(ExpirationService expiration) {
        this.expiration = expiration;
    }

    @Scheduled(fixedDelayString = "${portail.expiration.intervalle}")
    public void expirer() {
        int expirees = expiration.expirerLesDemandesEchues();
        LOG.info("Expiration planifiée : {} demande(s) passée(s) au statut expirée", expirees);
    }
}
