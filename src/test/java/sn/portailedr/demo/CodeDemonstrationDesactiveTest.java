package sn.portailedr.demo;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.transaction.annotation.Transactional;

import sn.portailedr.TestcontainersConfiguration;

/** Valeur par defaut (portail.demo.afficher-code-sms=false) : les pages ne montrent jamais le code. */
@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
@Transactional
class CodeDemonstrationDesactiveTest extends CodeDemonstrationTestBase {

    @Test
    void leDepotNAfficheNiLEncadreNiLeCode() throws Exception {
        StringBuilder page = new StringBuilder();
        String code = pageDuCodeDeDepot(new MockHttpSession(), page);

        assertThat(page).doesNotContain(ENCADRE).doesNotContain(code);
    }

    @Test
    void leSuiviNAfficheNiLEncadreNiLeCode() throws Exception {
        StringBuilder page = new StringBuilder();
        String code = pageDuCodeDeSuivi(new MockHttpSession(), referenceExistante(), page);

        assertThat(page).doesNotContain(ENCADRE).doesNotContain(code);
    }
}
