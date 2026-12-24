package sn.portailedr.admin;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestBuilders.formLogin;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.security.test.web.servlet.response.SecurityMockMvcResultMatchers.authenticated;
import static org.springframework.security.test.web.servlet.response.SecurityMockMvcResultMatchers.unauthenticated;

import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.test.web.servlet.assertj.MvcTestResult;
import org.springframework.transaction.annotation.Transactional;

import sn.portailedr.TestcontainersConfiguration;
import sn.portailedr.domaine.Role;
import sn.portailedr.domaine.Utilisateur;
import sn.portailedr.repository.BureauRepository;
import sn.portailedr.repository.UtilisateurRepository;
import sn.portailedr.security.ComptesDeTest;
import sn.portailedr.security.CompteUtilisateur;

/** Comptes : creation, modification, affectation, mot de passe provisoire, desactivation, et le journal. */
@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
@Transactional
class ProfilsAdminTest {

    @Autowired
    private MockMvcTester mvc;

    @Autowired
    private UtilisateurRepository utilisateurs;

    @Autowired
    private BureauRepository bureaux;

    @Autowired
    private PasswordEncoder encodeur;

    @Autowired
    private JdbcClient jdbc;

    private ComptesDeTest comptes;
    private Utilisateur admin;
    private CompteUtilisateur compteAdmin;

    @BeforeEach
    void init() {
        comptes = new ComptesDeTest(utilisateurs, bureaux, encodeur);
        admin = comptes.administrateur();
        compteAdmin = new CompteUtilisateur(admin);
    }

    private List<String> journal() {
        return jdbc.sql("SELECT action FROM journal WHERE id_utilisateur = ? AND id_demande IS NULL ORDER BY id_journal")
                .param(admin.getId()).query(String.class).list();
    }

    private long idBureau(String nom) {
        return bureaux.findByNom(nom).orElseThrow().getId();
    }

    private MvcTestResult creer(String nom, String email, String role, String idBureau, String motDePasse) {
        return mvc.post().uri("/admin/profils").with(user(compteAdmin)).with(csrf())
                .param("nom", nom).param("email", email).param("telephone", "+221 77 000 00 11")
                .param("role", role).param("idBureau", idBureau).param("motDePasse", motDePasse)
                .exchange();
    }

    private static String redirection(MvcTestResult resultat) {
        return resultat.getMvcResult().getResponse().getRedirectedUrl();
    }

    // ---------------------------------------------------------------- page

    @Test
    void laPageListeLesComptesSansJamaisAfficherLesEmpreintes() {
        comptes.notaire();
        comptes.conservateur();

        assertThat(mvc.get().uri("/admin/profils").with(user(compteAdmin))).hasStatusOk().bodyText()
                .contains("Me Test Notaire", "notaire@test.sn", "Test Conservateur", "Bureau de Dakar-Plateau")
                .contains("Créer un profil")
                .doesNotContain("$2a$");
    }

    @Test
    void laPageFiltreParRole() {
        comptes.notaire();
        comptes.conservateur();

        assertThat(mvc.get().uri("/admin/profils?role=NOTAIRE").with(user(compteAdmin))).bodyText()
                .contains("Me Test Notaire")
                .doesNotContain("Test Conservateur");
    }

    @Test
    void lAdministrateurNeVoitPasDeBoutonPourSeDesactiver() {
        assertThat(mvc.get().uri("/admin/profils").with(user(compteAdmin))).bodyText()
                .doesNotContain("action=\"/admin/profils/" + admin.getId() + "/desactivation\"");
    }

    // ---------------------------------------------------------------- creation

    @Test
    void creerUnNotaire() {
        MvcTestResult resultat = creer("Me Awa Ndiaye", "a.ndiaye@test.sn", "NOTAIRE", "", "provisoire-2026");

        assertThat(redirection(resultat)).isEqualTo("/admin/profils");
        Utilisateur cree = utilisateurs.findByEmailIgnoreCase("a.ndiaye@test.sn").orElseThrow();
        assertThat(cree.getRole()).isEqualTo(Role.NOTAIRE);
        assertThat(cree.isActif()).isTrue();
        assertThat(cree.getBureau()).isNull();
        assertThat(cree.getMotDePasse()).startsWith("$2").isNotEqualTo("provisoire-2026");
        assertThat(encodeur.matches("provisoire-2026", cree.getMotDePasse())).isTrue();
        assertThat(journal()).containsExactly("Création du profil Me Awa Ndiaye (Notaire)");
    }

