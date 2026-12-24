package sn.portailedr.repository;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

import jakarta.persistence.LockModeType;
import sn.portailedr.domaine.Demande;
import sn.portailedr.domaine.StatutDemande;

public interface DemandeRepository extends JpaRepository<Demande, Long> {

    long countByStatut(StatutDemande statut);

    long countByBureauIdAndStatut(Long idBureau, StatutDemande statut);

    boolean existsByBureauId(Long idBureau);

    boolean existsByReference(String reference);

    Optional<Demande> findByReference(String reference);

    /**
     * Lit la demande en la verrouillant (SELECT ... FOR UPDATE) jusqu'a la fin de la transaction :
     * deux paiements simultanes de la meme demande passent l'un apres l'autre, et le second
     * voit le statut PAYEE.
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<Demande> findWithLockByReference(String reference);

    /**
     * References des demandes DISPONIBLE dont la date limite de paiement est passee (strictement avant
     * "maintenant"), les plus anciennes d'abord. Lecture sans verrou : chaque demande est ensuite relue
     * et verrouillee dans sa propre transaction (ExpirationService).
     */
    @Query("""
            select d.reference from Demande d
            where d.statut = sn.portailedr.domaine.StatutDemande.DISPONIBLE and d.dateLimitePaiement < :maintenant
            order by d.dateLimitePaiement, d.id""")
    List<String> findReferencesEchues(Instant maintenant);

    /** Demandes d'un bureau, de la plus recente a la plus ancienne (espace conservateur). */
    List<Demande> findByBureauIdOrderByDateSoumissionDescIdDesc(Long idBureau);

    /** Dernieres demandes d'un notaire, de la plus recente a la plus ancienne. */
    List<Demande> findTop5ByUtilisateurIdOrderByDateSoumissionDescIdDesc(Long idUtilisateur);
}
