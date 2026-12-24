package sn.portailedr.suivi;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.transaction.PlatformTransactionManager;

import sn.portailedr.domaine.Demande;
import sn.portailedr.domaine.StatutDemande;
import sn.portailedr.domaine.Utilisateur;
import sn.portailedr.repository.JournalRepository;
import sn.portailedr.repository.NotificationRepository;
import sn.portailedr.security.CompteUtilisateur;
import sn.portailedr.service.ExpirationService;
import sn.portailedr.service.JournalService;
import sn.portailedr.service.NotificationServiceSimule;

/**
 * Expiration planifiee (tranche 8) : une demande DISPONIBLE dont la date limite de paiement est passee
 * devient EXPIREE, avec une notification EXPIRATION et une ligne de journal.
 * L'heure est fixee : le service, ses notifications et son journal sont construits avec la meme horloge fixe.
 * Le declenchement planifie lui-meme est desactive dans les tests (src/test/resources/config).
 */
class ExpirationTest extends SuiviTestBase {

    private static final String ACTION = "Expiration de la demande : délai de paiement dépassé";

    @Autowired
    private PlatformTransactionManager transactions;

    @Autowired
    private NotificationRepository notificationsEnBase;

    @Autowired
    private JournalRepository journalEnBase;

    private Instant maintenant;
    private ExpirationService expiration;

    @BeforeEach
    void horlogeFixe() {
        maintenant = Instant.now().truncatedTo(ChronoUnit.SECONDS);
        Clock horloge = Clock.fixed(maintenant, ZoneOffset.UTC);
        expiration = new ExpirationService(demandes, new NotificationServiceSimule(notificationsEnBase, horloge),
                new JournalService(journalEnBase, horloge), transactions, horloge);
    }

    private Demande disponibleJusqua(Instant dateLimite) {
        return donnees.disponible(donnees.particulier(StatutDemande.EN_COURS), dateLimite);
    }

    @Test
    void uneDemandeDisponibleDontLeDelaiEstPasseDevientExpiree() {
        Demande demande = disponibleJusqua(maintenant.minusSeconds(60));

        int expirees = expiration.expirerLesDemandesEchues();

        assertThat(expirees).isGreaterThanOrEqualTo(1);
        assertThat(statut(demande)).isEqualTo("EXPIREE");
        assertThat(notifications(demande)).containsExactly("EXPIRATION");
        assertThat(journal(demande)).containsExactly(ACTION);
    }

    @Test
    void laNotificationEtLeJournalPortentLHeureDeLHorloge() {
        Demande demande = disponibleJusqua(maintenant.minus(Duration.ofDays(1)));

        expiration.expirerLesDemandesEchues();

        assertThat(instants("SELECT date_envoi FROM notification WHERE id_demande = ?", demande)).containsExactly(maintenant);
        assertThat(instants("SELECT date_action FROM journal WHERE id_demande = ? AND id_utilisateur IS NULL", demande))
                .containsExactly(maintenant);
    }

    @Test
    void uneDemandeDisponibleDansLeDelaiResteDisponible() {
        Demande demande = disponibleJusqua(maintenant.plusSeconds(60));

        expiration.expirerLesDemandesEchues();

        assertThat(statut(demande)).isEqualTo("DISPONIBLE");
        assertThat(notifications(demande)).isEmpty();
        assertThat(journal(demande)).isEmpty();
    }

    @Test
    void aLaDateLimiteExacteLaDemandeNExpirePasEncore() {
        Demande demande = disponibleJusqua(maintenant);

        expiration.expirerLesDemandesEchues();

        assertThat(statut(demande)).isEqualTo("DISPONIBLE");
    }

    @ParameterizedTest
    @EnumSource(value = StatutDemande.class, names = "DISPONIBLE", mode = EnumSource.Mode.EXCLUDE)
    void seuleUneDemandeDisponibleExpire(StatutDemande autre) {
        Demande demande = donnees.particulier(autre);
        demande.setDateLimitePaiement(maintenant.minus(Duration.ofDays(2)));
        demandes.save(demande);

        expiration.expirerLesDemandesEchues();

        assertThat(statut(demande)).isEqualTo(autre.name());
        assertThat(notifications(demande)).isEmpty();
        assertThat(journal(demande)).isEmpty();
    }

    @Test
    void uneDemandePayeeApresSaDateLimiteNEstPasExpiree() {
        Demande demande = donnees.payee(donnees.particulier(StatutDemande.EN_COURS), maintenant.minus(Duration.ofDays(3)));
        demande.setDateLimitePaiement(maintenant.minus(Duration.ofDays(1)));
        demandes.save(demande);

        expiration.expirerLesDemandesEchues();

        assertThat(statut(demande)).isEqualTo("PAYEE");
        assertThat(notifications(demande)).isEmpty();
    }

    @Test
    void unSecondPassageNeRefaitRien() {
        Demande demande = disponibleJusqua(maintenant.minusSeconds(60));
        expiration.expirerLesDemandesEchues();

        expiration.expirerLesDemandesEchues();

        assertThat(notifications(demande)).containsExactly("EXPIRATION");
        assertThat(journal(demande)).containsExactly(ACTION);
    }

    @Test
    void plusieursDemandesEchuesExpirentChacune() {
        List<Demande> echues = List.of(disponibleJusqua(maintenant.minusSeconds(1)),
                disponibleJusqua(maintenant.minus(Duration.ofDays(5))),
                donnees.disponible(donnees.notaire(comptes.notaire(), StatutDemande.EN_COURS), maintenant.minusSeconds(30)));
        Demande enCours = disponibleJusqua(maintenant.plus(Duration.ofDays(1)));

        int expirees = expiration.expirerLesDemandesEchues();

        assertThat(expirees).isGreaterThanOrEqualTo(3);
        echues.forEach(demande -> {
            assertThat(statut(demande)).isEqualTo("EXPIREE");
            assertThat(notifications(demande)).containsExactly("EXPIRATION");
        });
        assertThat(statut(enCours)).isEqualTo("DISPONIBLE");
    }

    @Test
    void uneDemandeExpireeNeSePaiePlusEtSonResultatNeSeTelechargePas() {
        Utilisateur compte = comptes.notaire();
        CompteUtilisateur notaire = new CompteUtilisateur(compte);
        Demande demande = donnees.disponible(donnees.notaire(compte, StatutDemande.EN_COURS), maintenant.minusSeconds(60));
        expiration.expirerLesDemandesEchues();

        assertThat(mvc.get().uri("/suivi/" + demande.getReference()).with(user(notaire)))
                .hasStatusOk().bodyText().contains("la demande a expiré").doesNotContain("Payer ");
        assertThat(mvc.get().uri("/suivi/" + demande.getReference() + "/resultat").with(user(notaire)))
                .hasRedirectedUrl("/suivi/" + demande.getReference());
        assertThat(compter("SELECT count(*) FROM paiement WHERE id_demande = ?", demande.getId())).isZero();
    }

    private List<Instant> instants(String sql, Demande demande) {
        compter("SELECT count(*) FROM demande WHERE id_demande = ?", demande.getId()); // ecrit d'abord en base
        return jdbc.sql(sql).param(demande.getId()).query(OffsetDateTime.class).list().stream()
                .map(OffsetDateTime::toInstant).toList();
    }
}
