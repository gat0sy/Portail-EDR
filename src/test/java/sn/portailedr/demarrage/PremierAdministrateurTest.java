package sn.portailedr.demarrage;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.transaction.annotation.Transactional;

import jakarta.persistence.EntityManager;
import sn.portailedr.TestcontainersConfiguration;
import sn.portailedr.domaine.Role;
import sn.portailedr.domaine.Utilisateur;
import sn.portailedr.repository.BureauRepository;
import sn.portailedr.repository.UtilisateurRepository;
import sn.portailedr.security.ComptesDeTest;
import sn.portailedr.service.JournalService;

/**
 * Premier administrateur cree au demarrage a partir de PORTAIL_ADMIN_EMAIL et PORTAIL_ADMIN_MOT_DE_PASSE.
 * Le composant est construit ici avec les valeurs de chaque cas ; dans le contexte des tests, les deux
 * variables sont vides et il ne fait rien.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
@Transactional
class PremierAdministrateurTest {

    private static final String EMAIL = "premier.admin@test.sn";
    private static final String MOT_DE_PASSE = "un-mot-de-passe-solide";

    @Autowired
    private UtilisateurRepository utilisateurs;

    @Autowired
    private BureauRepository bureaux;

    @Autowired
    private PasswordEncoder encodeur;

    @Autowired
    private JournalService journal;

    @Autowired
    private JdbcClient jdbc;

    @Autowired
    private EntityManager entityManager;

    /** Dans la transaction du test (annulee a la fin) : plus aucun administrateur en base. */
    @BeforeEach
    void aucunAdministrateur() {
        entityManager.flush();
        jdbc.sql("UPDATE utilisateur SET role = 'NOTAIRE' WHERE role = 'ADMINISTRATEUR'").update();
        entityManager.clear();
        assertThat(utilisateurs.countByRole(Role.ADMINISTRATEUR)).isZero();
    }

    private void demarrer(String email, String motDePasse) {
        new PremierAdministrateur(utilisateurs, encodeur, journal, email, motDePasse).run(null);
        entityManager.flush();
    }

    @Test
    void sansAdministrateurEtAvecLesDeuxVariablesLeCompteEstCree() {
        demarrer(EMAIL, MOT_DE_PASSE);

        Utilisateur cree = utilisateurs.findByEmailIgnoreCase(EMAIL).orElseThrow();
        assertThat(cree.getRole()).isEqualTo(Role.ADMINISTRATEUR);
        assertThat(cree.isActif()).isTrue();
        assertThat(cree.getBureau()).isNull();
        assertThat(utilisateurs.countByRole(Role.ADMINISTRATEUR)).isEqualTo(1);
    }

    @Test
    void leMotDePasseEstEnregistreHache() {
        demarrer(EMAIL, MOT_DE_PASSE);

        String enBase = jdbc.sql("SELECT mot_de_passe FROM utilisateur WHERE email = ?").param(EMAIL)
                .query(String.class).single();
        assertThat(enBase).isNotEqualTo(MOT_DE_PASSE).startsWith("$2");
        assertThat(encodeur.matches(MOT_DE_PASSE, enBase)).isTrue();
    }

    @Test
    void laCreationEstJournalisee() {
        demarrer(EMAIL, MOT_DE_PASSE);

        Long id = utilisateurs.findByEmailIgnoreCase(EMAIL).orElseThrow().getId();
        List<String> actions = jdbc.sql("SELECT action FROM journal WHERE id_utilisateur = ?").param(id)
                .query(String.class).list();
        assertThat(actions).containsExactly("Création du premier administrateur au démarrage (" + EMAIL + ")");
    }

    @Test
    void lAdresseEstNettoyee() {
        demarrer("  Premier.Admin@Test.sn ", MOT_DE_PASSE);

        assertThat(jdbc.sql("SELECT email FROM utilisateur WHERE lower(email) = ?").param(EMAIL)
                .query(String.class).single()).isEqualTo(EMAIL);
    }

    @Test
    void siUnAdministrateurExisteDejaRienNEstFait() {
        new ComptesDeTest(utilisateurs, bureaux, encodeur).administrateur();

        demarrer(EMAIL, MOT_DE_PASSE);

        assertThat(utilisateurs.findByEmailIgnoreCase(EMAIL)).isEmpty();
        assertThat(utilisateurs.countByRole(Role.ADMINISTRATEUR)).isEqualTo(1);
    }

    @Test
    void unAdministrateurDesactiveCompteAussi() {
        Utilisateur administrateur = new ComptesDeTest(utilisateurs, bureaux, encodeur).administrateur();
        administrateur.setActif(false);
        utilisateurs.save(administrateur);

        demarrer(EMAIL, MOT_DE_PASSE);

        assertThat(utilisateurs.findByEmailIgnoreCase(EMAIL)).isEmpty();
    }

    @Test
    void sansAdresseOuSansMotDePasseRienNEstFait() {
        demarrer(null, MOT_DE_PASSE);
        demarrer("", MOT_DE_PASSE);
        demarrer(EMAIL, null);
        demarrer(EMAIL, "   ");

        assertThat(utilisateurs.countByRole(Role.ADMINISTRATEUR)).isZero();
        assertThat(utilisateurs.findByEmailIgnoreCase(EMAIL)).isEmpty();
    }

    @Test
    void unMotDePasseTropCourtEstRefuse() {
        demarrer(EMAIL, "court");

        assertThat(utilisateurs.countByRole(Role.ADMINISTRATEUR)).isZero();
    }

    @Test
    void uneAdresseDejaPriseParUnAutreCompteNEstPasReutilisee() {
        Utilisateur notaire = new ComptesDeTest(utilisateurs, bureaux, encodeur).notaire();
        entityManager.flush();

        demarrer(notaire.getEmail(), MOT_DE_PASSE);

        assertThat(utilisateurs.countByRole(Role.ADMINISTRATEUR)).isZero();
        assertThat(utilisateurs.findByEmailIgnoreCase(notaire.getEmail()).orElseThrow().getRole()).isEqualTo(Role.NOTAIRE);
    }

    @Test
    void dansLeContexteDesTestsLesVariablesSontVidesEtAucunCompteNEstCree() {
        assertThat(jdbc.sql("SELECT count(*) FROM journal WHERE action LIKE 'Création du premier administrateur%'")
                .query(Long.class).single()).isZero();
    }
}
