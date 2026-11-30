package sn.portailedr.demarrage;

import java.util.Locale;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import sn.portailedr.domaine.Role;
import sn.portailedr.domaine.Utilisateur;
import sn.portailedr.repository.UtilisateurRepository;
import sn.portailedr.service.JournalService;

/**
 * Premier administrateur d'une installation neuve. Les comptes sont crees par un administrateur
 * (pas d'inscription) : sans ce composant, une base vide n'aurait aucun moyen d'en creer un.
 *
 * Au demarrage, si AUCUN compte ADMINISTRATEUR n'existe (actif ou non) et si PORTAIL_ADMIN_EMAIL et
 * PORTAIL_ADMIN_MOT_DE_PASSE sont renseignes, le compte est cree (mot de passe hache par BCrypt) et la
 * creation est journalisee. Dans tous les autres cas, rien n'est cree. Aucun mot de passe par defaut :
 * les deux valeurs viennent de l'environnement (.env), jamais du code.
 * Le nom et le telephone sont provisoires : l'administrateur les corrige ensuite depuis la page Profils.
 */
@Component
public class PremierAdministrateur implements ApplicationRunner {

    private static final Logger LOG = LoggerFactory.getLogger(PremierAdministrateur.class);

    /** Meme regle que pour un mot de passe provisoire saisi par l'administrateur (MotDePasseFormulaire). */
    private static final int LONGUEUR_MINIMALE = 8;

    private final UtilisateurRepository utilisateurs;
    private final PasswordEncoder encodeur;
    private final JournalService journal;
    private final String email;
    private final String motDePasse;

    public PremierAdministrateur(UtilisateurRepository utilisateurs, PasswordEncoder encodeur, JournalService journal,
            @Value("${portail.admin.email:}") String email, @Value("${portail.admin.mot-de-passe:}") String motDePasse) {
        this.utilisateurs = utilisateurs;
        this.encodeur = encodeur;
        this.journal = journal;
        this.email = email == null ? "" : email.trim().toLowerCase(Locale.ROOT);
        this.motDePasse = motDePasse == null ? "" : motDePasse;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments arguments) {
        if (utilisateurs.countByRole(Role.ADMINISTRATEUR) > 0) {
            return;
        }
        if (email.isEmpty() || motDePasse.isBlank()) {
            LOG.warn("Aucun administrateur : renseignez PORTAIL_ADMIN_EMAIL et PORTAIL_ADMIN_MOT_DE_PASSE pour créer le premier");
            return;
        }
        if (motDePasse.length() < LONGUEUR_MINIMALE) {
            LOG.warn("Premier administrateur non créé : PORTAIL_ADMIN_MOT_DE_PASSE doit comporter au moins {} caractères",
                    LONGUEUR_MINIMALE);
            return;
        }
        if (utilisateurs.findByEmailIgnoreCase(email).isPresent()) {
            LOG.warn("Premier administrateur non créé : l'adresse PORTAIL_ADMIN_EMAIL est déjà celle d'un autre compte");
            return;
        }
        Utilisateur administrateur = utilisateurs.save(new Utilisateur("Administrateur", email, "Non renseigné",
                encodeur.encode(motDePasse), Role.ADMINISTRATEUR, null));
        // aucun utilisateur connecte n'agit : la ligne est rattachee au compte cree
        journal.journaliser("Création du premier administrateur au démarrage (" + email + ")", administrateur, null);
        LOG.info("Premier administrateur créé : {}", email);
    }
}
