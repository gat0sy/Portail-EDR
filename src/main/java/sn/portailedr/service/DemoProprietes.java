package sn.portailedr.service;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Mode demonstration (propriete portail.demo.afficher-code-sms, variable PORTAIL_DEMO_AFFICHER_CODE_SMS).
 *
 * @param afficherCodeSms vrai : les pages de saisie du code SMS affichent le code simule, pour une
 *                        demonstration sans acces au journal de l'application. Faux par defaut ;
 *                        jamais vrai en production, ou le code ne verifierait plus rien.
 */
@ConfigurationProperties("portail.demo")
public record DemoProprietes(boolean afficherCodeSms) {
}
