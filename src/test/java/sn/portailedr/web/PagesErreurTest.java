package sn.portailedr.web;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.core.env.Environment;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import sn.portailedr.TestcontainersConfiguration;

/**
 * Pages d'erreur en francais (403, 404, 413, 500 et les autres codes), sur un vrai serveur :
 * MockMvc ne fait pas le renvoi vers /error, c'est le conteneur de servlets qui le fait.
 * Les limites d'envoi sont abaissees (100 Ko par fichier, 200 Ko par requete) pour tester
 * la requete trop volumineuse sans envoyer 64 Mo.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = {
        "spring.servlet.multipart.max-file-size=100KB",
        "spring.servlet.multipart.max-request-size=200KB" })
@Import({ TestcontainersConfiguration.class, PagesErreurTest.ControleurDePanne.class })
class PagesErreurTest {

    private static final String DETAIL_INTERNE = "detail interne SELECT secret FROM utilisateur";

    /** Une route qui echoue, pour la page 500 (sous /suivi/**, ouvert aux visiteurs). */
    @RestController
    static class ControleurDePanne {

        @GetMapping("/suivi/panne-de-test/erreur")
        String panne() {
            throw new IllegalStateException(DETAIL_INTERNE);
        }

        @GetMapping("/suivi/panne-de-test/conflit")
        String conflit() {
            throw new ResponseStatusException(HttpStatus.CONFLICT, DETAIL_INTERNE);
        }
    }

    @Autowired
    private Environment environnement;

    private final HttpClient client = HttpClient.newBuilder().followRedirects(HttpClient.Redirect.NEVER).build();

    private URI adresse(String chemin) {
        return URI.create("http://localhost:" + environnement.getProperty("local.server.port") + chemin);
    }

    private HttpResponse<String> envoyer(HttpRequest.Builder requete) throws IOException, InterruptedException {
        return client.send(requete.header("Accept", "text/html").build(),
                HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
    }

    private static void pageDuPortailSansDetailTechnique(HttpResponse<String> reponse) {
        assertThat(reponse.headers().firstValue("Content-Type")).hasValueSatisfying(type -> assertThat(type).startsWith("text/html"));
        assertThat(reponse.body())
                .contains("<html lang=\"fr\"")
                .contains("Portail EDR")
                .contains("class=\"site-footer\"")
                .contains("Retour à l'accueil")
                .doesNotContain("Whitelabel")
                .doesNotContain("Exception")
                .doesNotContain("trace")
                .doesNotContain(DETAIL_INTERNE);
    }

    @Test
    void pageIntrouvable() throws Exception {
        HttpResponse<String> reponse = envoyer(HttpRequest.newBuilder(adresse("/css/inexistant.css")));

        assertThat(reponse.statusCode()).isEqualTo(404);
        assertThat(reponse.body()).contains("Page introuvable");
        pageDuPortailSansDetailTechnique(reponse);
    }

    @Test
    void accesRefuseSansJetonCsrf() throws Exception {
        HttpResponse<String> reponse = envoyer(HttpRequest.newBuilder(adresse("/suivi"))
                .header("Content-Type", "application/x-www-form-urlencoded")
                .POST(HttpRequest.BodyPublishers.ofString("reference=EDR-2026-K7P4QX")));

        assertThat(reponse.statusCode()).isEqualTo(403);
        assertThat(reponse.body()).contains("Accès refusé");
        pageDuPortailSansDetailTechnique(reponse);
    }

    @Test
    void erreurDuServeurSansRienExposer() throws Exception {
        HttpResponse<String> reponse = envoyer(HttpRequest.newBuilder(adresse("/suivi/panne-de-test/erreur")));

        assertThat(reponse.statusCode()).isEqualTo(500);
        assertThat(reponse.body()).contains("Une erreur est survenue").doesNotContain("IllegalStateException");
        pageDuPortailSansDetailTechnique(reponse);
    }

    @Test
    void requeteTropVolumineuse() throws Exception {
        String limite = "----limite-de-test";
        ByteArrayOutputStream corps = new ByteArrayOutputStream();
        corps.writeBytes(("--" + limite + "\r\nContent-Disposition: form-data; name=\"type\"\r\n\r\nBIEN\r\n"
                + "--" + limite + "\r\nContent-Disposition: form-data; name=\"cniRecto\"; filename=\"cni.jpg\"\r\n"
                + "Content-Type: image/jpeg\r\n\r\n").getBytes(StandardCharsets.US_ASCII));
        corps.writeBytes(new byte[300 * 1024]);
        corps.writeBytes(("\r\n--" + limite + "--\r\n").getBytes(StandardCharsets.US_ASCII));

        HttpResponse<String> reponse = envoyer(HttpRequest.newBuilder(adresse("/demandes/nouvelle"))
                .header("Content-Type", "multipart/form-data; boundary=" + limite)
                .POST(HttpRequest.BodyPublishers.ofByteArray(corps.toByteArray())));

        assertThat(reponse.statusCode()).isEqualTo(413);
        assertThat(reponse.body()).contains("Envoi trop volumineux").contains("5 Mo");
        pageDuPortailSansDetailTechnique(reponse);
    }

    @Test
    void autreErreurPageGenerique() throws Exception {
        HttpResponse<String> reponse = envoyer(HttpRequest.newBuilder(adresse("/suivi/panne-de-test/conflit")));

        assertThat(reponse.statusCode()).isEqualTo(409);
        assertThat(reponse.body()).contains("La demande n'a pas pu être traitée");
        pageDuPortailSansDetailTechnique(reponse);
    }
}