    @Test
    void leNouveauCompteSeConnecteAvecSonMotDePasseProvisoire() {
        creer("Me Awa Ndiaye", "a.ndiaye@test.sn", "NOTAIRE", "", "provisoire-2026");

        assertThat(mvc.perform(formLogin("/connexion").user("a.ndiaye@test.sn").password("provisoire-2026")))
                .matches(authenticated().withRoles("NOTAIRE"));
    }

    @Test
    void creerUnConservateurAffecteAUnBureau() {
        creer("Coumba Ndour", "c.ndour@test.sn", "CONSERVATEUR", String.valueOf(idBureau("Bureau de Pikine")), "provisoire-2026");

        Utilisateur cree = utilisateurs.findByEmailIgnoreCase("c.ndour@test.sn").orElseThrow();
        assertThat(cree.getBureau().getNom()).isEqualTo("Bureau de Pikine");
        assertThat(journal()).containsExactly("Création du profil Coumba Ndour (Conservateur, Bureau de Pikine)");
    }

    @Test
    void unConservateurSansBureauEstRefuse() {
        MvcTestResult resultat = creer("Coumba Ndour", "c.ndour@test.sn", "CONSERVATEUR", "", "provisoire-2026");

        assertThat(resultat).hasStatusOk().bodyText().contains("Un conservateur doit être affecté à un bureau.");
        assertThat(utilisateurs.findByEmailIgnoreCase("c.ndour@test.sn")).isEmpty();
        assertThat(journal()).isEmpty();
    }

    @Test
    void uneAdresseDejaUtiliseeEstRefuseeSansTenirCompteDeLaCasse() {
        comptes.notaire();

        MvcTestResult resultat = creer("Autre", "Notaire@TEST.sn", "NOTAIRE", "", "provisoire-2026");

        assertThat(resultat).hasStatusOk().bodyText()
                .contains("Cette adresse e-mail est déjà utilisée par un autre compte.");
        assertThat(journal()).isEmpty();
    }

    @Test
    void lesChampsObligatoiresEtLeMotDePasseSontVerifies() {
        MvcTestResult resultat = mvc.post().uri("/admin/profils").with(user(compteAdmin)).with(csrf())
                .param("nom", "").param("email", "pas-une-adresse").param("telephone", "")
                .param("role", "").param("idBureau", "").param("motDePasse", "court")
                .exchange();

        assertThat(resultat).hasStatusOk().bodyText()
                .contains("Le nom est obligatoire.", "Adresse e-mail invalide.", "Le téléphone est obligatoire.",
                        "Choisissez un rôle.", "Le mot de passe provisoire doit comporter au moins 8 caractères.");
        assertThat(journal()).isEmpty();
    }

    // ---------------------------------------------------------------- bureau : conservateur seulement

    @Test
    void unBureauEnvoyePourUnNotaireEstIgnore() {
        creer("Me Awa Ndiaye", "a.ndiaye@test.sn", "NOTAIRE", String.valueOf(idBureau("Bureau de Pikine")), "provisoire-2026");

        assertThat(utilisateurs.findByEmailIgnoreCase("a.ndiaye@test.sn").orElseThrow().getBureau()).isNull();
        assertThat(journal()).containsExactly("Création du profil Me Awa Ndiaye (Notaire)");
    }

    @Test
    void unBureauEnvoyePourUnAdministrateurEstIgnore() {
        creer("Awa Sy", "a.sy@test.sn", "ADMINISTRATEUR", String.valueOf(idBureau("Bureau de Pikine")), "provisoire-2026");

        assertThat(utilisateurs.findByEmailIgnoreCase("a.sy@test.sn").orElseThrow().getBureau()).isNull();
        assertThat(journal()).containsExactly("Création du profil Awa Sy (Administrateur)");
    }

