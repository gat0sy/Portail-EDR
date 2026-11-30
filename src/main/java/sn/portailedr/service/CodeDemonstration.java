package sn.portailedr.service;

import java.time.Clock;
import java.util.Optional;

import org.springframework.stereotype.Component;

/**
 * Le code SMS simule a afficher dans l'encadre "Mode demonstration", ou rien si le mode est desactive
 * (valeur par defaut). Mode desactive, les pages sont exactement celles d'avant.
 *
 * Pour le suivi, le code est celui du registre de la reference : il est affiche que la reference existe
 * ou non, comme la reponse uniforme de /suivi (une reference inconnue n'ouvre rien pour autant).
 */
@Component
public class CodeDemonstration {

    private final DemoProprietes demo;
    private final VerificationsSuivi verificationsSuivi;
    private final Clock horloge;

    public CodeDemonstration(DemoProprietes demo, VerificationsSuivi verificationsSuivi, Clock horloge) {
        this.demo = demo;
        this.verificationsSuivi = verificationsSuivi;
        this.horloge = horloge;
    }

    /** Depot d'un particulier : le code garde dans sa session. */
    public Optional<String> duDepot(VerificationSms verification) {
        if (!demo.afficherCodeSms()) {
            return Optional.empty();
        }
        return Optional.ofNullable(verification.getCode());
    }

    /** Suivi : le dernier code envoye pour cette reference. */
    public Optional<String> duSuivi(String reference) {
        if (!demo.afficherCodeSms()) {
            return Optional.empty();
        }
        return Optional.ofNullable(verificationsSuivi.utiliser(reference, horloge.instant(), VerificationSms::getCode));
    }
}
