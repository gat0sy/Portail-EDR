package sn.portailedr.service;

import sn.portailedr.domaine.Role;

/**
 * Donnees affichees par la page Mon profil. Les pages ne recoivent jamais l'entite Utilisateur.
 *
 * @param bureau nom du bureau d'affectation, ou null si l'utilisateur n'en a pas
 */
public record ProfilVue(String nom, String email, String telephone, Role role, String bureau) {

    public String roleLibelle() {
        return role.getLibelle();
    }

    /** Seul un conservateur a un bureau d'affectation : la ligne n'est affichee que pour lui. */
    public boolean afficheBureau() {
        return role == Role.CONSERVATEUR;
    }
}