    @Test
    void unBureauInconnuEnvoyePourUnNotaireNEstPasUneErreur() {
        assertThat(redirection(creer("Me Awa Ndiaye", "a.ndiaye@test.sn", "NOTAIRE", "999999", "provisoire-2026")))
                .isEqualTo("/admin/profils");
        assertThat(utilisateurs.findByEmailIgnoreCase("a.ndiaye@test.sn").orElseThrow().getBureau()).isNull();
    }

    @Test
    void unConservateurDevenuNotairePerdSonBureauMemeSiLeFormulaireEnEnvoieUn() {
        Utilisateur conservateur = comptes.conservateur();

        mvc.post().uri("/admin/profils/{id}", conservateur.getId()).with(user(compteAdmin)).with(csrf())
                .param("nom", "Test Conservateur").param("email", "conservateur@test.sn")
                .param("telephone", "+221 77 000 00 00").param("role", "NOTAIRE")
                .param("idBureau", String.valueOf(idBureau("Bureau de Dakar-Plateau")))
                .exchange();

        assertThat(utilisateurs.findById(conservateur.getId()).orElseThrow().getBureau()).isNull();
        assertThat(journal()).containsExactly("Modification du profil Test Conservateur",
                "Retrait de l'affectation de Test Conservateur");
    }

    /** Ligne du tableau d'un compte, reperee par son adresse. */
    private String ligneDuTableau(String email) throws Exception {
        String html = mvc.get().uri("/admin/profils").with(user(compteAdmin)).exchange().getResponse().getContentAsString();
        Matcher ligne = Pattern.compile("<tr>(?:(?!</tr>).)*?" + Pattern.quote(email) + ".*?</tr>", Pattern.DOTALL)
                .matcher(html);
        assertThat(ligne.find()).as("ligne de " + email).isTrue();
        return ligne.group();
    }

    @Test
    void leTableauNAfficheUnBureauQuePourUnConservateur() throws Exception {
        comptes.conservateur();
        // compte ancien : un notaire enregistre avec un bureau avant cette regle
        utilisateurs.save(new Utilisateur("Me Ancien Notaire", "ancien@test.sn", "+221 77 000 00 00",
                encodeur.encode("provisoire-2026"), Role.NOTAIRE, bureaux.findByNom("Bureau de Pikine").orElseThrow()));

        assertThat(ligneDuTableau("conservateur@test.sn")).contains("Bureau de Dakar-Plateau");
        assertThat(ligneDuTableau("ancien@test.sn")).doesNotContain("Bureau de Pikine", "Aucun");
        assertThat(ligneDuTableau("admin@test.sn")).doesNotContain("Aucun");
    }

    @Test
    void leChampBureauEstMarquePourNApparaitreQuAvecLeRoleConservateur() {
        assertThat(mvc.get().uri("/admin/profils").with(user(compteAdmin))).bodyText()
                .contains("data-bureau-conservateur", "/js/formulaires.js");
    }

    // ---------------------------------------------------------------- modification et affectation

    @Test
    void laPageAfficheLeFormulaireDeModificationDUnCompte() {
        Utilisateur notaire = comptes.notaire();

        assertThat(mvc.get().uri("/admin/profils?id={id}", notaire.getId()).with(user(compteAdmin))).bodyText()
                .contains("Modifier le profil", "value=\"Me Test Notaire\"", "Réinitialiser le mot de passe");
    }

    @Test
    void affecterUnConservateurAUnAutreBureau() {
        Utilisateur conservateur = comptes.conservateur();

        MvcTestResult resultat = mvc.post().uri("/admin/profils/{id}", conservateur.getId())
                .with(user(compteAdmin)).with(csrf())
                .param("nom", "Test Conservateur").param("email", "conservateur@test.sn")
                .param("telephone", "+221 77 000 00 00").param("role", "CONSERVATEUR")
                .param("idBureau", String.valueOf(idBureau("Bureau de Pikine")))
                .exchange();

        assertThat(redirection(resultat)).isEqualTo("/admin/profils");
        assertThat(utilisateurs.findById(conservateur.getId()).orElseThrow().getBureau().getNom())
                .isEqualTo("Bureau de Pikine");
        assertThat(journal()).containsExactly("Affectation de Test Conservateur au Bureau de Pikine");
    }

