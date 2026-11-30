package sn.portailedr.demo;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.assertj.MockMvcTester;

import sn.portailedr.domaine.Demande;
import sn.portailedr.domaine.StatutDemande;
import sn.portailedr.repository.BureauRepository;
import sn.portailedr.repository.DemandeRepository;
import sn.portailedr.repository.PaiementRepository;
import sn.portailedr.repository.ResultatRepository;
import sn.portailedr.repository.TarifRepository;
import sn.portailedr.service.FichiersProprietes;
import sn.portailedr.service.GenerateurReference;
import sn.portailedr.service.VerificationsSuivi;
import sn.portailedr.soumission.ParcoursDeDepot;
import sn.portailedr.suivi.DemandesDeTest;
import sn.portailedr.suivi.ParcoursDeSuivi;

/** Les deux etapes SMS (depot et suivi), avec ou sans le mode demonstration selon la classe fille. */
abstract class CodeDemonstrationTestBase {

    static final String ENCADRE = "Mode démonstration : code simulé";

    @Autowired
    protected MockMvcTester mvc;

    @Autowired
    private VerificationsSuivi verifications;

    @Autowired
    private DemandeRepository demandes;

    @Autowired
    private BureauRepository bureaux;

    @Autowired
    private TarifRepository tarifs;

    @Autowired
    private ResultatRepository resultats;

    @Autowired
    private PaiementRepository paiements;

    @Autowired
    private GenerateurReference references;

    @Autowired
    private FichiersProprietes fichiers;

    protected ParcoursDeDepot depot;
    protected ParcoursDeSuivi suivi;
    protected DemandesDeTest donnees;

    @BeforeEach
    void initialiser() {
        depot = new ParcoursDeDepot(mvc);
        suivi = new ParcoursDeSuivi(mvc, verifications);
        donnees = new DemandesDeTest(demandes, bureaux, tarifs, resultats, paiements, references, fichiers);
    }

    /** Page de saisie du code du depot ; renvoie le code envoye. */
    protected String pageDuCodeDeDepot(MockHttpSession session, StringBuilder page) throws Exception {
        assertThat(depot.bienParticulier(session, ParcoursDeDepot.NUMERO_NGA))
                .hasRedirectedUrl("/demandes/nouvelle/verification");
        page.append(mvc.get().uri("/demandes/nouvelle/verification").session(session).exchange()
                .getResponse().getContentAsString(java.nio.charset.StandardCharsets.UTF_8));
        return ParcoursDeDepot.codeEnvoye(session);
    }

    /** Page de saisie du code du suivi ; renvoie le code envoye pour cette reference. */
    protected String pageDuCodeDeSuivi(MockHttpSession session, String reference, StringBuilder page) throws Exception {
        assertThat(suivi.codeDeSuivi(session, reference)).hasRedirectedUrl("/suivi/verification");
        page.append(mvc.get().uri("/suivi/verification").session(session).exchange()
                .getResponse().getContentAsString(java.nio.charset.StandardCharsets.UTF_8));
        return suivi.codeEnvoye(reference);
    }

    protected String referenceExistante() {
        Demande demande = donnees.particulier(StatutDemande.SOUMISE);
        return demande.getReference();
    }
}
