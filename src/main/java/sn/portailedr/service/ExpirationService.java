package sn.portailedr.service;

import java.time.Clock;
import java.time.Instant;
import java.util.List;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import sn.portailedr.domaine.Demande;
import sn.portailedr.domaine.StatutDemande;
import sn.portailedr.repository.DemandeRepository;

/**
 * Expiration des demandes non payees (cycle de vie : DISPONIBLE --delai depasse--> EXPIREE).
 * Appele par TacheExpiration a intervalle regulier (portail.expiration.intervalle).
 *
 * Une transaction PAR demande (TransactionTemplate) : l'echec d'une demande n'annule pas les autres,
 * et chaque verrou est relache aussitot. Dans sa transaction, la demande est relue avec un verrou
 * (SELECT ... FOR UPDATE, comme le paiement) puis son statut et sa date limite sont verifies a nouveau :
 * si le demandeur a paye entre la liste et le traitement, elle n'est pas expiree.
 * L'heure vient de l'horloge injectee : les tests la fixent.
 */
@Service
public class ExpirationService {

    private static final Logger LOG = LoggerFactory.getLogger(ExpirationService.class);

    static final String ACTION = "Expiration de la demande : délai de paiement dépassé";

    private final DemandeRepository demandes;
    private final NotificationService notifications;
    private final JournalService journal;
    private final TransactionTemplate transaction;
    private final Clock horloge;

    public ExpirationService(DemandeRepository demandes, NotificationService notifications, JournalService journal,
            PlatformTransactionManager transactions, Clock horloge) {
        this.demandes = demandes;
        this.notifications = notifications;
        this.journal = journal;
        this.transaction = new TransactionTemplate(transactions);
        this.horloge = horloge;
    }

    /** @return le nombre de demandes passees au statut EXPIREE */
    public int expirerLesDemandesEchues() {
        Instant maintenant = horloge.instant();
        List<String> echues = demandes.findReferencesEchues(maintenant);
        int expirees = 0;
        for (String reference : echues) {
            try {
                if (Boolean.TRUE.equals(transaction.execute(etat -> expirer(reference, maintenant)))) {
                    expirees++;
                }
            } catch (RuntimeException erreur) {
                // la transaction de cette demande est annulee ; les suivantes sont traitees
                LOG.error("Expiration impossible pour la demande {}", reference, erreur);
            }
        }
        return expirees;
    }

    private boolean expirer(String reference, Instant maintenant) {
        Demande demande = demandes.findWithLockByReference(reference).orElse(null);
        if (demande == null || demande.getStatut() != StatutDemande.DISPONIBLE
                || !demande.getDateLimitePaiement().isBefore(maintenant)) {
            return false;
        }
        demande.changerStatut(StatutDemande.EXPIREE);
        notifications.notifierExpiration(demande);
        // aucun utilisateur n'agit : la ligne est rattachee a la demande
        journal.journaliser(ACTION, null, demande);
        return true;
    }
}