    @Test
    void modifierLeNomDUnCompte() {
        Utilisateur notaire = comptes.notaire();

        mvc.post().uri("/admin/profils/{id}", notaire.getId()).with(user(compteAdmin)).with(csrf())
                .param("nom", "Me Test Notaire Fall").param("email", "notaire@test.sn")
                .param("telephone", "+221 77 000 00 00").param("role", "NOTAIRE").param("idBureau", "")
                .exchange();

        assertThat(utilisateurs.findById(notaire.getId()).orElseThrow().getNom()).isEqualTo("Me Test Notaire Fall");
        assertThat(journal()).containsExactly("Modification du profil Me Test Notaire Fall");
    }

    @Test
    void retirerLeBureauDUnConservateurEstRefuse() {
        Utilisateur conservateur = comptes.conservateur();

        assertThat(mvc.post().uri("/admin/profils/{id}", conservateur.getId()).with(user(compteAdmin)).with(csrf())
                .param("nom", "Test Conservateur").param("email", "conservateur@test.sn")
                .param("telephone", "+221 77 000 00 00").param("role", "CONSERVATEUR").param("idBureau", ""))
                .hasStatusOk().bodyText().contains("Un conservateur doit être affecté à un bureau.");
        assertThat(utilisateurs.findById(conservateur.getId()).orElseThrow().getBureau()).isNotNull();
        assertThat(journal()).isEmpty();
    }

    // ---------------------------------------------------------------- mot de passe

    @Test
    void reinitialiserLeMotDePasse() {
        Utilisateur notaire = comptes.notaire();

        MvcTestResult resultat = mvc.post().uri("/admin/profils/{id}/mot-de-passe", notaire.getId())
                .with(user(compteAdmin)).with(csrf()).param("nouveauMotDePasse", "nouveau-provisoire").exchange();

        assertThat(redirection(resultat)).isEqualTo("/admin/profils");
        assertThat(mvc.perform(formLogin("/connexion").user("notaire@test.sn").password("nouveau-provisoire")))
                .matches(authenticated());
        assertThat(mvc.perform(formLogin("/connexion").user("notaire@test.sn").password(ComptesDeTest.MOT_DE_PASSE)))
                .matches(unauthenticated());
        assertThat(journal()).containsExactly("Réinitialisation du mot de passe de Me Test Notaire");
    }

    @Test
    void unMotDePasseProvisoireTropCourtEstRefuse() {
        Utilisateur notaire = comptes.notaire();

        assertThat(mvc.post().uri("/admin/profils/{id}/mot-de-passe", notaire.getId())
                .with(user(compteAdmin)).with(csrf()).param("nouveauMotDePasse", "court"))
                .hasStatusOk().bodyText().contains("Le mot de passe provisoire doit comporter au moins 8 caractères.");
        assertThat(encodeur.matches(ComptesDeTest.MOT_DE_PASSE,
                utilisateurs.findById(notaire.getId()).orElseThrow().getMotDePasse())).isTrue();
        assertThat(journal()).isEmpty();
    }

    // ---------------------------------------------------------------- desactivation

    @Test
    void desactiverPuisReactiverUnCompte() {
        Utilisateur notaire = comptes.notaire();

        mvc.post().uri("/admin/profils/{id}/desactivation", notaire.getId()).with(user(compteAdmin)).with(csrf()).exchange();
        assertThat(utilisateurs.findById(notaire.getId()).orElseThrow().isActif()).isFalse();

        mvc.post().uri("/admin/profils/{id}/reactivation", notaire.getId()).with(user(compteAdmin)).with(csrf()).exchange();
        assertThat(utilisateurs.findById(notaire.getId()).orElseThrow().isActif()).isTrue();

        assertThat(journal()).containsExactly(
                "Désactivation du compte de Me Test Notaire",
                "Réactivation du compte de Me Test Notaire");
    }

