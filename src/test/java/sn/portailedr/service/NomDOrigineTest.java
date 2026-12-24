package sn.portailedr.service;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

/**
 * Nom d'origine d'un fichier depose, garde pour l'affichage seulement. Le fichier stocke porte un nom
 * genere : ce nom-ci n'est jamais utilise comme chemin.
 */
class NomDOrigineTest {

    private static final int MAX = NomDOrigine.LONGUEUR_MAX;

    @Test
    void unNomCourtEstGardeTelQuel() {
        assertThat(NomDOrigine.pourAffichage("photo-cni.jpg")).isEqualTo("photo-cni.jpg");
    }

    @Test
    void leCheminEnvoyeParLeNavigateurEstRetire() {
        assertThat(NomDOrigine.pourAffichage("C:\\Users\\awa\\photo.jpg")).isEqualTo("photo.jpg");
        assertThat(NomDOrigine.pourAffichage("dossier/sous-dossier/copie.pdf")).isEqualTo("copie.pdf");
    }

    @Test
    void unNomAbsentOuVideDevientPiece() {
        assertThat(NomDOrigine.pourAffichage(null)).isEqualTo("piece");
        assertThat(NomDOrigine.pourAffichage("  ")).isEqualTo("piece");
        assertThat(NomDOrigine.pourAffichage("C:\\Users\\")).isEqualTo("piece");
    }

    @Test
    void unNomALaLimiteEstGardeTelQuel() {
        String nom = "a".repeat(MAX - 4) + ".jpg";
        assertThat(NomDOrigine.pourAffichage(nom)).isEqualTo(nom);
    }

    @Test
    void unNomTropLongEstCoupeALaLimiteEnGardantLExtension() {
        String base = "b".repeat(300);

        String garde = NomDOrigine.pourAffichage(base + ".jpeg");

        assertThat(garde).hasSize(MAX).endsWith(".jpeg").startsWith("bbbb");
        assertThat(garde).isEqualTo("b".repeat(MAX - 5) + ".jpeg");
    }

    @Test
    void unNomTropLongSansExtensionEstSimplementCoupe() {
        assertThat(NomDOrigine.pourAffichage("c".repeat(300))).isEqualTo("c".repeat(MAX));
    }

    /** Une "extension" demesuree n'en est pas une : on coupe simplement. */
    @Test
    void uneExtensionDemesureeNEstPasGardee() {
        String nom = "photo." + "d".repeat(300);
        assertThat(NomDOrigine.pourAffichage(nom)).hasSize(MAX).startsWith("photo.ddd");
    }

    @Test
    void lesCaracteresAccentuesNeSontPasCoupesEnDeux() {
        String nom = "é".repeat(300) + ".png";
        assertThat(NomDOrigine.pourAffichage(nom)).hasSize(MAX).endsWith(".png").startsWith("ééé");
    }
}
