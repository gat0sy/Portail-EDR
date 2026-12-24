package sn.portailedr.web;

import java.security.Principal;

import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;

/**
 * Affiche le formulaire. L'envoi (POST /connexion) est traite par Spring Security.
 * Un utilisateur deja connecte n'a rien a faire ici : il est renvoye a son profil.
 */
@Controller
public class ConnexionController {

    @GetMapping("/connexion")
    public String connexion(Principal connecte) {
        return connecte == null ? "connexion" : "redirect:/profil";
    }
}
