package sn.portailedr.demo;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.transaction.annotation.Transactional;

import sn.portailedr.TestcontainersConfiguration;
import sn.portailedr.soumission.ParcoursDeDepot;

/** portail.demo.afficher-code-sms=true : chaque etape SMS montre le code simule dans un encadre. */
@SpringBootTest(properties = "portail.demo.afficher-code-sms=true")
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
@Transactional
class CodeDemonstrationActiveTest extends CodeDemonstrationTestBase {

    @Test
    void leDepotAfficheLeCodeDansLEncadre() throws Exception {
        StringBuilder page = new StringBuilder();
        String code = pageDuCodeDeDepot(new MockHttpSession(), page);

        assertThat(page).contains(ENCADRE).contains("<b class=\"code-demo\">" + code + "</b>");
    }

    @Test
    void leCodeAfficheValideLeDepot() throws Exception {
        MockHttpSession session = new MockHttpSession();
        String code = pageDuCodeDeDepot(session, new StringBuilder());

        assertThat(ParcoursDeDepot.reference(depot.code(session, code))).startsWith("EDR-");
    }

    @Test
    void leSuiviAfficheLeCodeDansLEncadre() throws Exception {
        StringBuilder page = new StringBuilder();
        String code = pageDuCodeDeSuivi(new MockHttpSession(), referenceExistante(), page);

        assertThat(page).contains(ENCADRE).contains("<b class=\"code-demo\">" + code + "</b>");
    }

    @Test
    void leCodeAfficheOuvreLeSuivi() throws Exception {
        MockHttpSession session = new MockHttpSession();
        String reference = referenceExistante();
        String code = pageDuCodeDeSuivi(session, reference, new StringBuilder());

        assertThat(suivi.codeSms(session, code)).hasRedirectedUrl("/suivi/" + reference);
    }

    @Test
    void lEncadreRappelleQuAucunSmsNEstEnvoye() throws Exception {
        StringBuilder page = new StringBuilder();
        pageDuCodeDeDepot(new MockHttpSession(), page);

        assertThat(page).contains("aucun SMS réel n");
    }
}
