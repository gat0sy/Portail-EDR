package sn.portailedr.service;

/**
 * Nom d'origine d'un fichier depose (PieceJointe.nomFichier), garde pour l'affichage seulement.
 * Le fichier lui-meme est stocke sous un nom genere : ce nom-ci ne sert jamais de chemin.
 *
 * La colonne est de type TEXT, sans limite en base. La limite de {@value #LONGUEUR_MAX} caracteres est
 * un choix du projet pour garder un affichage lisible : un nom plus long n'est pas une erreur, il est
 * coupe en gardant l'extension (photo-tres-longue....jpg devient photo-tres-lo.jpg).
 */
public final class NomDOrigine {

    /** Longueur maximale du nom garde, extension comprise. */
    public static final int LONGUEUR_MAX = 200;

    /** Au-dela (point compris), ce qui suit le dernier point n'est pas traite comme une extension. */
    private static final int EXTENSION_MAX = 10;

    private NomDOrigine() {
    }

    /** Sans le chemin envoye par certains navigateurs, jamais vide, au plus {@value #LONGUEUR_MAX} caracteres. */
    public static String pourAffichage(String nomEnvoye) {
        if (nomEnvoye == null) {
            return "piece";
        }
        String nom = nomEnvoye.substring(Math.max(nomEnvoye.lastIndexOf('/'), nomEnvoye.lastIndexOf('\\')) + 1).strip();
        if (nom.isEmpty()) {
            return "piece";
        }
        if (nom.length() <= LONGUEUR_MAX) {
            return nom;
        }
        int point = nom.lastIndexOf('.');
        String extension = point > 0 && nom.length() - point <= EXTENSION_MAX ? nom.substring(point) : "";
        return couper(nom.substring(0, nom.length() - extension.length()), LONGUEUR_MAX - extension.length())
                + extension;
    }

    /** Coupe a la longueur donnee sans separer les deux moities d'un caractere hors du plan de base (emoji). */
    private static String couper(String texte, int longueur) {
        int fin = Character.isHighSurrogate(texte.charAt(longueur - 1)) ? longueur - 1 : longueur;
        return texte.substring(0, fin);
    }
}