    @Test
    void unAdministrateurNePeutPasDesactiverSonPropreCompte() {
        MvcTestResult resultat = mvc.post().uri("/admin/profils/{id}/desactivation", admin.getId())
                .with(user(compteAdmin)).with(csrf()).exchange();

        assertThat(resultat).flash().containsEntry("erreur", "Vous ne pouvez pas désactiver votre propre compte.");
        assertThat(utilisateurs.findById(admin.getId()).orElseThrow().isActif()).isTrue();
        assertThat(journal()).isEmpty();
    }

    // ---------------------------------------------------------------- son propre role

    private MvcTestResult modifierSoiMeme(String nom, String role) {
        return mvc.post().uri("/admin/profils/{id}", admin.getId()).with(user(compteAdmin)).with(csrf())
                .param("nom", nom).param("email", "admin@test.sn").param("telephone", "+221 77 000 00 00")
                .param("role", role).param("idBureau", "")
                .exchange();
    }

    @Test
    void unAdministrateurNePeutPasModifierSonPropreRole() {
        comptes.notaire();
        MvcTestResult resultat = modifierSoiMeme("Test Administrateur", "NOTAIRE");

        assertThat(resultat).hasStatusOk().bodyText().contains("Vous ne pouvez pas modifier votre propre rôle.");
        assertThat(utilisateurs.findById(admin.getId()).orElseThrow().getRole()).isEqualTo(Role.ADMINISTRATEUR);
        assertThat(journal()).isEmpty();
    }

    @Test
    void unAdministrateurPeutModifierSesInformationsSansChangerDeRole() {
        MvcTestResult resultat = modifierSoiMeme("Test Administrateur Ba", "ADMINISTRATEUR");

        assertThat(redirection(resultat)).isEqualTo("/admin/profils");
        assertThat(utilisateurs.findById(admin.getId()).orElseThrow().getNom()).isEqualTo("Test Administrateur Ba");
        assertThat(journal()).containsExactly("Modification du profil Test Administrateur Ba");
    }

    // ---------------------------------------------------------------- un autre administrateur

    @Test
    void unAdministrateurPeutDesactiverUnAutreAdministrateurActif() {
        // deux administrateurs actifs : la regle du dernier administrateur ne s'applique pas
        Utilisateur autre = utilisateurs.save(new Utilisateur("Autre Administrateur", "autre.admin@test.sn",
                "+221 77 000 00 12", encodeur.encode(ComptesDeTest.MOT_DE_PASSE), Role.ADMINISTRATEUR, null));

        mvc.post().uri("/admin/profils/{id}/desactivation", autre.getId()).with(user(compteAdmin)).with(csrf()).exchange();

        assertThat(utilisateurs.findById(autre.getId()).orElseThrow().isActif()).isFalse();
        assertThat(journal()).containsExactly("Désactivation du compte de Autre Administrateur");
    }

    // ---------------------------------------------------------------- refus qui arrive jusqu'au controleur

    @Test
    void reinitialiserLeMotDePasseDUnCompteInconnuAfficheLeMessageEtNonUneErreur500() {
        MvcTestResult resultat = mvc.post().uri("/admin/profils/{id}/mot-de-passe", 999_999)
                .with(user(compteAdmin)).with(csrf()).param("nouveauMotDePasse", "nouveau-provisoire").exchange();

        assertThat(redirection(resultat)).isEqualTo("/admin/profils");
        assertThat(resultat).flash().containsEntry("erreur", "Compte introuvable.");
        assertThat(journal()).isEmpty();
    }

    @Test
    void unMotDePasseInvalidePourUnCompteInconnuAfficheAussiLeMessage() {
        // ici le refus vient de la relecture du formulaire du compte, avant meme le service d'action
        MvcTestResult resultat = mvc.post().uri("/admin/profils/{id}/mot-de-passe", 999_999)
                .with(user(compteAdmin)).with(csrf()).param("nouveauMotDePasse", "court").exchange();

        assertThat(redirection(resultat)).isEqualTo("/admin/profils");
        assertThat(resultat).flash().containsEntry("erreur", "Compte introuvable.");
    }
}
